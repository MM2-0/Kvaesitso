package de.mm20.launcher2.ui.launcher.search.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LeadingIconTab
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.mm20.launcher2.profiles.Profile
import de.mm20.launcher2.search.Application
import de.mm20.launcher2.applications.AppCategory
import de.mm20.launcher2.ui.R
import de.mm20.launcher2.ui.launcher.search.common.grid.GridItem
import de.mm20.launcher2.ui.launcher.search.common.grid.GridResults
import de.mm20.launcher2.ui.launcher.search.common.list.ListItem
import de.mm20.launcher2.ui.launcher.search.common.list.ListResults
import de.mm20.launcher2.ui.locals.LocalGridSettings
import java.text.Collator

@Composable
internal fun AppProfileControls(
    profiles: List<Profile>,
    selectedProfile: Profile?,
    isProfileLocked: Boolean,
    showList: Boolean,
    showProfileLockControls: Boolean,
    onProfileSelected: (Profile) -> Unit,
    onProfileLockChange: (Profile, Boolean) -> Unit,
) {
    val profileIndex = profiles.indexOf(selectedProfile).coerceAtLeast(0)
    val selectedProfileType = selectedProfile?.type ?: Profile.Type.Personal
    Column {
        PrimaryScrollableTabRow(
            selectedTabIndex = profileIndex,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            edgePadding = 16.dp,
            divider = {}
        ) {
            for (profile in profiles) {
                val selected = profile.type == selectedProfileType
                LeadingIconTab(
                    selected = selected,
                    text = {
                        Text(
                            when (profile.type) {
                                Profile.Type.Personal -> stringResource(R.string.apps_profile_main)
                                Profile.Type.Work -> stringResource(R.string.apps_profile_work)
                                Profile.Type.Private -> stringResource(R.string.apps_profile_private)
                            }
                        )
                    },
                    icon = {
                        when (profile.type) {
                            Profile.Type.Personal -> Icon(
                                painterResource(if (selected) R.drawable.person_24px_filled else R.drawable.person_24px),
                                contentDescription = null
                            )

                            Profile.Type.Work -> Icon(
                                painterResource(if (selected) R.drawable.enterprise_24px_filled else R.drawable.enterprise_24px),
                                contentDescription = null
                            )

                            Profile.Type.Private -> Icon(
                                painterResource(if (selected) R.drawable.encrypted_24px_filled else R.drawable.encrypted_24px),
                                contentDescription = null
                            )
                        }
                    },
                    onClick = {
                        onProfileSelected(profile)
                    }
                )
            }
        }

        if (!showList || isProfileLocked) {
            HorizontalDivider()
        }

        if (selectedProfile != null && selectedProfile.type != Profile.Type.Personal) {
            if (isProfileLocked) {
                Column(
                    modifier = Modifier
                        .padding(12.dp)
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            MaterialTheme.shapes.small
                        )
                        .background(
                            MaterialTheme.colorScheme.surfaceContainer,
                            MaterialTheme.shapes.small
                        )
                        .padding(vertical = 64.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        painterResource(if (selectedProfileType == Profile.Type.Work) R.drawable.enterprise_off_48px else R.drawable.lock_48px),
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        stringResource(
                            if (selectedProfileType == Profile.Type.Work) R.string.profile_work_profile_state_locked
                            else R.string.profile_private_profile_state_locked
                        ),
                        modifier = Modifier.padding(top = 8.dp),
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (showProfileLockControls) {
                        Button(
                            modifier = Modifier.padding(top = 32.dp),
                            onClick = {
                                onProfileLockChange(
                                    selectedProfile,
                                    false
                                )
                            },
                            contentPadding = ButtonDefaults.TextButtonWithIconContentPadding,
                        ) {
                            Icon(
                                painterResource(if (selectedProfileType == Profile.Type.Work) R.drawable.enterprise_20px else R.drawable.lock_open_20px),
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = ButtonDefaults.IconSpacing)
                                    .size(ButtonDefaults.IconSize)
                            )
                            Text(
                                stringResource(
                                    if (selectedProfileType == Profile.Type.Work) R.string.profile_work_profile_action_unlock
                                    else R.string.profile_private_profile_action_unlock
                                )
                            )
                        }
                    }
                }
            } else if (showProfileLockControls) {
                FilledTonalButton(
                    modifier = Modifier
                        .padding(12.dp)
                        .fillMaxWidth(),
                    onClick = {
                        onProfileLockChange(
                            selectedProfile,
                            true
                        )
                    },
                    contentPadding = ButtonDefaults.TextButtonWithIconContentPadding,
                ) {
                    Icon(
                        painterResource(if (selectedProfileType == Profile.Type.Work) R.drawable.enterprise_off_20px else R.drawable.lock_20px),
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = ButtonDefaults.IconSpacing)
                            .size(ButtonDefaults.IconSize)
                    )
                    Text(
                        stringResource(
                            if (selectedProfileType == Profile.Type.Work) R.string.profile_work_profile_action_lock
                            else R.string.profile_private_profile_action_lock
                        )
                    )
                }
            }
        }
    }
}

fun LazyListScope.AppResults(
    apps: List<Application>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    highlightedItem: Application? = null,
    columns: Int,
    reverse: Boolean,
    showList: Boolean,
) {
    if (showList) {
        ListResults(
            key = "apps",
            items = apps,
            selectedIndex = selectedIndex,
            itemContent = { app, showDetails, index ->
                ListItem(
                    modifier = Modifier.fillMaxWidth(),
                    item = app,
                    showDetails = showDetails,
                    onShowDetails = { onSelect(if(it) index else -1) },
                    highlight = highlightedItem?.key == app.key
                )
            },
            reverse = reverse,
        )
    } else {
        GridResults(
            key = "apps",
            items = apps,
            itemContent = { app ->
                GridItem(
                    item = app,
                    showLabels = LocalGridSettings.current.showLabels,
                    highlight = app.key == highlightedItem?.key,
                )
            },
            reverse = reverse,
            columns = columns,
        )
    }
}

@Composable
internal fun BrowseTabs(
    categorized: Boolean,
    onModeSelected: (Boolean) -> Unit,
    onCustomizeCategories: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PrimaryScrollableTabRow(
            selectedTabIndex = if (categorized) 0 else 1,
            modifier = Modifier.weight(1f),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            edgePadding = 16.dp,
            divider = {},
        ) {
            Tab(
                selected = categorized,
                onClick = { onModeSelected(true) },
                text = { Text(stringResource(R.string.apps_view_categories)) },
            )
            Tab(
                selected = !categorized,
                onClick = { onModeSelected(false) },
                text = { Text(stringResource(R.string.apps_view_az)) },
            )
        }
        // Reserve the action slot on both pages so the tab row never changes width.
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (categorized) {
                IconButton(onClick = onCustomizeCategories) {
                    Icon(
                        painterResource(R.drawable.settings_24px),
                        contentDescription = stringResource(R.string.apps_customize_categories),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

internal fun AppCategory.titleResource(): Int = when (this) {
    AppCategory.SOCIAL -> R.string.apps_category_social
    AppCategory.GAMES -> R.string.apps_category_games
    AppCategory.ENTERTAINMENT -> R.string.apps_category_entertainment
    AppCategory.CREATIVITY -> R.string.apps_category_creativity
    AppCategory.PRODUCTIVITY -> R.string.apps_category_productivity
    AppCategory.FINANCE -> R.string.apps_category_finance
    AppCategory.SHOPPING -> R.string.apps_category_shopping
    AppCategory.TRAVEL_MAPS -> R.string.apps_category_travel_maps
    AppCategory.NEWS -> R.string.apps_category_news
    AppCategory.UTILITIES -> R.string.apps_category_utilities
    AppCategory.HEALTH_FITNESS -> R.string.apps_category_health_fitness
    AppCategory.EDUCATION -> R.string.apps_category_education
    AppCategory.DEVELOPER_TOOLS -> R.string.apps_category_developer_tools
    AppCategory.OTHER -> R.string.apps_category_other
}

internal fun sortApps(
    apps: List<Application>,
    locale: java.util.Locale = java.util.Locale.getDefault(),
): List<Application> {
    val collator = Collator.getInstance(locale).apply { strength = Collator.SECONDARY }
    return apps.sortedWith { a, b ->
        collator.compare(a.labelOverride ?: a.label, b.labelOverride ?: b.label)
    }
}

internal fun orderedAppCategories(savedOrder: List<String>): List<AppCategory> {
    val categoriesByName = AppCategory.entries.associateBy { it.name }
    val known = savedOrder.mapNotNull(categoriesByName::get).distinct()
    val missing = AppCategory.entries - known.toSet()
    // Older saved orders usually end with Other. Keep that catch-all last.
    return if (known.lastOrNull() == AppCategory.OTHER) {
        known.dropLast(1) + missing + AppCategory.OTHER
    } else {
        known + missing
    }
}