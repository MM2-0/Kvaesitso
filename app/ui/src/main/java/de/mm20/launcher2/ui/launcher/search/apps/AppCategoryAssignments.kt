package de.mm20.launcher2.ui.launcher.search.apps

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.mm20.launcher2.applications.AppCategory
import de.mm20.launcher2.preferences.ui.AppCategorySettings
import de.mm20.launcher2.preferences.ui.SearchUiSettings
import de.mm20.launcher2.search.Application
import de.mm20.launcher2.ui.R
import org.koin.compose.koinInject

internal fun AppCategorySettings.assignedCategory(key: String): AppCategory? {
    val name = overrides[key] ?: return null
    return AppCategory.entries.firstOrNull { it.name == name }
}

internal fun AppCategorySettings.assign(keys: Set<String>, category: AppCategory?) = copy(
    overrides = if (category == null) overrides - keys else overrides + keys.associateWith { category.name }
)

@Composable
internal fun ChangeCategoryAction(app: Application, onBack: () -> Unit) {
    val settings: SearchUiSettings = koinInject()
    val flow = remember(settings) { settings.appCategories }
    val current by flow.collectAsStateWithLifecycle(null)
    val selected = current?.assignedCategory(app.key)
    var choosing by remember(app.key) { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(role = Role.Button) { choosing = true }
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.apps_category_change),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            stringResource(selected?.titleResource() ?: R.string.apps_category_automatic),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Icon(painterResource(R.drawable.chevron_forward_24px), contentDescription = null)
    }

    if (choosing) {
        CategoryPicker(
            keys = setOf(app.key),
            onDismiss = { choosing = false },
            onAssigned = {
                choosing = false
                onBack()
            },
        )
    }
}

@Composable
internal fun OtherAppSelection(apps: List<Application>, onFinish: () -> Unit) {
    val available = remember(apps) { apps.filterNot { it.isPrivate }.distinctBy { it.key } }
    var checked by remember(available) { mutableStateOf(emptySet<String>()) }
    var choosing by remember(available) { mutableStateOf(false) }

    BackHandler(onBack = onFinish)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onFinish) { Text(stringResource(android.R.string.cancel)) }
        Button(enabled = checked.isNotEmpty(), onClick = { choosing = true }) {
            Text(stringResource(R.string.apps_category_move, checked.size))
        }
    }
    LazyColumn {
        items(available, key = { it.key }) { app ->
            val selected = app.key in checked
            Row(
                modifier = Modifier.fillMaxWidth().toggleable(
                    value = selected,
                    role = Role.Checkbox,
                    onValueChange = {
                        checked = if (it) checked + app.key else checked - app.key
                    },
                ).padding(end = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppItem(Modifier.weight(1f), app, showDetails = false, onBack = {})
                Checkbox(checked = selected, onCheckedChange = null)
            }
        }
    }

    if (choosing) {
        CategoryPicker(
            keys = checked,
            movingFromOther = true,
            onDismiss = { choosing = false },
            onAssigned = onFinish,
        )
    }
}

@Composable
private fun CategoryPicker(
    keys: Set<String>,
    movingFromOther: Boolean = false,
    onDismiss: () -> Unit,
    onAssigned: () -> Unit,
) {
    val settings: SearchUiSettings = koinInject()
    val flow = remember(settings) { settings.appCategories }
    val current by flow.collectAsStateWithLifecycle(null)
    val categories = current ?: return
    val assigned = keys.singleOrNull()?.let { categories.assignedCategory(it) }
    val ordered = orderedAppCategories(categories.order)
    val options: List<AppCategory?> = if (movingFromOther) {
        ordered - AppCategory.OTHER
    } else {
        listOf(null) + ordered
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (movingFromOther) pluralStringResource(R.plurals.apps_category_move_to, keys.size, keys.size)
                else stringResource(R.string.apps_category_change)
            )
        },
        text = {
            LazyColumn(Modifier.heightIn(max = 400.dp).selectableGroup()) {
                items(options) { category ->
                    val selected = !movingFromOther && category == assigned
                    Row(
                        modifier = Modifier.fillMaxWidth().selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = {
                                settings.updateAppCategories { it.assign(keys, category) }
                                onAssigned()
                            },
                        ).heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Text(stringResource(category?.titleResource() ?: R.string.apps_category_automatic))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}
