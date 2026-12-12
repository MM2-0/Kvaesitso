package de.mm20.launcher2.ui.base

import android.icu.util.Calendar
import android.icu.util.LocaleData
import android.icu.util.ULocale
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import de.mm20.launcher2.ktx.isAtLeastApiLevel
import de.mm20.launcher2.preferences.IconShape
import de.mm20.launcher2.preferences.LauncherDataStore
import de.mm20.launcher2.preferences.MeasurementSystem
import de.mm20.launcher2.preferences.TimeFormat
import de.mm20.launcher2.preferences.ui.GridSettings
import de.mm20.launcher2.preferences.ui.LocaleSettings
import de.mm20.launcher2.preferences.ui.SearchUiSettings
import de.mm20.launcher2.preferences.ui.UiSettings
import de.mm20.launcher2.ui.component.ProvideIconShape
import de.mm20.launcher2.ui.locals.LocalCalendarSystemIds
import de.mm20.launcher2.ui.locals.LocalCalendarSystems
import de.mm20.launcher2.ui.locals.LocalFavoritesEnabled
import de.mm20.launcher2.ui.locals.LocalShowAppDetails
import de.mm20.launcher2.ui.locals.LocalGridSettings
import de.mm20.launcher2.ui.locals.LocalMeasurementSystem
import de.mm20.launcher2.ui.locals.LocalTimeFormat
import de.mm20.launcher2.widgets.AppsWidget
import de.mm20.launcher2.widgets.WidgetRepository
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.koin.compose.getKoin
import org.koin.compose.koinInject

@Composable
fun ProvideSettings(
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val settings: UiSettings = koinInject()
    val searchUiSettings: SearchUiSettings = koinInject()
    val koin = getKoin()
    val localeSettings: LocaleSettings = koinInject()
    val dataStore: LauncherDataStore = koinInject()

    val initialSnapshot = remember(dataStore) { dataStore.currentValue }

    val initialTimeFormat = remember(context, initialSnapshot) {
        val tf = initialSnapshot?.localeTimeFormat ?: TimeFormat.System
        if (tf == TimeFormat.System) {
            if (DateFormat.is24HourFormat(context)) TimeFormat.TwentyFourHour else TimeFormat.TwelveHour
        } else {
            tf
        }
    }

    val initialMeasurementSystem = remember(initialSnapshot) {
        val ms = initialSnapshot?.localeMeasurementSystem ?: MeasurementSystem.System
        if (ms == MeasurementSystem.System) {
            if (isAtLeastApiLevel(28)) {
                when (LocaleData.getMeasurementSystem(ULocale.getDefault())) {
                    LocaleData.MeasurementSystem.UK -> MeasurementSystem.UnitedKingdom
                    LocaleData.MeasurementSystem.US -> MeasurementSystem.UnitedStates
                    else -> MeasurementSystem.Metric
                }
            } else {
                MeasurementSystem.Metric
            }
        } else {
            ms
        }
    }

    val iconShape by remember {
        settings.iconShape.distinctUntilChanged()
    }.collectAsState(initialSnapshot?.iconsShape ?: IconShape.Circle)

    var favoritesEnabled by remember {
        mutableStateOf(initialSnapshot?.favoritesEnabled ?: true)
    }
    LaunchedEffect(koin, settings) {
        // Defer WidgetRepository / Room SQLite instantiation & query until after first frame
        withFrameNanos {}
        val widgetRepository: WidgetRepository = koin.get()
        combine(
            widgetRepository.exists(AppsWidget.Type),
            settings.favoritesEnabled,
        ) { a, b -> a || b }.distinctUntilChanged().collect {
            favoritesEnabled = it
        }
    }

    val gridSettings by remember {
        settings.gridSettings.distinctUntilChanged()
    }.collectAsState(
        initialSnapshot?.let {
            GridSettings(
                columnCount = it.gridColumnCount,
                iconSize = it.gridIconSize,
                showLabels = it.gridLabels,
                showList = it.gridList,
                showListIcons = it.gridListIcons,
            )
        } ?: GridSettings()
    )

    val showAppDetails by remember {
        searchUiSettings.showAppDetails.distinctUntilChanged()
    }.collectAsState(initialSnapshot?.appsShowDetails ?: true)

    val timeFormat by remember(context) {
        localeSettings.timeFormat
            .map {
                if (it == TimeFormat.System) {
                    if (DateFormat.is24HourFormat(context)) TimeFormat.TwentyFourHour else TimeFormat.TwelveHour
                } else {
                    it
                }
            }.distinctUntilChanged()
    }.collectAsState(initialTimeFormat)

    val measurementSystem by remember {
        localeSettings.measurementSystem.map { ms ->
            if (ms == MeasurementSystem.System) {
                return@map if (isAtLeastApiLevel(28)) {
                    val systemMs = LocaleData.getMeasurementSystem(ULocale.getDefault())
                    when (systemMs) {
                        LocaleData.MeasurementSystem.UK -> MeasurementSystem.UnitedKingdom
                        LocaleData.MeasurementSystem.US -> MeasurementSystem.UnitedStates
                        else -> MeasurementSystem.Metric
                    }
                } else {
                    MeasurementSystem.Metric
                }
            }
            return@map ms
        }.distinctUntilChanged()
    }.collectAsState(initialMeasurementSystem)

    val calendarIds by remember {
        localeSettings.primaryCalendar.combine(localeSettings.secondaryCalendar) { p, s ->
            listOf(p, s)
        }
    }.collectAsState(listOf(initialSnapshot?.localePrimaryCalendar, initialSnapshot?.localeSecondaryCalendar))

    val calendars by remember {
        derivedStateOf {
            val p = calendarIds.first()
            val s = calendarIds.last()
            val primary = if (p == null) {
                Calendar.getInstance(ULocale.getDefault())
            } else {
                Calendar.getInstance(ULocale.getDefault().setKeywordValue("calendar", p))
            }
            val secondary = if (s == null) {
                null
            } else {
                Calendar.getInstance(ULocale.getDefault().setKeywordValue("calendar", s))
            }
            listOfNotNull(
                primary, secondary
            )
        }
    }

    if (timeFormat == null || measurementSystem == null) return

    CompositionLocalProvider(
        LocalFavoritesEnabled provides favoritesEnabled,
        LocalShowAppDetails provides showAppDetails,
        LocalGridSettings provides gridSettings,
        LocalTimeFormat provides timeFormat!!,
        LocalMeasurementSystem provides measurementSystem!!,
        LocalCalendarSystems provides calendars,
        LocalCalendarSystemIds provides calendarIds,
    ) {
        ProvideIconShape(iconShape) {
            content()
        }
    }

}