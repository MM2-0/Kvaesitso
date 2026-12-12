package de.mm20.launcher2.ui.launcher.search.apps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import de.mm20.launcher2.applications.AppCategory
import de.mm20.launcher2.ui.R
import de.mm20.launcher2.ui.component.dragndrop.DraggableItem
import de.mm20.launcher2.ui.component.dragndrop.LazyVerticalDragAndDropGrid
import de.mm20.launcher2.ui.component.dragndrop.rememberLazyDragAndDropGridState

@Composable
fun AppCategoryReorderDialog(
    categories: List<AppCategory>,
    columns: Int,
    onDismiss: () -> Unit,
    onSave: (List<AppCategory>) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        val orderedCategories = remember { mutableStateListOf(*categories.toTypedArray()) }
        val gridState = rememberLazyDragAndDropGridState(
            moveDelayMillis = 0,
            onItemMove = { from, to ->
                val fromIndex = orderedCategories.indexOfFirst { it.name == from.key }
                val toIndex = orderedCategories.indexOfFirst { it.name == to.key }
                if (fromIndex >= 0 && toIndex >= 0 && fromIndex != toIndex) {
                    val moved = orderedCategories.removeAt(fromIndex)
                    orderedCategories.add(toIndex, moved)
                }
            }
        )

        val maxHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.85f).coerceAtMost(560.dp)
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.fillMaxWidth().heightIn(max = maxHeight)) {
                Text(
                    text = stringResource(R.string.apps_categories_reorder_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp),
                )
                Text(
                    text = stringResource(R.string.apps_categories_reorder_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                ) {
                    OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.apps_categories_reorder_cancel)) }
                    Button(onClick = { onSave(orderedCategories.toList()) }) {
                        Text(stringResource(R.string.apps_categories_reorder_done))
                    }
                }
                LazyVerticalDragAndDropGrid(
                    state = gridState,
                    columns = GridCells.Fixed(columns.coerceIn(1, 2)),
                    modifier = Modifier.weight(1f, fill = false),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(orderedCategories, key = { it.name }) { category ->
                        val index = orderedCategories.indexOf(category)
                        DraggableItem(state = gridState, key = category.name) { isDragging ->
                            val actions = buildList {
                                if (index > 0) add(CustomAccessibilityAction(
                                    label = stringResource(R.string.apps_categories_move_earlier),
                                    action = { moveCategory(orderedCategories, category, -1) },
                                ))
                                if (index < orderedCategories.lastIndex) add(CustomAccessibilityAction(
                                    label = stringResource(R.string.apps_categories_move_later),
                                    action = { moveCategory(orderedCategories, category, 1) },
                                ))
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics(mergeDescendants = true) { customActions = actions },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isDragging) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer,
                                tonalElevation = if (isDragging) 4.dp else 0.dp,
                            ) {
                                Text(
                                    text = stringResource(category.titleResource()),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun moveCategory(categories: MutableList<AppCategory>, category: AppCategory, offset: Int): Boolean {
    val from = categories.indexOf(category)
    val to = from + offset
    if (from !in categories.indices || to !in categories.indices) return false
    categories.add(to, categories.removeAt(from))
    return true
}
