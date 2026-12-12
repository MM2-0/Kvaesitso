package de.mm20.launcher2.preferences

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import de.mm20.launcher2.preferences.migrations.Migration2
import de.mm20.launcher2.preferences.migrations.Migration3
import de.mm20.launcher2.preferences.migrations.Migration4
import de.mm20.launcher2.preferences.migrations.Migration5
import de.mm20.launcher2.preferences.migrations.Migration6
import de.mm20.launcher2.settings.BaseSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

class LauncherDataStore(
    private val context: Context,
): BaseSettings<LauncherSettingsData>(
    context,
    fileName = "settings.json",
    serializer = LauncherSettingsDataSerializer(context),
    migrations = listOf(
        Migration2(),
        Migration3(),
        Migration4(),
        Migration5(),
        Migration6(),
    ),
    corruptionHandler = ReplaceFileCorruptionHandler { LauncherSettingsData() }
) {
    private val cacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _cached = MutableStateFlow<LauncherSettingsData?>(null)

    @Volatile
    private var started = false

    fun preload() {
        if (started) return
        synchronized(this) {
            if (started) return
            started = true
        }
        cacheScope.launch {
            context.dataStore.data.collect {
                _cached.value = it
            }
        }
    }

    val currentValue: LauncherSettingsData?
        get() {
            if (!started) preload()
            return _cached.value
        }

    val data: Flow<LauncherSettingsData>
        get() {
            if (!started) preload()
            return _cached.filterNotNull()
        }

    fun update(block: (LauncherSettingsData) -> LauncherSettingsData) {
        updateData(block)
    }
}
