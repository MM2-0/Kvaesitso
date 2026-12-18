package de.mm20.launcher2.ui.settings.apps

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import de.mm20.launcher2.ui.R
import de.mm20.launcher2.applications.AppCategory
import de.mm20.launcher2.ui.launcher.search.apps.AppCategoryReorderDialog
import de.mm20.launcher2.ui.launcher.search.apps.orderedAppCategories
import de.mm20.launcher2.ui.component.preferences.PreferenceCategory
import de.mm20.launcher2.ui.component.preferences.PreferenceScreen
import de.mm20.launcher2.ui.component.preferences.SwitchPreference
import kotlinx.serialization.Serializable

@Serializable
data object AppSearchSettingsRoute : NavKey

@Composable
fun AppSearchSettingsScreen() {

    val viewModel = viewModel<AppSearchSettingsScreenVM>()

    val allApps by viewModel.allApps.collectAsStateWithLifecycle()
    val showAppDetails by viewModel.showAppDetails.collectAsStateWithLifecycle()
    val showList by viewModel.showList.collectAsStateWithLifecycle()
    val showListIcons by viewModel.showListIcons.collectAsStateWithLifecycle()
    val appCategories by viewModel.appCategories.collectAsStateWithLifecycle()
    var showCategoryReorder by remember { mutableStateOf(false) }

    PreferenceScreen(
        title = stringResource(R.string.preference_search_apps)
    ) {
        item {
            PreferenceCategory {
                SwitchPreference(
                    icon = R.drawable.apps_24px,
                    title = stringResource(R.string.preference_search_apps),
                    summary = stringResource(R.string.preference_search_apps_summary),
                    value = allApps == true,
                    onValueChanged = {
                        viewModel.setAllApps(it)
                    }
                )
                SwitchPreference(
                    title = stringResource(R.string.preference_search_apps_show_details),
                    summary = stringResource(R.string.preference_search_apps_show_details_summary),
                    value = showAppDetails == true,
                    onValueChanged = {
                        viewModel.setHideAppDetails(it)
                    }
                )
            }
        }
        item {
            PreferenceCategory {
                SwitchPreference(
                    title = stringResource(R.string.preference_grid_list_style),
                    summary = stringResource(R.string.preference_grid_list_style_summary),
                    value = showList == true,
                    onValueChanged = {
                        viewModel.setShowList(it)
                    }
                )
                AnimatedVisibility(showList == true) {
                    SwitchPreference(
                        title = stringResource(R.string.preference_grid_list_icons),
                        summary = stringResource(R.string.preference_grid_list_icons_summary),
                        value = showListIcons == true,
                        onValueChanged = {
                            viewModel.setShowListIcons(it)
                        }
                    )
                }
            }
        }
        appCategories?.let { settings ->
            item {
                AppCategoryPreferences(
                    settings = settings,
                    onChange = viewModel::updateAppCategories,
                    onReorder = { showCategoryReorder = true },
                )
            }
        }
    }
    val settings = appCategories
    if (showCategoryReorder && settings != null) {
        AppCategoryReorderDialog(
            categories = remember(settings.order) { orderedAppCategories(settings.order) },
            columns = settings.columns,
            onDismiss = { showCategoryReorder = false },
            onSave = { order ->
                viewModel.updateAppCategories { it.copy(order = order.map(AppCategory::name)) }
                showCategoryReorder = false
            },
        )
    }
}