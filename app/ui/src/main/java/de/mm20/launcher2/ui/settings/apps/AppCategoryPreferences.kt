package de.mm20.launcher2.ui.settings.apps

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.mm20.launcher2.preferences.ui.AppCategorySettings
import de.mm20.launcher2.preferences.ui.CategoryDisplaySize
import de.mm20.launcher2.preferences.ui.CategoryPreviewSort
import de.mm20.launcher2.ui.R
import de.mm20.launcher2.ui.component.preferences.ListPreference
import de.mm20.launcher2.ui.component.preferences.Preference
import de.mm20.launcher2.ui.component.preferences.PreferenceCategory
import de.mm20.launcher2.ui.component.preferences.SwitchPreference
import de.mm20.launcher2.ui.locals.LocalGridSettings

@Composable
fun AppCategoryPreferences(
    settings: AppCategorySettings,
    onChange: ((AppCategorySettings) -> AppCategorySettings) -> Unit,
    onReorder: () -> Unit,
) {
    PreferenceCategory(title = stringResource(R.string.app_category_preferences_title)) {
        ListPreference(
            title = stringResource(R.string.app_category_columns),
            items = (1..2).map { it.toString() to it },
            value = settings.columns.coerceIn(1, 2),
            onValueChanged = { value -> onChange { it.copy(columns = value) } },
        )
        ListPreference(
            title = stringResource(R.string.app_category_card_size),
            items = displaySizes(), value = settings.cardSize,
            onValueChanged = { value -> onChange { it.copy(cardSize = value) } },
        )
        ListPreference(
            title = stringResource(R.string.app_category_icon_size),
            items = displaySizes(), value = settings.iconSize,
            onValueChanged = { value -> onChange { it.copy(iconSize = value) } },
        )
        SwitchPreference(
            title = stringResource(R.string.app_category_show_labels),
            enabled = LocalGridSettings.current.showLabels,
            value = LocalGridSettings.current.showLabels && settings.showLabels,
            onValueChanged = { value -> onChange { it.copy(showLabels = value) } },
        )
        ListPreference(
            title = stringResource(R.string.app_category_preview_sort),
            items = listOf(
                stringResource(R.string.app_category_sort_alphabetical) to CategoryPreviewSort.ALPHABETICAL,
                stringResource(R.string.app_category_sort_most_used) to CategoryPreviewSort.MOST_USED,
            ), value = settings.sort,
            onValueChanged = { value -> onChange { it.copy(sort = value) } },
        )
        Preference(
            title = stringResource(R.string.app_category_reorder),
            summary = stringResource(R.string.app_category_reorder_summary),
            onClick = onReorder,
        )
        Preference(
            title = stringResource(R.string.app_category_reset_order),
            summary = stringResource(R.string.app_category_reset_order_summary),
            onClick = { onChange { it.copy(order = emptyList()) } },
        )
    }
}

@Composable
private fun displaySizes() = listOf(
    stringResource(R.string.app_category_size_small) to CategoryDisplaySize.SMALL,
    stringResource(R.string.app_category_size_medium) to CategoryDisplaySize.MEDIUM,
    stringResource(R.string.app_category_size_large) to CategoryDisplaySize.LARGE,
)
