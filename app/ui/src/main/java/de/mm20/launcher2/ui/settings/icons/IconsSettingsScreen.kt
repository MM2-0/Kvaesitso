package de.mm20.launcher2.ui.settings.icons
import de.mm20.launcher2.i18n.R as I18nR
import de.mm20.launcher2.base.R as BaseR

import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.border
import kotlin.math.roundToInt
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import de.mm20.launcher2.icons.IconPack
import de.mm20.launcher2.icons.LauncherIcon
import de.mm20.launcher2.preferences.IconShape
import de.mm20.launcher2.preferences.NotificationBadgeStyle
import de.mm20.launcher2.preferences.ui.GridSettings
import de.mm20.launcher2.ui.component.DismissableBottomSheet
import de.mm20.launcher2.ui.locals.LocalBackStack
import de.mm20.launcher2.ui.settings.folders.CreateFolderRoute
import de.mm20.launcher2.ui.component.ShapedLauncherIcon
import de.mm20.launcher2.ui.component.getShape
import de.mm20.launcher2.ui.component.preferences.ColorPreference
import de.mm20.launcher2.ui.component.preferences.GuardedPreference
import de.mm20.launcher2.ui.component.preferences.ListPreference
import de.mm20.launcher2.ui.component.preferences.Preference
import de.mm20.launcher2.ui.component.preferences.PreferenceCategory
import de.mm20.launcher2.ui.component.preferences.PreferenceScreen
import de.mm20.launcher2.ui.component.preferences.SliderPreference
import de.mm20.launcher2.ui.component.preferences.SwitchPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
data object IconsSettingsRoute : NavKey

@Composable
fun IconsSettingsScreen() {
    val viewModel: IconsSettingsScreenVM = viewModel(factory = IconsSettingsScreenVM.Factory)
    val context = LocalContext.current
    val backStack = LocalBackStack.current

    val grid by viewModel.grid.collectAsStateWithLifecycle(GridSettings())
    val homeGrid by viewModel.homeGrid.collectAsStateWithLifecycle(GridSettings())
    val drawerGrid by viewModel.drawerGrid.collectAsStateWithLifecycle(GridSettings())

    val drawerFullWidth by viewModel.drawerFullWidth.collectAsStateWithLifecycle(true)
    val drawerSearchAtStart by viewModel.drawerSearchAtStart.collectAsStateWithLifecycle(false)
    val drawerBackgroundEnabled by viewModel.drawerBackgroundEnabled.collectAsStateWithLifecycle(true)
    val drawerBackgroundColor by viewModel.drawerBackgroundColor.collectAsStateWithLifecycle(null)
    val drawerBackgroundBlur by viewModel.drawerBackgroundBlur.collectAsStateWithLifecycle(32)
    val drawerBackgroundOpacity by viewModel.drawerBackgroundOpacity.collectAsStateWithLifecycle(0.35f)
    val folderBackgroundColor by viewModel.folderBackgroundColor.collectAsStateWithLifecycle(null)
    val folderCoverEnabled by viewModel.folderCoverEnabled.collectAsStateWithLifecycle(true)

    val icons by viewModel.icons.collectAsStateWithLifecycle(null)
    val density = LocalDensity.current
    val iconShape by viewModel.iconShape.collectAsStateWithLifecycle(IconShape.PlatformDefault)

    val installedIconPacks by viewModel.installedIconPacks.collectAsState(emptyList())

    var showIconPackSheet by rememberSaveable { mutableStateOf(false) }

    val hasNotificationsPermission by viewModel.hasNotificationsPermission.collectAsStateWithLifecycle(
        null
    )
    val hasAttemptedNotificationsPermissionRequest by
        viewModel.hasAttemptedNotificationsPermissionRequest.collectAsStateWithLifecycle(false)

    val notificationBadges by viewModel.notificationBadges.collectAsStateWithLifecycle(null)
    val notificationBadgeStyle by viewModel.notificationBadgeStyle.collectAsStateWithLifecycle(null)
    val notificationBadgeColor by viewModel.notificationBadgeColor.collectAsStateWithLifecycle(null)
    val cloudFileBadges by viewModel.cloudFileBadges.collectAsStateWithLifecycle(null)
    val suspendedAppBadges by viewModel.suspendedAppBadges.collectAsStateWithLifecycle(null)
    val shortcutBadges by viewModel.shortcutBadges.collectAsStateWithLifecycle(null)
    val pluginBadges by viewModel.pluginBadges.collectAsStateWithLifecycle(null)

    val iconSize = with(density) { grid.iconSize.dp.toPx() }.toInt()

    val previewIcons = remember(iconSize) {
        viewModel.getPreviewIcons(iconSize)
    }.collectAsState(
        emptyList()
    )

    PreferenceScreen(title = stringResource(id = I18nR.string.preference_screen_icons)) {
        item {
            PreferenceCategory(title = stringResource(I18nR.string.preference_category_grid)) {
                SliderPreference(
                    title = stringResource(I18nR.string.preference_grid_icon_size),
                    value = grid.iconSize,
                    step = 8,
                    min = 32,
                    max = 64,
                    onValueChanged = {
                        viewModel.setIconSize(it)
                    }
                )
                SwitchPreference(
                    title = stringResource(I18nR.string.preference_grid_labels),
                    summary = stringResource(I18nR.string.preference_grid_labels_summary),
                    value = grid.showLabels,
                    onValueChanged = {
                        viewModel.setShowLabels(it)
                    }
                )
                AnimatedVisibility(grid.showLabels) {
                    Column {
                        SliderPreference(
                            title = stringResource(I18nR.string.preference_grid_label_size),
                            value = grid.labelSize.toInt(),
                            min = 8,
                            max = 24,
                            onValueChanged = { viewModel.setGridLabelSize(it.toFloat()) }
                        )
                        ListPreference(
                            title = stringResource(I18nR.string.preference_grid_label_max_lines),
                            items = listOf("1" to 1, "2" to 2),
                            value = grid.labelMaxLines,
                            onValueChanged = { if (it != null) viewModel.setGridLabelMaxLines(it) }
                        )
                        SwitchPreference(
                            title = stringResource(I18nR.string.preference_grid_label_shadow),
                            value = grid.labelShadow,
                            onValueChanged = { viewModel.setGridLabelShadow(it) }
                        )
                        ColorPreference(
                            title = stringResource(I18nR.string.preference_grid_label_color),
                            value = grid.labelColor?.let { Color(it) },
                            onValueChanged = { viewModel.setGridLabelColor(it?.toArgb()) }
                        )
                    }
                }
                SwitchPreference(
                    title = stringResource(I18nR.string.preference_grid_list_style),
                    summary = stringResource(I18nR.string.preference_grid_list_style_summary),
                    value = grid.showList,
                    onValueChanged = {
                        viewModel.setShowList(it)
                    }
                )
                AnimatedVisibility(
                    grid.showList
                ) {
                    SwitchPreference(
                        title = stringResource(I18nR.string.preference_grid_list_icons),
                        summary = stringResource(I18nR.string.preference_grid_list_icons_summary),
                        value = grid.showListIcons,
                        onValueChanged = {
                            viewModel.setShowListIcons(it)
                        }
                    )
                }
                SliderPreference(
                    title = stringResource(I18nR.string.preference_grid_column_count),
                    value = grid.columnCount,
                    min = 3,
                    max = 12,
                    onValueChanged = {
                        viewModel.setColumnCount(it)
                    }
                )
            }
        }
        item {
            PreferenceCategory(title = stringResource(I18nR.string.preference_category_grid_home)) {
                var override by remember { mutableStateOf(false) }
                LaunchedEffect(homeGrid) {
                    override = homeGrid.columnCount != grid.columnCount || homeGrid.iconSize != grid.iconSize
                }
                SwitchPreference(
                    title = stringResource(I18nR.string.preference_override_home_grid),
                    value = override,
                    onValueChanged = {
                        override = it
                        if (!it) {
                            viewModel.setHomeGridColumnCount(null)
                            viewModel.setHomeGridIconSize(null)
                        }
                    }
                )
                AnimatedVisibility(override) {
                    Column {
                        SliderPreference(
                            title = stringResource(I18nR.string.preference_grid_column_count),
                            value = homeGrid.columnCount,
                            min = 3,
                            max = 12,
                            onValueChanged = { viewModel.setHomeGridColumnCount(it) }
                        )
                        SliderPreference(
                            title = stringResource(I18nR.string.preference_grid_icon_size),
                            value = homeGrid.iconSize,
                            step = 8,
                            min = 32,
                            max = 64,
                            onValueChanged = { viewModel.setHomeGridIconSize(it) }
                        )
                    }
                }
            }
        }
        item {
            PreferenceCategory(title = stringResource(I18nR.string.preference_category_grid_drawer)) {
                SwitchPreference(
                    title = stringResource(I18nR.string.preference_drawer_full_width),
                    value = drawerFullWidth,
                    onValueChanged = viewModel::setDrawerFullWidth,
                )
                SwitchPreference(
                    title = stringResource(I18nR.string.preference_drawer_search_start),
                    summary = stringResource(I18nR.string.preference_drawer_search_start_summary),
                    value = drawerSearchAtStart,
                    onValueChanged = viewModel::setDrawerSearchAtStart,
                )
                var override by remember { mutableStateOf(false) }
                LaunchedEffect(drawerGrid) {
                    override = drawerGrid.columnCount != grid.columnCount || drawerGrid.iconSize != grid.iconSize
                }
                SwitchPreference(
                    title = stringResource(I18nR.string.preference_override_search_grid),
                    value = override,
                    onValueChanged = {
                        override = it
                        if (!it) {
                            viewModel.setDrawerGridColumnCount(null)
                            viewModel.setDrawerGridIconSize(null)
                        }
                    }
                )
                AnimatedVisibility(override || !drawerFullWidth) {
                    Column {
                        SliderPreference(
                            title = stringResource(I18nR.string.preference_grid_column_count),
                            value = drawerGrid.columnCount,
                            min = 3,
                            max = 12,
                            onValueChanged = { viewModel.setDrawerGridColumnCount(it) }
                        )
                    }
                }
                AnimatedVisibility(override) {
                    Column {
                        SliderPreference(
                            title = stringResource(I18nR.string.preference_grid_icon_size),
                            value = drawerGrid.iconSize,
                            step = 8,
                            min = 32,
                            max = 64,
                            onValueChanged = { viewModel.setDrawerGridIconSize(it) }
                        )
                    }
                }
                SwitchPreference(
                    title = stringResource(I18nR.string.preference_drawer_background),
                    summary = stringResource(I18nR.string.preference_drawer_background_summary),
                    value = drawerBackgroundEnabled,
                    onValueChanged = { viewModel.setDrawerBackgroundEnabled(it) }
                )
                AnimatedVisibility(drawerBackgroundEnabled) {
                    Column {
                        SliderPreference(
                            title = stringResource(I18nR.string.preference_dock_background_blur),
                            value = drawerBackgroundBlur,
                            min = 0, max = 100,
                            onValueChanged = viewModel::setDrawerBackgroundBlur,
                        )
                        ColorPreference(
                            title = stringResource(I18nR.string.preference_dock_background_color),
                            value = drawerBackgroundColor?.let { Color(it) },
                            onValueChanged = { viewModel.setDrawerBackgroundColor(it?.toArgb()) }
                        )
                        SliderPreference(
                            title = stringResource(I18nR.string.preference_dock_background_opacity),
                            value = (drawerBackgroundOpacity * 100).roundToInt(),
                            min = 0,
                            max = 100,
                            onValueChanged = { viewModel.setDrawerBackgroundOpacity(it / 100f) }
                        )
                    }
                }
            }
        }
        item {
            PreferenceCategory(title = stringResource(I18nR.string.preference_category_grid_folders)) {
                Preference(
                    title = stringResource(I18nR.string.preference_screen_create_folder),
                    summary = stringResource(I18nR.string.preference_create_folder_summary),
                    onClick = { backStack.add(CreateFolderRoute) },
                )
                ColorPreference(
                    title = stringResource(I18nR.string.preference_folder_background_color),
                    value = folderBackgroundColor?.let { Color(it) },
                    onValueChanged = { viewModel.setFolderBackgroundColor(it?.toArgb()) }
                )
                SwitchPreference(
                    title = stringResource(I18nR.string.preference_folder_cover),
                    summary = stringResource(I18nR.string.preference_folder_cover_summary),
                    value = folderCoverEnabled,
                    onValueChanged = { viewModel.setFolderCoverEnabled(it) }
                )
            }
        }
        item {
            PreferenceCategory(stringResource(I18nR.string.preference_category_icons)) {
                if (previewIcons.value.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerLow,
                                MaterialTheme.shapes.extraSmall
                            )
                            .padding(vertical = 24.dp, horizontal = 8.dp)
                    ) {
                        for (icon in previewIcons.value) {
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                ShapedLauncherIcon(size = grid.iconSize.dp, icon = { icon })
                            }
                        }
                    }
                }
                IconShapePreference(
                    title = stringResource(I18nR.string.preference_icon_shape),
                    summary = getShapeName(iconShape),
                    value = iconShape,
                    onValueChanged = {
                        viewModel.setIconShape(it)
                    }
                )
                SwitchPreference(
                    title = stringResource(I18nR.string.preference_enforce_icon_shape),
                    summary = stringResource(I18nR.string.preference_enforce_icon_shape_summary),
                    value = icons?.adaptify == true,
                    onValueChanged = {
                        viewModel.setAdaptifyLegacyIcons(it)
                    }
                )
                SwitchPreference(
                    title = stringResource(I18nR.string.preference_themed_icons),
                    summary = stringResource(I18nR.string.preference_themed_icons_summary),
                    value = icons?.themedIcons == true,
                    onValueChanged = {
                        viewModel.setThemedIcons(it)
                    }
                )
                SwitchPreference(
                    title = stringResource(I18nR.string.preference_force_themed_icons),
                    summary = stringResource(I18nR.string.preference_force_themed_icons_summary),
                    value = icons?.forceThemed == true,
                    enabled = icons?.themedIcons == true,
                    onValueChanged = {
                        viewModel.setForceThemedIcons(it)
                    }
                )
                val iconPack by remember {
                    derivedStateOf { installedIconPacks.firstOrNull { it.packageName == icons?.iconPack } }
                }
                val items = installedIconPacks.map {
                    it.name to it
                }
                Preference(
                    title = stringResource(I18nR.string.preference_icon_pack),
                    summary = if (items.size <= 1) {
                        stringResource(I18nR.string.preference_icon_pack_summary_empty)
                    } else {
                        iconPack?.let { iconPackName(it) } ?: stringResource(I18nR.string.preference_value_system_default)
                    },
                    enabled = installedIconPacks.size > 1,
                    onClick = {
                        showIconPackSheet = true
                    },
                )
            }
        }
        item {
            var selectedStyle by remember {
                mutableStateOf(de.mm20.launcher2.search.TelosIconThemeEngine.getStyle(context))
            }
            var universalAutoTheme by remember {
                mutableStateOf(de.mm20.launcher2.search.TelosIconThemeEngine.isUniversalAutoThemeEnabled(context))
            }
            PreferenceCategory(
                title = stringResource(I18nR.string.telos_icon_theme_category),
            ) {
                ListPreference(
                    title = stringResource(I18nR.string.telos_icon_theme_style_title),
                    items = listOf(
                        stringResource(I18nR.string.telos_icon_theme_style_auto) to de.mm20.launcher2.search.TelosIconStyle.AUTO_DUAL,
                        stringResource(I18nR.string.telos_icon_theme_style_light) to de.mm20.launcher2.search.TelosIconStyle.VIBRANT_LIGHT,
                        stringResource(I18nR.string.telos_icon_theme_style_dark) to de.mm20.launcher2.search.TelosIconStyle.OBSIDIAN_DARK,
                        stringResource(I18nR.string.telos_icon_theme_style_monet) to de.mm20.launcher2.search.TelosIconStyle.MONET_TINTED,
                    ),
                    value = selectedStyle,
                    onValueChanged = { style ->
                        selectedStyle = style
                        de.mm20.launcher2.search.TelosIconThemeEngine.setStyle(context, style)
                    },
                )
                SwitchPreference(
                    title = stringResource(I18nR.string.telos_icon_theme_universal_title),
                    summary = stringResource(I18nR.string.telos_icon_theme_universal_summary),
                    value = universalAutoTheme,
                    onValueChanged = { enabled ->
                        universalAutoTheme = enabled
                        de.mm20.launcher2.search.TelosIconThemeEngine.setUniversalAutoThemeEnabled(context, enabled)
                    },
                )
                Preference(
                    icon = BaseR.drawable.palette_24px,
                    title = stringResource(I18nR.string.telos_icon_theme_rondo_all_title),
                    summary = stringResource(I18nR.string.telos_icon_theme_rondo_all_summary),
                    onClick = {
                        viewModel.setIconShape(IconShape.Circle)
                        viewModel.setIconPack(null)
                        selectedStyle = de.mm20.launcher2.search.TelosIconStyle.VIBRANT_LIGHT
                        universalAutoTheme = true
                        de.mm20.launcher2.search.TelosIconThemeEngine.setStyle(
                            context,
                            de.mm20.launcher2.search.TelosIconStyle.VIBRANT_LIGHT,
                        )
                        de.mm20.launcher2.search.TelosIconThemeEngine.setUniversalAutoThemeEnabled(context, true)
                        android.widget.Toast.makeText(
                            context,
                            context.getString(I18nR.string.telos_icon_theme_rondo_all_done),
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                    },
                )
            }
        }
        item {
            PreferenceCategory(
                title = stringResource(I18nR.string.preference_category_badges),
            ) {
                GuardedPreference(
                    locked = hasNotificationsPermission == false,
                    description = stringResource(I18nR.string.missing_permission_notification_badges),
                    onUnlock = {
                        viewModel.requestNotificationsPermission(context as AppCompatActivity)
                    },
                    showRestrictedSettingsHint = hasAttemptedNotificationsPermissionRequest,
                ) {
                    SwitchPreference(
                        title = stringResource(I18nR.string.preference_notification_badges),
                        summary = stringResource(I18nR.string.preference_notification_badges_summary),
                        enabled = hasNotificationsPermission != false,
                        value = notificationBadges == true && hasNotificationsPermission == true,
                        onValueChanged = {
                            viewModel.setNotifications(it)
                        }
                    )
                }
                AnimatedVisibility(notificationBadges == true && hasNotificationsPermission == true) {
                    Column {
                        ListPreference(
                            title = stringResource(I18nR.string.preference_notification_badge_style),
                            iconPadding = true,
                            items = listOf(
                                stringResource(I18nR.string.preference_badge_style_dot) to NotificationBadgeStyle.Dot,
                                stringResource(I18nR.string.preference_badge_style_count) to NotificationBadgeStyle.Count,
                            ),
                            value = notificationBadgeStyle ?: NotificationBadgeStyle.Dot,
                            onValueChanged = { viewModel.setNotificationBadgeStyle(it) },
                        )
                        ColorPreference(
                            title = stringResource(I18nR.string.preference_badge_color),
                            summary = stringResource(I18nR.string.preference_badge_color_summary),
                            value = notificationBadgeColor?.let { Color(it) },
                            onValueChanged = { viewModel.setNotificationBadgeColor(it?.toArgb()) },
                        )
                    }
                }
                SwitchPreference(
                    title = stringResource(I18nR.string.preference_cloud_badges),
                    summary = stringResource(I18nR.string.preference_cloud_badges_summary),
                    value = cloudFileBadges == true,
                    onValueChanged = {
                        viewModel.setCloudFiles(it)
                    }
                )
                SwitchPreference(
                    title = stringResource(I18nR.string.preference_suspended_badges),
                    summary = stringResource(I18nR.string.preference_suspended_badges_summary),
                    value = suspendedAppBadges == true,
                    onValueChanged = {
                        viewModel.setSuspendedApps(it)
                    }
                )
                SwitchPreference(
                    title = stringResource(I18nR.string.preference_shortcut_badges),
                    summary = stringResource(I18nR.string.preference_shortcut_badges_summary),
                    value = shortcutBadges == true,
                    onValueChanged = {
                        viewModel.setShortcuts(it)
                    }
                )
                SwitchPreference(
                    title = stringResource(I18nR.string.preference_plugin_badges),
                    summary = stringResource(I18nR.string.preference_plugin_badges_summary),
                    value = pluginBadges == true,
                    onValueChanged = {
                        viewModel.setPluginBadges(it)
                    }
                )
            }
        }
    }

    val themedIconsEnabled = icons?.themedIcons == true
    val iconPackPreviewIcons = remember(installedIconPacks, iconSize, grid.columnCount, themedIconsEnabled) {
        installedIconPacks.associate {
            it.packageName to viewModel.getIconPackPreviewIcons(
                context,
                it,
                grid.columnCount,
                iconSize,
                themedIconsEnabled
            )
        }
    }

    IconPackSelectorSheet(
        expanded = showIconPackSheet,
        installedIconPacks,
        iconPackPreviewIcons = iconPackPreviewIcons,
        columns = grid.columnCount,
        selectedPackage = icons?.iconPack.orEmpty(),
        onSelect = {
            viewModel.setIconPack(it.packageName)
            showIconPackSheet = false
        },
        onDismiss = { showIconPackSheet = false },
    )
}

@Composable
private fun IconPackSelectorSheet(
    expanded: Boolean,
    installedIconPacks: List<IconPack>,
    iconPackPreviewIcons: Map<String, Flow<List<LauncherIcon>>>,
    columns: Int,
    selectedPackage: String,
    onSelect: (IconPack) -> Unit,
    onDismiss: () -> Unit,
) {
    DismissableBottomSheet(expanded = expanded, onDismissRequest = onDismiss) {
        val xs = MaterialTheme.shapes.extraSmall
        val md = MaterialTheme.shapes.medium

        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 16.dp + WindowInsets.navigationBars.asPaddingValues()
                    .calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(installedIconPacks.size) {

                val pack = installedIconPacks[it]


                Column(
                    modifier = Modifier
                        .clip(when {
                            installedIconPacks.size == 1 -> md
                            it == 0 -> md.copy(
                                bottomStart = xs.bottomStart,
                                bottomEnd = xs.bottomEnd,
                            )
                            it == installedIconPacks.lastIndex -> md.copy(
                                topStart = xs.topStart,
                                topEnd = xs.topEnd,
                            )
                            else -> xs
                        })
                        .background(
                            MaterialTheme.colorScheme.surfaceBright,
                        )
                        .clickable {
                            onSelect(pack)
                        }
                ) {
                    val icons by remember(iconPackPreviewIcons, pack) { iconPackPreviewIcons[pack.packageName] ?: kotlinx.coroutines.flow.flowOf(null) }.collectAsState(null)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp, bottom = 16.dp)
                            .height(48.dp)
                    ) {
                        if (icons == null) {
                            for (i in 0 until columns) {
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ShapedLauncherIcon(size = 48.dp, icon = { null })
                                }
                            }
                        } else {
                            for (icon in icons!!) {
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ShapedLauncherIcon(size = 48.dp, icon = { icon })
                                }
                            }
                            for (i in 0..<(columns - icons!!.size)) {
                                Box(
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }


                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = iconPackName(pack),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        if (pack.packageName == selectedPackage) {
                            Icon(
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(20.dp),
                                painter = painterResource(BaseR.drawable.check_24px),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (pack.themed) {
                            Icon(
                                modifier = Modifier
                                    .size(20.dp),
                                painter = painterResource(BaseR.drawable.palette_20px),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun IconShapePreference(
    title: String,
    summary: String? = null,
    value: IconShape?,
    onValueChanged: (IconShape) -> Unit
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    Preference(title = title, summary = summary, onClick = { showDialog = true })

    if (showDialog && value != null) {
        val shapes = remember {
            IconShape.entries
                .filter { it != IconShape.EasterEgg }
        }
        Dialog(onDismissRequest = { showDialog = false }) {
            Surface(
                tonalElevation = 16.dp,
                shadowElevation = 16.dp,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(
                            start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp
                        )
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(96.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp, start = 16.dp, end = 16.dp)
                    ) {
                        items(shapes) {
                            Column(
                                modifier = Modifier
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(getShape(it))
                                        .size(48.dp)
                                        .background(MaterialTheme.colorScheme.primary)
                                        .then(
                                            if (it == value) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, getShape(it)) else Modifier
                                        )
                                        .clickable {
                                            onValueChanged(it)
                                            showDialog = false
                                        }
                                )
                                Text(
                                    getShapeName(it) ?: "",
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun getShapeName(shape: IconShape?): String? {
    return stringResource(
        when (shape) {
            IconShape.Triangle -> I18nR.string.preference_icon_shape_triangle
            IconShape.Hexagon -> I18nR.string.preference_icon_shape_hexagon
            IconShape.RoundedSquare -> I18nR.string.preference_icon_shape_rounded_square
            IconShape.Squircle -> I18nR.string.preference_icon_shape_squircle
            IconShape.Square -> I18nR.string.preference_icon_shape_square
            IconShape.Pentagon -> I18nR.string.preference_icon_shape_pentagon
            IconShape.PlatformDefault -> I18nR.string.preference_value_system_default
            IconShape.Circle -> I18nR.string.preference_icon_shape_circle
            IconShape.Teardrop -> I18nR.string.preference_icon_shape_teardrop
            IconShape.Pebble -> I18nR.string.preference_icon_shape_pebble
            else -> return null
        }
    )
}

@Composable
private fun iconPackName(pack: IconPack): String =
    if (pack.packageName.isEmpty()) stringResource(I18nR.string.preference_value_system_default) else pack.name
