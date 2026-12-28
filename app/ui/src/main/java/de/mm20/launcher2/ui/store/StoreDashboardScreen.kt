package de.mm20.launcher2.ui.store

import de.mm20.launcher2.ui.component.dialogs.TelosDropdownMenu
import de.mm20.launcher2.ui.component.virtualAppPopup
import de.mm20.launcher2.ui.component.rememberVirtualTabHistory
import de.mm20.launcher2.ui.component.TelosCyberHeading
import de.mm20.launcher2.i18n.R as I18nR
import de.mm20.launcher2.base.R as BaseR

import androidx.compose.ui.res.stringResource
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import org.koin.compose.koinInject
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import de.mm20.launcher2.applock.SettingsDeepLinkContract
import de.mm20.launcher2.store.catalog.RecommendedCategory
import de.mm20.launcher2.store.model.projectPageUrl
import de.mm20.launcher2.ui.component.TelosCyber
import de.mm20.launcher2.ui.component.TelosTechPill
import de.mm20.launcher2.ui.locals.LocalBackStack
import de.mm20.launcher2.ui.media.MediaFrame
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/**
 * INVARIANT: Telos Store apps in StoreDashboardScreen must always remain sorted alphabetically via .sortedBy { it.localizedName(...) }.
 * Store origin labels and mini-icons must be displayed on StoreItemRow and AppDetailsScreen, and any frozen 3rd-party store
 * package must be unfrozen via freezeManager.unfreeze(..., fromUser = true) prior to launching store intents.
 *
 * [addUrl] is an address or obtainium:// link to add right away (from a link that opened the Store).
 */
@Serializable
data class StoreDashboardRoute(
    val addUrl: String = "",
    val initialQuery: String = "",
    val recommendedCategory: RecommendedCategory? = null,
) : NavKey

@Composable
fun StoreDashboardScreen(
    initialLink: String = "",
    initialQuery: String = "",
    recommendedCategory: RecommendedCategory? = null,
) {
    val viewModel: StoreViewModel = viewModel()
    val backStack = LocalBackStack.current
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    val rows by viewModel.visibleRows.collectAsStateWithLifecycle()
    val allRows by viewModel.rows.collectAsStateWithLifecycle()
    val installStates by viewModel.installStates.collectAsStateWithLifecycle()
    val checking by viewModel.checking.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val category by viewModel.category.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val installationError by viewModel.installationError.collectAsStateWithLifecycle()
    val disabledTelos by viewModel.disabledTelosApps.collectAsStateWithLifecycle()
    val trackedUrls by viewModel.trackedUrls.collectAsStateWithLifecycle()
    val playStoreInstalled = viewModel.playStoreInstalled
    val playApps by viewModel.visiblePlayApps.collectAsStateWithLifecycle()
    val allPlayApps by viewModel.playApps.collectAsStateWithLifecycle()
    val playChecking by viewModel.playChecking.collectAsStateWithLifecycle()
    val playQuery by viewModel.playQuery.collectAsStateWithLifecycle()
    val playFilterUpdates by viewModel.playFilterUpdates.collectAsStateWithLifecycle()
    val global by viewModel.global.collectAsStateWithLifecycle()
    val playTabIndex = if (playStoreInstalled) 3 else -1

    var savedTab by de.mm20.launcher2.ui.component.rememberPersistentUiState("store.tab", 0)
    var deepLinkTab by rememberSaveable(recommendedCategory) { mutableStateOf<Int?>(recommendedCategory?.let { 2 }) }
    val tab = deepLinkTab ?: savedTab
    fun selectTab(value: Int) {
        deepLinkTab = value.takeIf { recommendedCategory != null }
        if (recommendedCategory == null) savedTab = value
    }
    val tabHistory = rememberVirtualTabHistory(tab, ::selectTab)
    var showAdd by remember { mutableStateOf(false) }
    var addPrefill by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var showInstalled by remember { mutableStateOf(false) }
    var showTerminal by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    // an address that opened the Store is handled once, not again after a rotation
    var linkHandled by rememberSaveable(initialLink) { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.checkAll() }
    LaunchedEffect(playStoreInstalled) {
        if (playStoreInstalled) {
            viewModel.playFilterUpdates.value = true
            viewModel.refreshPlayApps()
            viewModel.checkPlayUpdates()
        }
    }
    LaunchedEffect(initialLink, initialQuery) {
        if (linkHandled) return@LaunchedEffect
        linkHandled = true
        if (initialQuery.isNotBlank()) {
            viewModel.query.value = initialQuery
        } else {
            viewModel.handleLink(initialLink) { url ->
                addPrefill = url
                showAdd = true
            }
        }
    }
    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.consumeMessage()
        }
    }

    val localPackagePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            context.startActivity(
                android.content.Intent(context, ApkInstallActivity::class.java).apply {
                    putParcelableArrayListExtra(ApkInstallActivity.EXTRA_URIS, ArrayList(uris))
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },
            )
        }
    }

    installationError?.let { error ->
        AlertDialog(containerColor = virtualAppPopup(), onDismissRequest = viewModel::consumeInstallationError,
            title = { TelosCyberHeading {  Text(stringResource(I18nR.string.au_store_msg_install_failed))  } },
            text = { androidx.compose.foundation.text.selection.SelectionContainer {
                Text(error, modifier = Modifier.verticalScroll(rememberScrollState()))
            } },
            confirmButton = { TextButton(onClick = viewModel::consumeInstallationError) {
                Text(stringResource(I18nR.string.hc_close))
            } })
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.import(uri)
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.export(uri)
    }

    MediaFrame(stringResource(I18nR.string.hf_store_title), askNotifications = true, actions = {
        if (tab == 0 || tab == playTabIndex) {
            IconButton(
                onClick = {
                    if (tab == playTabIndex) viewModel.checkPlayUpdates() else viewModel.checkAll()
                },
                enabled = if (tab == playTabIndex) !playChecking else !checking,
            ) {
                if ((tab == playTabIndex && playChecking) || (tab == 0 && checking)) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(painterResource(BaseR.drawable.download_24px), contentDescription = stringResource(I18nR.string.hc_check_for_updates))
                }
            }
            IconButton(onClick = { showTerminal = true }) {
                Icon(painterResource(BaseR.drawable.terminal_24px), contentDescription = "Terminal Logs", tint = MaterialTheme.colorScheme.primary)
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(painterResource(BaseR.drawable.more_vert_24px), contentDescription = stringResource(I18nR.string.hc_more))
                }
                TelosDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(I18nR.string.store_installer_open_local_file)) },
                        onClick = {
                            menuOpen = false
                            localPackagePicker.launch(arrayOf("*/*"))
                        },
                    )
                    if (tab == 0) {
                        DropdownMenuItem(text = { Text(stringResource(I18nR.string.hc_add_installed_apps)) }, onClick = { menuOpen = false; showInstalled = true })
                        DropdownMenuItem(text = { Text(stringResource(I18nR.string.hc_import_obtainium_file)) }, onClick = { menuOpen = false; importPicker.launch(arrayOf("*/*")) })
                        DropdownMenuItem(text = { Text(stringResource(I18nR.string.hc_export_obtainium_file)) }, onClick = { menuOpen = false; exportPicker.launch("telos-store-export.json") })
                        DropdownMenuItem(text = { Text(stringResource(I18nR.string.hc_store_settings)) }, onClick = { menuOpen = false; showSettings = true })
                    } else {
                        DropdownMenuItem(text = { Text(stringResource(I18nR.string.store_play_open_my_apps)) }, onClick = {
                            menuOpen = false
                            PlayStoreInventory.openPlayUpdates(context)
                        })
                    }
                }
            }
        }
    }) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                if (checking || playChecking) {
                    androidx.compose.material3.LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(2.dp)
                    )
                    Text(
                        text = stringResource(I18nR.string.store_checking_updates),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }
                                val freezeManager: de.mm20.launcher2.freeze.FreezeManager = koinInject()
                val preferredStorePkg = PlayStoreInventory.getPreferredStorePackage(context)
                val preferredStoreTitle = PlayStoreInventory.getPreferredStoreTitle(context)
                val showStoreTab = preferredStorePkg != null
                val playTabIndex = if (showStoreTab) 3 else -1

                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TelosTechPill(stringResource(I18nR.string.hc_apps), tab == 0, { tabHistory.select(0) }, accentColor = TelosCyber.NeonCyan)
                    TelosTechPill(stringResource(I18nR.string.hc_telos_apps), tab == 1, { tabHistory.select(1) }, accentColor = TelosCyber.NeonGreen)
                    TelosTechPill(stringResource(I18nR.string.recommendation_tab_label), tab == 2, { tabHistory.select(2) }, accentColor = TelosCyber.NeonOrange)
                    if (showStoreTab) {
                        TelosTechPill(
                            preferredStoreTitle,
                            false,
                            {
                                scope.launch {
                                    PlayStoreInventory.openPreferredStoreUpdates(context, freezeManager)
                                }
                            },
                            accentColor = TelosCyber.NeonMagenta,
                        )
                    }
                }
                if (tab == 0 && categories.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item {
                            de.mm20.launcher2.ui.component.Tooltip(stringResource(I18nR.string.hf_store_filter_all)) {
                                TelosTechPill(
                                    text = "ALL",
                                    isSelected = category == null,
                                    onClick = { viewModel.category.value = null },
                                    accentColor = TelosCyber.NeonCyan,
                                )
                            }
                        }
                        items(categories) { cat ->
                            val initial = remember(cat) { cat.trim().take(2).uppercase().ifBlank { "#" } }
                            de.mm20.launcher2.ui.component.Tooltip(cat) {
                                TelosTechPill(
                                    text = initial,
                                    isSelected = category == cat,
                                    onClick = { viewModel.category.value = if (category == cat) null else cat },
                                    accentColor = TelosCyber.accentFor(cat.hashCode()),
                                )
                            }
                        }
                    }
                }
                if (tab == 0) {
                    var selectedDetailId by rememberSaveable { mutableStateOf<String?>(null) }
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                        val sideBySide = de.mm20.launcher2.ui.layout.AdaptiveLayoutPolicy.sideBySide(
                            maxWidth.value,
                            maxHeight.value,
                            androidx.compose.ui.platform.LocalDensity.current.fontScale,
                        )
                        val openApp: (StoreRow) -> Unit = { row ->
                            if (sideBySide) selectedDetailId = row.item.id
                            else backStack.add(AppDetailsRoute(itemId = row.item.id))
                        }
                        if (sideBySide && selectedDetailId != null) {
                            Row(Modifier.fillMaxSize()) {
                                Box(Modifier.weight(0.46f).fillMaxSize()) {
                                    AppsTab(
                                        rows = rows,
                                        totalCount = allRows.size,
                                        updateCount = allRows.count { it.updateAvailable },
                                        installStates = installStates,
                                        query = query,
                                        filter = filter,
                                        category = category,
                                        categories = categories,
                                        onQuery = { viewModel.query.value = it },
                                        onFilter = { viewModel.filter.value = it },
                                        onCategory = { viewModel.category.value = it },
                                        onOpen = openApp,
                                        onAction = { viewModel.onAppActionClicked(it.item) },
                                        onUpdateAll = { viewModel.updateAll() },
                                        checking = checking,
                                        onRefresh = { viewModel.checkAll() },
                                        lastCheck = global.lastCheckMillis,
                                    )
                                }
                                androidx.compose.material3.VerticalDivider()
                                Box(Modifier.weight(0.54f).fillMaxSize()) {
                                    AppDetailsScreen(itemId = selectedDetailId!!)
                                }
                            }
                        } else {
                            AppsTab(
                                rows = rows,
                                totalCount = allRows.size,
                                updateCount = allRows.count { it.updateAvailable },
                                installStates = installStates,
                                query = query,
                                filter = filter,
                                category = category,
                                categories = categories,
                                onQuery = { viewModel.query.value = it },
                                onFilter = { viewModel.filter.value = it },
                                onCategory = { viewModel.category.value = it },
                                onOpen = openApp,
                                onAction = { viewModel.onAppActionClicked(it.item) },
                                onUpdateAll = { viewModel.updateAll() },
                                checking = checking,
                                onRefresh = { viewModel.checkAll() },
                                lastCheck = global.lastCheckMillis,
                            )
                        }
                    }
                } else if (tab == 1) {
                    TelosAppsTab(
                        disabled = disabledTelos,
                        onToggle = { app, enabled -> viewModel.setTelosAppEnabled(app.key, enabled) },
                        onOpen = { app ->
                            context.startActivity(
                                Intent().setClassName(context.packageName, SettingsDeepLinkContract.ACTIVITY_CLASS_NAME)
                                    .putExtra(SettingsDeepLinkContract.EXTRA_ROUTE, app.route)
                                    .apply { app.commsTab?.let { putExtra(SettingsDeepLinkContract.EXTRA_COMMS_TAB, it) } }
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        },
                    )
                } else if (tab == 2) {
                    RecommendedTab(
                        tracked = trackedUrls,
                        firstCategory = recommendedCategory,
                        onAdd = { app, done ->
                            viewModel.addRecommended(app) { error ->
                                done()
                                if (error != null) Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                            }
                        },
                    )
                }
            }
            if (tab == 0) {
                FloatingActionButton(
                    onClick = { addPrefill = ""; showAdd = true },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp),
                ) {
                    Icon(painterResource(BaseR.drawable.add_24px), contentDescription = stringResource(I18nR.string.hc_add_app))
                }
            } else if (playStoreInstalled && tab == playTabIndex) {
                FloatingActionButton(
                    onClick = { viewModel.updateAllPlayApps() },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp),
                ) {
                    Icon(painterResource(BaseR.drawable.download_24px), contentDescription = stringResource(I18nR.string.store_play_unfreeze_update))
                }
            }
        }
    }

    StoreUpdateConsent(viewModel)
    CyberTerminalSheet(showTerminal, onDismiss = { showTerminal = false })
    if (showAdd) AddAppDialog(viewModel, addPrefill) { showAdd = false }
    if (showSettings) StoreSettingsDialog(viewModel) { showSettings = false }
    if (showInstalled) InstalledAppsDialog(viewModel) { showInstalled = false }
}

// ---------------------------------------------------------------------------------------------
