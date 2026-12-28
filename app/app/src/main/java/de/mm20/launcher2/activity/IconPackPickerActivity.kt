package de.mm20.launcher2.activity

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.core.graphics.drawable.toBitmap

/**
 * Entry point that allows third-party Android launchers (ADW, Nova, Apex, Lawnchair, etc.)
 * to discover Telos as an icon pack and request icons via ACTION_PICK_ICON.
 */
class IconPackPickerActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.action == "org.adw.launcher.icons.ACTION_PICK_ICON") {
            val icon = runCatching {
                packageManager.getApplicationIcon(packageName).toBitmap(192, 192)
            }.getOrNull()
            if (icon != null) {
                setResult(
                    RESULT_OK,
                    Intent().putExtra(Intent.EXTRA_SHORTCUT_ICON, icon),
                )
            } else {
                setResult(RESULT_CANCELED)
            }
        } else {
            setResult(RESULT_OK)
        }
        finish()
    }
}
