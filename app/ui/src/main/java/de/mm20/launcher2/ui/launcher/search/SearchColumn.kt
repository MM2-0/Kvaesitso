package de.mm20.launcher2.ui.launcher.search

import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.mm20.launcher2.applications.AppCategory
import de.mm20.launcher2.preferences.ui.AppCategorySettings
import de.mm20.launcher2.preferences.ui.CategoryPreviewSort
import de.mm20.launcher2.preferences.ui.SearchUiSettings
import de.mm20.launcher2.profiles.Profile
import de.mm20.launcher2.search.AppShortcut
import de.mm20.launcher2.search.Application
import de.mm20.launcher2.search.Article
import de.mm20.launcher2.search.CalendarEvent
import de.mm20.launcher2.search.Contact
import de.mm20.launcher2.search.File
import de.mm20.launcher2.search.Location
import de.mm20.launcher2.search.Website
import de.mm20.launcher2.searchable.SavableSearchableRepository
import de.mm20.launcher2.ui.component.DismissableBottomSheet
import de.mm20.launcher2.ui.component.LauncherCard
import de.mm20.launcher2.ui.launcher.search.apps.AppBrowser
import de.mm20.launcher2.ui.launcher.search.apps.AppCategoryCardData
import de.mm20.launcher2.ui.launcher.search.apps.AppCategoryCards
import de.mm20.launcher2.ui.launcher.search.apps.AppCategoryDetailsSheet
import de.mm20.launcher2.ui.launcher.search.apps.AppCategoryReorderDialog
import de.mm20.launcher2.ui.launcher.search.apps.AppProfileControls
import de.mm20.launcher2.ui.launcher.search.apps.AppResults
import de.mm20.launcher2.ui.launcher.search.apps.BrowseTabs
import de.mm20.launcher2.ui.launcher.search.apps.assignedCategory
import de.mm20.launcher2.ui.launcher.search.apps.categoryPreview
import de.mm20.launcher2.ui.launcher.search.apps.orderedAppCategories
import de.mm20.launcher2.ui.launcher.search.apps.sortApps
import de.mm20.launcher2.ui.launcher.search.calculator.CalculatorResults
import de.mm20.launcher2.ui.launcher.search.calendar.CalendarResults
import de.mm20.launcher2.ui.launcher.search.contacts.ContactResults
import de.mm20.launcher2.ui.launcher.search.favorites.SearchFavorites
import de.mm20.launcher2.ui.launcher.search.favorites.SearchFavoritesVM
import de.mm20.launcher2.ui.launcher.search.files.FileResults
import de.mm20.launcher2.ui.launcher.search.filters.SearchFilters
import de.mm20.launcher2.ui.launcher.search.location.LocationResults
import de.mm20.launcher2.ui.launcher.search.shortcut.ShortcutResults
import de.mm20.launcher2.ui.launcher.search.unitconverter.UnitConverterResults
import de.mm20.launcher2.ui.launcher.search.website.WebsiteResults
import de.mm20.launcher2.ui.launcher.search.wikipedia.ArticleResults
import de.mm20.launcher2.ui.launcher.sheets.HiddenItemsSheet
import de.mm20.launcher2.ui.launcher.sheets.LocalBottomSheetManager
import de.mm20.launcher2.ui.locals.LocalGridSettings
import de.mm20.launcher2.ui.settings.apps.AppCategoryPreferences
import de.mm20.launcher2.ui.theme.transparency.transparency
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun SearchColumn(
    modifier: Modifier = Modifier,
    paddingValues: PaddingValues = PaddingValues(0.dp),
    state: LazyListState,
    alphabeticalState: LazyListState,
    browsePager: PagerState,
    onBrowserScroll: (Int) -> Unit,
    reverse: Boolean = false,
    userScrollEnabled: Boolean = true,
    active: Boolean = true,
    onHideKeyboard: () -> Unit = {},
) {

    val columns = LocalGridSettings.current.columnCount
    val showList = LocalGridSettings.current.showList
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    val locale = configuration.locales[0] ?: java.util.Locale.getDefault()

    val viewModel: SearchVM = viewModel()
    val searchUiSettings: SearchUiSettings = koinInject()
    val categorySettingsFlow = remember(searchUiSettings) { searchUiSettings.appCategories }
    val categorySettings by categorySettingsFlow.collectAsState(AppCategorySettings())
    val savedSearchables: SavableSearchableRepository = koinInject()

    val favoritesVM: SearchFavoritesVM = viewModel()
    val favorites by favoritesVM.favorites.collectAsState(emptyList())

    val hideFavs by viewModel.hideFavorites
    val favoritesEnabled by viewModel.favoritesEnabled.collectAsState(false)
    val allAppsEnabled by viewModel.allAppsEnabled.collectAsState(false)

    val apps = viewModel.appResults
    val workApps = viewModel.workAppResults
    val privateApps = viewModel.privateSpaceAppResults
    val profiles by viewModel.profiles.collectAsState(emptyList())
    val profileStates by viewModel.profileStates.collectAsState(emptyMap())

    val appShortcuts = viewModel.appShortcutResults
    val contacts = viewModel.contactResults
    val files = viewModel.fileResults
    val events = viewModel.calendarResults
    val unitConverter = viewModel.unitConverterResults
    val calculator = viewModel.calculatorResults
    val wikipedia = viewModel.articleResults
    val locations = viewModel.locationResults
    val website = viewModel.websiteResults
    val hiddenResults = viewModel.hiddenResults

    val bestMatch by viewModel.bestMatch

    val query by viewModel.searchQuery
    val isSearchEmpty by viewModel.isSearchEmpty

    val missingCalendarPermission by viewModel.missingCalendarPermission.collectAsState(false)
    val missingShortcutsPermission by viewModel.missingAppShortcutPermission.collectAsState(false)
    val missingContactsPermission by viewModel.missingContactsPermission.collectAsState(false)
    val missingLocationPermission by viewModel.missingLocationPermission.collectAsState(false)
    val missingFilesPermission by viewModel.missingFilesPermission.collectAsState(false)
    val hasProfilesPermission by viewModel.hasProfilesPermission.collectAsState(false)

    val pinnedTags by favoritesVM.pinnedTags.collectAsState(emptyList())
    val selectedTag by favoritesVM.selectedTag.collectAsState(null)
    val compactTags by favoritesVM.compactTags.collectAsState(false)
    val favoritesEditButton by favoritesVM.showEditButton.collectAsState(false)
    val favoritesTagsExpanded by favoritesVM.tagsExpanded.collectAsState(false)

    val expandedCategory: SearchCategory? by viewModel.expandedCategory

    var selectedAppProfileType by remember { mutableStateOf<Profile.Type?>(null) }
    var selectedAppIndex: Int by remember(query) { mutableIntStateOf(-1) }
    val browseScope = rememberCoroutineScope()

    val defaultPage = if (categorySettings.openAlphabetically) 1 else 0
    LaunchedEffect(allAppsEnabled, isSearchEmpty, active, defaultPage) {
        if (allAppsEnabled && isSearchEmpty) {
            browsePager.scrollToPage(defaultPage)
            selectedAppIndex = -1
        }
    }
    var selectedContactIndex: Int by remember(query) { mutableIntStateOf(-1) }
    var selectedFileIndex: Int by remember(query) { mutableIntStateOf(-1) }
    var selectedCalendarIndex: Int by remember(query) { mutableIntStateOf(-1) }
    var selectedLocationIndex: Int by remember(query) { mutableIntStateOf(-1) }
    var selectedShortcutIndex: Int by remember(query) { mutableIntStateOf(-1) }
    var selectedArticleIndex: Int by remember(query) { mutableIntStateOf(-1) }
    var selectedWebsiteIndex: Int by remember(query) { mutableIntStateOf(-1) }

    val showFilters by viewModel.showFilters
    val browseAllApps = isSearchEmpty && allAppsEnabled
    val showCategories = browseAllApps && browsePager.currentPage == 0
    val visibleProfiles = if (browseAllApps && profiles.size > 1) {
        profiles.filter { profileStates[it.type]?.hidden == false }
    } else {
        emptyList()
    }
    val selectedProfile = visibleProfiles.find { it.type == selectedAppProfileType }
        ?: visibleProfiles.firstOrNull()
    val shownApps = when (selectedProfile?.type) {
        Profile.Type.Work -> workApps
        Profile.Type.Private -> privateApps
        else -> apps
    }
    val isSelectedProfileLocked = selectedProfile?.let { profileStates[it.type]?.locked } == true
    val categoryApps = if (browseAllApps && !isSelectedProfileLocked) shownApps.toList() else emptyList()
    val appKeysForPreviews = remember(categoryApps, categorySettings.sort) {
        if (categorySettings.sort == CategoryPreviewSort.MOST_USED) categoryApps.map { it.key }
        else emptyList()
    }
    val categoryLaunchCountsFlow = remember(savedSearchables, appKeysForPreviews) {
        if (appKeysForPreviews.isEmpty()) flowOf(emptyMap()) else savedSearchables.getLaunchCounts(appKeysForPreviews)
    }
    val categoryLaunchCounts by key(appKeysForPreviews) { categoryLaunchCountsFlow.collectAsStateWithLifecycle(emptyMap()) }
    val orderedCategories = remember(categorySettings.order) {
        orderedAppCategories(categorySettings.order)
    }
    val alphabeticalApps = remember(categoryApps, locale) { sortApps(categoryApps, locale) }
    val appsByCategory = remember(alphabeticalApps, categorySettings.overrides) {
        alphabeticalApps.groupBy { app ->
            categorySettings.assignedCategory(app.key) ?: AppCategory.classify(app)
        }
    }
    val cards = remember(appsByCategory, orderedCategories, categoryLaunchCounts) {
        orderedCategories.mapNotNull { category ->
            val categoryItems = appsByCategory[category] ?: return@mapNotNull null
            AppCategoryCardData(
                category = category,
                preview = categoryItems.categoryPreview(categoryLaunchCounts) { it.key },
                hasMore = categoryItems.size > 4,
            )
        }
    }
    val categoryColumns = categorySettings.columns.coerceAtMost(
        ((configuration.screenWidthDp - 40) / 132).coerceAtLeast(1),
    )

    var openCategory by remember(showCategories, selectedProfile?.type, isSelectedProfileLocked, active) {
        mutableStateOf<AppCategory?>(null)
    }
    var customizeCategories by remember(showCategories, active) { mutableStateOf(false) }
    var reorderCategories by remember(showCategories, selectedProfile?.type, active) {
        mutableStateOf<List<AppCategory>?>(null)
    }
    val switchBrowseTab: (Boolean) -> Unit = { showCategories ->
        browseScope.launch { browsePager.animateScrollToPage(if (showCategories) 0 else 1) }
    }

    LaunchedEffect(openCategory, appsByCategory) {
        openCategory?.let { if (it !in appsByCategory) openCategory = null }
    }

    LaunchedEffect(profiles) {
        var previousState: Profile.State? = null
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.profileStates.map { it[Profile.Type.Private] }.collect {

                if (it == previousState) return@collect
                previousState = it

                viewModel.search("")

                if (it?.locked == false && !it.hidden) {
                    val index = profiles.indexOfFirst { p -> p.type == Profile.Type.Private }
                    if (index != -1) {
                        selectedAppProfileType = Profile.Type.Private
                        selectedAppIndex = -1
                    }
                }
            }
        }
    }

    AnimatedContent(
        showFilters,
        modifier = modifier.padding(horizontal = 8.dp),
    ) {
        if (it) {
            BackHandler {
                viewModel.showFilters.value = false
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = if (reverse) Alignment.BottomCenter else Alignment.TopCenter,
            ) {
                SearchFilters(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .background(
                            MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp),
                            MaterialTheme.shapes.medium
                        )
                        .padding(12.dp),
                    filters = viewModel.filters.value,
                    onFiltersChange = {
                        viewModel.setFilters(it)
                    }
                )
            }
        } else {
            val favoritesContent: @Composable (Boolean) -> Unit = { reversed ->
                if (!hideFavs && favoritesEnabled) {
                    SearchFavorites(
                        favorites = favorites,
                        selectedTag = selectedTag,
                        pinnedTags = pinnedTags,
                        tagsExpanded = favoritesTagsExpanded,
                        onSelectTag = { favoritesVM.selectTag(it) },
                        reverse = reversed,
                        onExpandTags = { favoritesVM.setTagsExpanded(it) },
                        compactTags = compactTags,
                        editButton = favoritesEditButton,
                    )
                }
            }
            val appsContent: LazyListScope.(List<Application>) -> Unit = { results ->
                AppResults(
                    apps = results,
                    highlightedItem = bestMatch as? Application,
                    columns = columns,
                    reverse = reverse,
                    showList = showList,
                    selectedIndex = selectedAppIndex,
                    onSelect = { selectedAppIndex = it },
                )
            }
            if (browseAllApps) {
                AppBrowser(
                    pager = browsePager,
                    reverse = reverse,
                    onHeaderScroll = onBrowserScroll,
                    categoriesState = state,
                    alphabeticalState = alphabeticalState,
                    padding = paddingValues,
                    userScrollEnabled = userScrollEnabled,
                    header = {
                        favoritesContent(reverse)
                        if (visibleProfiles.size > 1) {
                            AppProfileControls(
                                profiles = visibleProfiles,
                                selectedProfile = selectedProfile,
                                isProfileLocked = isSelectedProfileLocked,
                                showList = showList,
                                showProfileLockControls = hasProfilesPermission,
                                onProfileSelected = { profile ->
                                    selectedAppProfileType = profile.type
                                    selectedAppIndex = -1
                                    onHideKeyboard()
                                },
                                onProfileLockChange = viewModel::setProfileLock,
                            )
                        }
                        BrowseTabs(
                            categorized = showCategories,
                            onModeSelected = switchBrowseTab,
                            onCustomizeCategories = {
                                customizeCategories = true
                                onHideKeyboard()
                            },
                        )
                    },
                    categories = {
                        AppCategoryCards(
                            cards = cards,
                            settings = categorySettings,
                            columns = categoryColumns,
                            onOpenCategory = { category ->
                                openCategory = category
                                onHideKeyboard()
                            },
                        )
                    },
                    alphabetical = { appsContent(alphabeticalApps) },
                )
            } else {
                LazyColumn(
                    state = state,
                    userScrollEnabled = userScrollEnabled,
                    contentPadding = paddingValues,
                    reverseLayout = reverse,
                ) {
                    item(key = "favorites") { favoritesContent(reverse) }
                    if (!isSearchEmpty) {
                        appsContent(shownApps)

                        ShortcutResults(
                            shortcuts = appShortcuts,
                            missingPermission = missingShortcutsPermission,
                            onPermissionRequest = {
                                viewModel.requestAppShortcutPermission(context as AppCompatActivity)
                            },
                            onPermissionRequestRejected = {
                                viewModel.disableAppShortcutSearch()
                            },
                            reverse = reverse,
                            selectedIndex = selectedShortcutIndex,
                            onSelect = { selectedShortcutIndex = it },
                            highlightedItem = bestMatch as? AppShortcut,
                            truncate = expandedCategory != SearchCategory.Shortcuts,
                            onShowAll = {
                                viewModel.expandCategory(SearchCategory.Shortcuts)
                            },
                        )

                        UnitConverterResults(
                            converters = unitConverter,
                            reverse = reverse,
                            truncate = expandedCategory != SearchCategory.UnitConverter,
                            onShowAll = {
                                viewModel.expandCategory(SearchCategory.UnitConverter)
                            }
                        )

                        CalculatorResults(
                            calculator,
                            reverse = reverse
                        )

                        CalendarResults(
                            events = events,
                            missingPermission = missingCalendarPermission,
                            onPermissionRequest = {
                                viewModel.requestCalendarPermission(context as AppCompatActivity)
                            },
                            onPermissionRequestRejected = {
                                viewModel.disableCalendarSearch()
                            },
                            reverse = reverse,
                            selectedIndex = selectedCalendarIndex,
                            onSelect = { selectedCalendarIndex = it },
                            highlightedItem = bestMatch as? CalendarEvent,
                            truncate = expandedCategory != SearchCategory.Calendar,
                            onShowAll = {
                                viewModel.expandCategory(SearchCategory.Calendar)
                            }
                        )

                        ContactResults(
                            contacts = contacts,
                            missingPermission = missingContactsPermission,
                            onPermissionRequest = {
                                viewModel.requestContactsPermission(context as AppCompatActivity)
                            },
                            onPermissionRequestRejected = {
                                viewModel.disableContactsSearch()
                            },
                            reverse = reverse,
                            selectedIndex = selectedContactIndex,
                            onSelect = { selectedContactIndex = it },
                            highlightedItem = bestMatch as? Contact,
                            truncate = expandedCategory != SearchCategory.Contacts,
                            onShowAll = {
                                viewModel.expandCategory(SearchCategory.Contacts)
                            },
                        )

                        LocationResults(
                            locations = locations,
                            missingPermission = missingLocationPermission,
                            onPermissionRequest = {
                                viewModel.requestLocationPermission(context as AppCompatActivity)
                            },
                            onPermissionRequestRejected = {
                                viewModel.disableLocationSearch()
                            },
                            reverse = reverse,
                            selectedIndex = selectedLocationIndex,
                            onSelect = { selectedLocationIndex = it },
                            highlightedItem = bestMatch as? Location,
                            truncate = expandedCategory != SearchCategory.Location,
                            onShowAll = {
                                viewModel.expandCategory(SearchCategory.Location)
                            }
                        )
                        ArticleResults(
                            articles = wikipedia,
                            selectedIndex = selectedArticleIndex,
                            onSelect = { selectedArticleIndex = it },
                            highlightedItem = bestMatch as? Article,
                            reverse = reverse,
                        )
                        WebsiteResults(
                            websites = website,
                            selectedIndex = selectedWebsiteIndex,
                            onSelect = { selectedWebsiteIndex = it },
                            highlightedItem = bestMatch as? Website,
                            reverse = reverse,
                        )
                        FileResults(
                            files = files,
                            onPermissionRequest = {
                                viewModel.requestFilesPermission(context as AppCompatActivity)
                            },
                            onPermissionRequestRejected = {
                                viewModel.disableFilesSearch()
                            },
                            reverse = reverse,
                            highlightedItem = bestMatch as? File,
                            missingPermission = missingFilesPermission,
                            selectedIndex = selectedFileIndex,
                            onSelect = {
                                selectedFileIndex = it
                            },
                            truncate = expandedCategory != SearchCategory.Files,
                            onShowAll = {
                                viewModel.expandCategory(SearchCategory.Files)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showCategories && active) {
        openCategory?.let { category ->
            val categoryItems = appsByCategory[category]
            if (categoryItems != null) {
                AppCategoryDetailsSheet(category, categoryItems, onDismiss = { openCategory = null })
            }
        }
        if (reorderCategories == null) DismissableBottomSheet(
            expanded = customizeCategories,
            onDismissRequest = { customizeCategories = false },
        ) {
            LazyColumn(contentPadding = PaddingValues(16.dp)) {
                item {
                    AppCategoryPreferences(
                        settings = categorySettings,
                        onChange = searchUiSettings::updateAppCategories,
                        onReorder = {
                            customizeCategories = false
                            reorderCategories = cards.map { it.category }.ifEmpty { orderedCategories }
                        },
                    )
                }
            }
        }
        reorderCategories?.let { order ->
            AppCategoryReorderDialog(
                categories = order,
                columns = categoryColumns,
                onDismiss = { reorderCategories = null },
                onSave = { reordered ->
                    searchUiSettings.updateAppCategories { current ->
                        current.copy(order = mergeCategoryOrder(current.order, reordered))
                    }
                    reorderCategories = null
                },
            )
        }
    }

    val sheetManager = LocalBottomSheetManager.current
    HiddenItemsSheet(
        expanded = sheetManager.hiddenItemsSheetShown.value,
        items = hiddenResults,
        onDismiss = { sheetManager.dismissHiddenItemsSheet() })
}


private fun mergeCategoryOrder(savedOrder: List<String>, reordered: List<AppCategory>): List<String> {
    val moved = reordered.toSet()
    val newOrder = reordered.iterator()
    return orderedAppCategories(savedOrder).map { category ->
        if (category in moved) newOrder.next().name else category.name
    }
}

fun LazyListScope.SingleResult(
    highlight: Boolean = false,
    content: @Composable (() -> Unit)?
) {
    if (content == null) return
    item {
        LauncherCard(
            modifier = Modifier
                .padding(
                    horizontal = 8.dp,
                    vertical = 4.dp,
                ),
            color = if (highlight) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surface.copy(MaterialTheme.transparency.surface)
        ) {
            content()
        }
    }
}

