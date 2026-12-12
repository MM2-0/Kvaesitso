package de.mm20.launcher2.ui.launcher.search.apps

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.mm20.launcher2.applications.AppCategory
import de.mm20.launcher2.preferences.ui.AppCategorySettings
import de.mm20.launcher2.preferences.ui.CategoryDisplaySize
import de.mm20.launcher2.search.Application
import de.mm20.launcher2.ui.R
import de.mm20.launcher2.ui.component.DismissableBottomSheet
import de.mm20.launcher2.ui.component.LauncherCard
import de.mm20.launcher2.ui.launcher.search.common.grid.GridItem
import de.mm20.launcher2.ui.locals.LocalGridSettings

data class AppCategoryCardData(
    val category: AppCategory,
    val preview: List<Application>,
    val hasMore: Boolean,
)

// The input is already alphabetical. Keep that order for ties and only rank the
// few icons that fit on a card. The full sheet continues to use the original list.
internal inline fun <T> List<T>.categoryPreview(counts: Map<String, Int>, key: (T) -> String): List<T> {
    val limit = if (size > 4) 3 else 4
    if (counts.isEmpty()) return take(limit)

    val top = ArrayList<T>(limit)
    val scores = IntArray(limit)
    for (app in this) {
        val score = counts[key(app)] ?: 0
        var index = top.size
        while (index > 0 && scores[index - 1] < score) index--
        if (index == limit) continue
        if (top.size == limit) top.removeAt(limit - 1)
        for (i in top.size downTo index + 1) scores[i] = scores[i - 1]
        top.add(index, app)
        scores[index] = score
    }
    return top
}

fun LazyListScope.AppCategoryCards(
    cards: List<AppCategoryCardData>,
    settings: AppCategorySettings,
    columns: Int,
    onOpenCategory: (AppCategory) -> Unit,
) {
    val count = columns.coerceIn(1, 2)
    val rows = cards.chunked(count)
    rows.forEach { row ->
        item(key = "app-category-row-${row.first().category.name}") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { card ->
                    Box(Modifier.weight(1f)) {
                        CategoryCard(card, settings, onOpenCategory)
                    }
                }
                repeat(count - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

internal fun Density.categoryLabelHeight(fontSize: TextUnit, lineHeight: TextUnit): Dp {
    // Launcher themes use em, relative to the scaled font size. Only sp can convert directly to dp.
    val size = if (fontSize.isSp) fontSize else 12.sp
    return when {
        lineHeight.isEm -> size.toDp() * lineHeight.value
        lineHeight.isSp -> lineHeight.toDp()
        else -> size.toDp() * (4f / 3f)
    }
}

@Composable
private fun CategoryCard(
    card: AppCategoryCardData,
    settings: AppCategorySettings,
    onOpenCategory: (AppCategory) -> Unit,
) {
    val grid = LocalGridSettings.current
    val showLabels = grid.showLabels && settings.showLabels
    val preferredIconSize = grid.iconSize.dp * when (settings.iconSize) {
        CategoryDisplaySize.SMALL -> 0.75f
        CategoryDisplaySize.MEDIUM -> 1f
        CategoryDisplaySize.LARGE -> 1.25f
    }
    val cardPadding = when (settings.cardSize) {
        CategoryDisplaySize.SMALL -> 8.dp
        CategoryDisplaySize.MEDIUM -> 12.dp
        CategoryDisplaySize.LARGE -> 16.dp
    }
    val openCategory = { onOpenCategory(card.category) }

    LauncherCard(
        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clickable(role = Role.Button, onClick = openCategory),
    ) {
        Column(Modifier.fillMaxSize().padding(cardPadding)) {
            Text(
                text = stringResource(card.category.titleResource()),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            )
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val cellWidth = maxWidth / 2
                val cellHeight = maxHeight / 2
                val labelSpace = if (showLabels) {
                    val style = MaterialTheme.typography.bodySmall
                    LocalDensity.current.categoryLabelHeight(style.fontSize, style.lineHeight)
                } else {
                    0.dp
                }
                val iconSize = minOf(
                    preferredIconSize,
                    cellWidth - 8.dp,
                    cellHeight - 8.dp - labelSpace,
                ).coerceAtLeast(16.dp)
                val itemWidth = minOf(cellWidth, iconSize + if (showLabels) 24.dp else 8.dp)
                val gridSettings = grid.copy(
                    iconSize = iconSize.value.toInt(),
                    showLabels = showLabels,
                )
                CompositionLocalProvider(LocalGridSettings provides gridSettings) {
                    Column(Modifier.fillMaxSize()) {
                        repeat(2) { row ->
                            Row(Modifier.fillMaxWidth().weight(1f)) {
                                repeat(2) { column ->
                                    val index = row * 2 + column
                                    Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.TopStart) {
                                        val app = card.preview.getOrNull(index)
                                        if (app != null) {
                                            GridItem(
                                                modifier = Modifier.width(itemWidth),
                                                item = app,
                                                showLabels = showLabels,
                                                labelMaxLines = 1,
                                                viewModelScopeKey = "category-preview-${app.componentName.className}",
                                                horizontalAlignment = Alignment.Start,
                                                compact = true,
                                            )
                                        } else if (card.hasMore && index == 3) {
                                            IconButton(
                                                modifier = Modifier.size(minOf(48.dp, cellWidth, cellHeight)),
                                                onClick = openCategory,
                                            ) {
                                                Icon(
                                                    painterResource(R.drawable.more_vert_24px),
                                                    contentDescription = stringResource(R.string.apps_category_show_all),
                                                    modifier = Modifier.rotate(90f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppCategoryDetailsSheet(
    category: AppCategory,
    apps: List<Application>,
    onDismiss: () -> Unit,
) {
    DismissableBottomSheet(expanded = true, onDismissRequest = onDismiss) {
        val gridSettings = LocalGridSettings.current
        var selected by remember(category, apps) { mutableIntStateOf(-1) }
        var selecting by remember(category) { mutableStateOf(false) }
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            if (selecting) {
                OtherAppSelection(apps, onFinish = { selecting = false })
            } else {
                CenterAlignedTopAppBar(
                    title = {
                        Text(stringResource(category.titleResource()), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    navigationIcon = {
                        if (category == AppCategory.OTHER) {
                            TextButton(onClick = {
                                selected = -1
                                selecting = true
                            }) { Text(stringResource(R.string.apps_category_select)) }
                        }
                    },
                    actions = {
                        FilledTonalIconButton(onClick = onDismiss) {
                            Icon(painterResource(R.drawable.close_24px), stringResource(R.string.close))
                        }
                    },
                )
                LazyColumn(Modifier.weight(1f)) {
                    AppResults(
                        apps = apps,
                        selectedIndex = selected,
                        onSelect = { selected = it },
                        columns = gridSettings.columnCount.coerceAtLeast(1),
                        reverse = false,
                        showList = gridSettings.showList,
                    )
                }
            }
        }
    }
}
