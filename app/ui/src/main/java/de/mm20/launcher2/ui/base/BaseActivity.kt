package de.mm20.launcher2.ui.base

import androidx.activity.ComponentActivity
import de.mm20.launcher2.permissions.PermissionsManager
import org.koin.android.ext.android.inject

abstract class BaseActivity : ComponentActivity() {
    private val permissionsManager: PermissionsManager by inject()

    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        permissionsManager.onRequestPermissionsResult(requestCode, permissions, grantResults)
    }

    override fun onResume() {
        super.onResume()
        permissionsManager.onResume()
    }
}