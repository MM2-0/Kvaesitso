package de.mm20.launcher2.ui.launcher

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.mm20.launcher2.preferences.ColorScheme
import de.mm20.launcher2.preferences.GestureAction
import de.mm20.launcher2.preferences.LauncherDataStore
import de.mm20.launcher2.preferences.LauncherSettingsData
import de.mm20.launcher2.preferences.ScreenOrientation
import de.mm20.launcher2.preferences.SearchBarColors
import de.mm20.launcher2.preferences.SearchBarStyle
import de.mm20.launcher2.preferences.SystemBarColors
import de.mm20.launcher2.search.SavableSearchable
import de.mm20.launcher2.searchable.SavableSearchableRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

data class LauncherScaffoldUiState(
    val dimBackground: Boolean = false,
    val statusBarColor: SystemBarColors = SystemBarColors.Auto,
    val navBarColor: SystemBarColors = SystemBarColors.Auto,
    val chargingAnimation: Boolean = true,
    val hideNavBar: Boolean = false,
    val hideStatusBar: Boolean = false,
    val bottomSearchBar: Boolean = false,
    val reverseSearchResults: Boolean = false,
    val fixedSearchBar: Boolean = false,
    val fixedRotation: Boolean = false,
    val widgetsOnHomeScreen: Boolean? = null,
    val autoFocusSearch: Boolean = true,
    val wallpaperBlur: Boolean = true,
    val wallpaperBlurRadius: Int = 32,
    val fillClockHeight: Boolean = false,
    val searchBarColor: SearchBarColors = SearchBarColors.Auto,
    val searchBarStyle: SearchBarStyle = SearchBarStyle.Transparent,
)

class LauncherScaffoldVM : ViewModel(), KoinComponent {

    private val dataStore: LauncherDataStore by inject()
    private val searchableRepositoryLazy: Lazy<SavableSearchableRepository> = inject()

    private val isSystemInDarkMode = MutableStateFlow(false)

    private fun toUiState(d: LauncherSettingsData, systemDark: Boolean): LauncherScaffoldUiState {
        return LauncherScaffoldUiState(
            dimBackground = d.wallpaperDim && (d.uiColorScheme == ColorScheme.Dark || d.uiColorScheme == ColorScheme.System && systemDark),
            statusBarColor = d.systemBarsStatusColors,
            navBarColor = d.systemBarsNavColors,
            chargingAnimation = d.animationsCharging,
            hideNavBar = d.systemBarsHideNav,
            hideStatusBar = d.systemBarsHideStatus,
            bottomSearchBar = d.searchBarBottom,
            reverseSearchResults = d.searchResultsReversed,
            fixedSearchBar = d.searchBarFixed,
            fixedRotation = d.uiOrientation != ScreenOrientation.Auto,
            widgetsOnHomeScreen = d.homeScreenWidgets,
            autoFocusSearch = d.searchBarKeyboard,
            wallpaperBlur = d.wallpaperBlur,
            wallpaperBlurRadius = d.wallpaperBlurRadius,
            fillClockHeight = d.clockWidgetFillHeight,
            searchBarColor = d.searchBarColors,
            searchBarStyle = d.searchBarStyle,
        )
    }

    private fun initialGestureState(): GestureState? {
        val d = dataStore.currentValue ?: return null
        val keys = listOfNotNull(
            (d.gesturesSwipeLeft as? GestureAction.Launch)?.key,
            (d.gesturesSwipeRight as? GestureAction.Launch)?.key,
            (d.gesturesSwipeDown as? GestureAction.Launch)?.key,
            (d.gesturesSwipeUp as? GestureAction.Launch)?.key,
            (d.gesturesLongPress as? GestureAction.Launch)?.key,
            (d.gesturesDoubleTap as? GestureAction.Launch)?.key,
            (d.gesturesHomeButton as? GestureAction.Launch)?.key,
        )
        if (keys.isNotEmpty()) return null
        return GestureState(
            swipeLeftAction = d.gesturesSwipeLeft,
            swipeRightAction = d.gesturesSwipeRight,
            swipeDownAction = d.gesturesSwipeDown,
            swipeUpAction = d.gesturesSwipeUp,
            longPressAction = d.gesturesLongPress,
            doubleTapAction = d.gesturesDoubleTap,
            homeButtonAction = d.gesturesHomeButton,
        )
    }

    val uiState: StateFlow<LauncherScaffoldUiState> = combine(
        dataStore.data,
        isSystemInDarkMode,
    ) { d, systemDark ->
        toUiState(d, systemDark)
    }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            dataStore.currentValue?.let { toUiState(it, isSystemInDarkMode.value) } ?: LauncherScaffoldUiState()
        )

    fun setSystemInDarkMode(darkMode: Boolean) {
        isSystemInDarkMode.value = darkMode
    }

    val gestureState: StateFlow<GestureState?> = dataStore.data
        .map { d ->
            RawGestures(
                swipeLeft = d.gesturesSwipeLeft,
                swipeRight = d.gesturesSwipeRight,
                swipeDown = d.gesturesSwipeDown,
                swipeUp = d.gesturesSwipeUp,
                longPress = d.gesturesLongPress,
                doubleTap = d.gesturesDoubleTap,
                homeButton = d.gesturesHomeButton,
            )
        }
        .distinctUntilChanged()
        .map { settings ->
            val swipeLeftAppKey = (settings.swipeLeft as? GestureAction.Launch)?.key
            val swipeRightAppKey = (settings.swipeRight as? GestureAction.Launch)?.key
            val swipeDownAppKey = (settings.swipeDown as? GestureAction.Launch)?.key
            val swipeUpAppKey = (settings.swipeUp as? GestureAction.Launch)?.key
            val longPressAppKey = (settings.longPress as? GestureAction.Launch)?.key
            val doubleTapAppKey = (settings.doubleTap as? GestureAction.Launch)?.key
            val homeButtonAppKey = (settings.homeButton as? GestureAction.Launch)?.key
            val keys = listOfNotNull(
                swipeLeftAppKey,
                swipeRightAppKey,
                swipeDownAppKey,
                swipeUpAppKey,
                longPressAppKey,
                doubleTapAppKey,
                homeButtonAppKey,
            )
            // Avoid waking Room SQLite on cold start when no gesture targets a specific app!
            val apps = if (keys.isEmpty()) {
                emptyList()
            } else {
                searchableRepositoryLazy.value.getByKeys(keys).first()
            }

            GestureState(
                swipeLeftAction = settings.swipeLeft,
                swipeRightAction = settings.swipeRight,
                swipeDownAction = settings.swipeDown,
                swipeUpAction = settings.swipeUp,
                longPressAction = settings.longPress,
                doubleTapAction = settings.doubleTap,
                homeButtonAction = settings.homeButton,
                swipeLeftApp = apps.find { it.key == swipeLeftAppKey },
                swipeRightApp = apps.find { it.key == swipeRightAppKey },
                swipeDownApp = apps.find { it.key == swipeDownAppKey },
                swipeUpApp = apps.find { it.key == swipeUpAppKey },
                longPressApp = apps.find { it.key == longPressAppKey },
                doubleTapApp = apps.find { it.key == doubleTapAppKey },
                homeButtonApp = apps.find { it.key == homeButtonAppKey },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialGestureState())
}

private data class RawGestures(
    val swipeLeft: GestureAction,
    val swipeRight: GestureAction,
    val swipeDown: GestureAction,
    val swipeUp: GestureAction,
    val longPress: GestureAction,
    val doubleTap: GestureAction,
    val homeButton: GestureAction,
)

data class GestureState(
    val swipeLeftAction: GestureAction = GestureAction.NoAction,
    val swipeRightAction: GestureAction = GestureAction.NoAction,
    val swipeDownAction: GestureAction = GestureAction.NoAction,
    val swipeUpAction: GestureAction = GestureAction.NoAction,
    val longPressAction: GestureAction = GestureAction.NoAction,
    val doubleTapAction: GestureAction = GestureAction.NoAction,
    val homeButtonAction: GestureAction = GestureAction.NoAction,
    val swipeLeftApp: SavableSearchable? = null,
    val swipeRightApp: SavableSearchable? = null,
    val swipeDownApp: SavableSearchable? = null,
    val swipeUpApp: SavableSearchable? = null,
    val longPressApp: SavableSearchable? = null,
    val doubleTapApp: SavableSearchable? = null,
    val homeButtonApp: SavableSearchable? = null,
)
