package de.mm20.launcher2.ui.launcher

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import de.mm20.launcher2.icons.IconPack
import de.mm20.launcher2.icons.IconPackManager
import de.mm20.launcher2.preferences.ui.IconSettings
import de.mm20.launcher2.ui.R
import de.mm20.launcher2.ui.base.BaseActivity
import de.mm20.launcher2.ui.theme.LauncherTheme
import org.koin.android.ext.android.inject

/**
 * Lets an icon pack offer a one-tap "Apply" button. The intent isn't tied to a specific launcher:
 * icon packs find every launcher that supports it with `PackageManager.queryIntentActivities`.
 * See docs/docs/developer-guide/integrations/icon-packs.md.
 *
 * Nothing changes without the user's confirmation, and only an installed icon pack can be applied.
 */
class ApplyIconPackActivity : BaseActivity() {

    private val iconPackManager: IconPackManager by inject()
    private val iconSettings: IconSettings by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME)?.takeIf { it.isNotBlank() }
            ?: return finish()

        setContent {
            LauncherTheme {
                var iconPack by remember { mutableStateOf<IconPack?>(null) }
                LaunchedEffect(packageName) {
                    // A pack installed a moment ago may not be indexed yet.
                    val pack = iconPackManager.getIconPack(packageName)
                        ?: iconPackManager.updateIconPacks().let { iconPackManager.getIconPack(packageName) }
                    if (pack == null) finish() else iconPack = pack
                }
                iconPack?.let { pack ->
                    AlertDialog(
                        onDismissRequest = { finish() },
                        title = { Text(stringResource(R.string.apply_icon_pack_title)) },
                        text = { Text(stringResource(R.string.apply_icon_pack_message, pack.name)) },
                        confirmButton = {
                            TextButton(onClick = {
                                iconSettings.setIconPack(pack.packageName)
                                Toast.makeText(this@ApplyIconPackActivity, R.string.apply_icon_pack_done, Toast.LENGTH_SHORT).show()
                                finish()
                            }) {
                                Text(stringResource(R.string.apply_icon_pack_confirm))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { finish() }) {
                                Text(stringResource(android.R.string.cancel))
                            }
                        },
                    )
                }
            }
        }
    }

    companion object {
        /** Package name of the icon pack to apply */
        const val EXTRA_PACKAGE_NAME = "packageName"
    }
}
