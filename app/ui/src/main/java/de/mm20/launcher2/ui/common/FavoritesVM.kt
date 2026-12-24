package de.mm20.launcher2.ui.common

import android.os.UserHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.mm20.launcher2.data.customattrs.CustomAttributesRepository
import de.mm20.launcher2.data.customattrs.utils.withCustomLabels
import de.mm20.launcher2.preferences.search.FavoritesSettings
import de.mm20.launcher2.preferences.search.FavoritesSettingsData
import de.mm20.launcher2.profiles.Profile
import de.mm20.launcher2.profiles.ProfileManager
import de.mm20.launcher2.search.Application
import de.mm20.launcher2.search.SavableSearchable
import de.mm20.launcher2.search.Tag
import de.mm20.launcher2.searchable.PinnedLevel
import de.mm20.launcher2.services.favorites.FavoritesService
import de.mm20.launcher2.widgets.CalendarWidget
import de.mm20.launcher2.widgets.WidgetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

abstract class FavoritesVM : ViewModel(), KoinComponent {

    private val favoritesService: FavoritesService by inject()
    internal val widgetRepository: WidgetRepository by inject()
    private val customAttributesRepository: CustomAttributesRepository by inject()
    internal val settings: FavoritesSettings by inject()
    private val profileManager: ProfileManager by inject()

    private val lockedPrivateProfileUser: Flow<UserHandle?> = combine(
        profileManager.profiles,
        profileManager.profileStates,
    ) { profiles, states ->
        val privateProfile = profiles.firstOrNull { it.type == Profile.Type.Private }
            ?: return@combine null
        val state = states[Profile.Type.Private]
        if (state?.locked == true || state?.hidden == true) privateProfile.userHandle else null
    }.distinctUntilChanged()

    val selectedTag = MutableStateFlow<String?>(null)

    val showEditButton =
        settings.showEditButton.stateIn(viewModelScope, SharingStarted.Lazily, false)
    abstract val tagsExpanded: Flow<Boolean>
    abstract val compactTags: Flow<Boolean>

    val pinnedTags = favoritesService.getFavorites(
        includeTypes = listOf("tag"),
        minPinnedLevel = PinnedLevel.AutomaticallySorted,
    ).map {
        it.filterIsInstance<Tag>()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())

    open val favorites: Flow<List<SavableSearchable>> = selectedTag.flatMapLatest { tag ->
        if (tag == null) {
            val excludeCalendar = widgetRepository.exists(CalendarWidget.Type)

            combine(
                excludeCalendar,
                settings,
            ) { (a, b) -> a as Boolean to b as FavoritesSettingsData }
                .transformLatest {

                    val columns = it.second.columns
                    val excludeCalendar = it.first
                    val includeFrequentlyUsed = it.second.frequentlyUsed
                    val frequentlyUsedRows = it.second.frequentlyUsedRows
                    val excludeTypes = if (excludeCalendar) listOf(
                        "calendar",
                        "tasks.org",
                        "tag",
                        "plugin.calendar"
                    ) else listOf("tag")

                    val pinned = favoritesService.getFavorites(
                        excludeTypes = excludeTypes,
                        minPinnedLevel = PinnedLevel.AutomaticallySorted,
                        limit = 10 * columns,
                    )
                    if (includeFrequentlyUsed) {
                        emitAll(lockedPrivateProfileUser.transformLatest { lockedUser ->
                            // Clear stale suggestions before awaiting Room and custom labels.
                            if (lockedUser != null) emit(emptyList<SavableSearchable>())
                            emitAll(pinned.flatMapLatest { pins ->
                                val limit = frequentlyUsedRows * columns - pins.size % columns
                                rankedSuggestions(
                                    limit = limit,
                                    load = { count ->
                                        favoritesService.getFavorites(
                                            excludeTypes = excludeTypes,
                                            maxPinnedLevel = PinnedLevel.FrequentlyUsed,
                                            minPinnedLevel = PinnedLevel.FrequentlyUsed,
                                            limit = count,
                                        )
                                    },
                                    exclude = { item ->
                                        item is Application && (item.isPrivate || item.user == lockedUser)
                                    },
                                ).map { pins + it }
                            }.withCustomLabels(customAttributesRepository))
                        })
                    } else {
                        emitAll(pinned.withCustomLabels(customAttributesRepository))
                    }
                }
        } else {
            customAttributesRepository
                .getItemsForTag(tag)
                .withCustomLabels(customAttributesRepository)
                .map { it.sortedBy { it } }
        }
    }.shareIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(replayExpirationMillis = 0),
        replay = 1,
    )

    fun selectTag(tag: String?) {
        selectedTag.value = tag
    }

    abstract fun setTagsExpanded(expanded: Boolean)
}

// Keep one live query. Widen it only when excluded entries displace eligible results.
internal fun <T> rankedSuggestions(
    limit: Int,
    load: (Int) -> Flow<List<T>>,
    exclude: (T) -> Boolean,
): Flow<List<T>> = flow {
    if (limit <= 0) {
        emit(emptyList())
        return@flow
    }
    var count = limit
    do {
        var expand = false
        load(count).takeWhile { items ->
            val visible = items.filterNot(exclude)
            expand = items.size == count && visible.size < limit && count < Int.MAX_VALUE
            if (!expand) emit(visible.take(limit))
            !expand
        }.collect {}
        if (expand) count = (count * 2L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    } while (expand)
}
