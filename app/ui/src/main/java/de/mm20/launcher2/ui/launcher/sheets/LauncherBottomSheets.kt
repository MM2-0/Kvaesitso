package de.mm20.launcher2.ui.launcher.sheets

import androidx.compose.runtime.Composable

@Composable
fun LauncherBottomSheets() {
    val bottomSheetManager = LocalBottomSheetManager.current
    val customizeTarget = bottomSheetManager.customizeSearchableSheetShown.value
    if (customizeTarget != null) {
        CustomizeSearchableSheet(
            searchable = customizeTarget,
            onDismiss = { bottomSheetManager.dismissCustomizeSearchableModal() }
        )
    }
    if (bottomSheetManager.editFavoritesSheetShown.value) {
        EditFavoritesSheet(
            expanded = true,
            onDismiss = { bottomSheetManager.dismissEditFavoritesSheet() }
        )
    }
    val editTag = bottomSheetManager.editTagSheetShown.value
    if (editTag != null) {
        EditTagSheet(
            expanded = true,
            tag = editTag,
            onDismiss = { bottomSheetManager.dismissEditTagSheet() }
        )
    }
    val failedGesture = bottomSheetManager.failedGestureSheetShown.value
    if (failedGesture != null) {
        FailedGestureSheet(
            failedGesture,
            onDismiss = { bottomSheetManager.dismissFailedGestureSheet() }
        )
    }
}
