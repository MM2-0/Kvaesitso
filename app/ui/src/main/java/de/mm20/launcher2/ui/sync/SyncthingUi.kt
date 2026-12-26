package de.mm20.launcher2.ui.sync

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.mm20.launcher2.base.R as BaseR
import de.mm20.launcher2.i18n.R as I18nR
import de.mm20.launcher2.ui.component.TelosCyberSectionLabel
import de.mm20.launcher2.ui.component.TelosTechPill
import de.mm20.launcher2.ui.component.telosTechSurface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SyncthingHome() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { SyncthingEngine(context) }
    var deviceId by remember { mutableStateOf("") }
    var folders by remember { mutableStateOf(listOf<SyncthingFolder>()) }
    var devices by remember { mutableStateOf(listOf<SyncthingDevice>()) }
    var pending by remember { mutableStateOf(listOf<SyncthingPending>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var share by remember { mutableStateOf(false) }
    var receive by remember { mutableStateOf<SyncthingPending?>(null) }
    var peer by remember { mutableStateOf("") }
    fun reload() {
        loading = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val status = engine.status().getOrThrow()
                    deviceId = status.first
                    folders = status.second
                    devices = engine.devices()
                    pending = engine.pending()
                }
                error = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = context.getString(I18nR.string.telos_sync_syncthing_error)
            } finally {
                loading = false
            }
        }
    }
    LaunchedEffect(Unit) { reload() }
    val remoteDevices = remember(devices, deviceId) { devices.filter { it.id != deviceId } }
    var showGuide by remember { mutableStateOf(true) }
    LaunchedEffect(remoteDevices.size, folders.size) {
        if (remoteDevices.isNotEmpty() && folders.isNotEmpty()) showGuide = false
    }

    if (loading && folders.isEmpty() && error == null) {
        Text(stringResource(I18nR.string.telos_sync_syncthing_starting))
        LinearProgressIndicator(Modifier.fillMaxWidth())
        return
    }
    error?.let { err ->
        Column(Modifier.fillMaxWidth().telosTechSurface().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            OutlinedButton({ reload() }) { Text(stringResource(I18nR.string.hc_refresh)) }
        }
    }

    // Step-by-step interactive Syncthing setup guide (using native Telos surfaces)
    Column(Modifier.fillMaxWidth().telosTechSurface().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(I18nR.string.telos_sync_guide_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(I18nR.string.telos_sync_guide_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton({ showGuide = !showGuide }) {
                Text(stringResource(if (showGuide) I18nR.string.telos_sync_guide_toggle_hide else I18nR.string.telos_sync_guide_toggle_show))
            }
        }
        if (showGuide) {
            SyncthingGuideStep(
                done = deviceId.isNotBlank(),
                title = stringResource(I18nR.string.telos_sync_guide_step1_title),
                description = stringResource(I18nR.string.telos_sync_guide_step1_desc),
            )
            SyncthingGuideStep(
                done = remoteDevices.isNotEmpty(),
                title = stringResource(I18nR.string.telos_sync_guide_step2_title),
                description = stringResource(I18nR.string.telos_sync_guide_step2_desc),
            )
            SyncthingGuideStep(
                done = folders.isNotEmpty(),
                title = stringResource(I18nR.string.telos_sync_guide_step3_title),
                description = stringResource(I18nR.string.telos_sync_guide_step3_desc),
            )
        }
    }

    // SD Card & Storage All-Files-Access guard
    val hasAllFilesAccess = remember { SdCardSyncHelper.hasAllFilesAccess() }
    if (!hasAllFilesAccess) {
        Column(Modifier.fillMaxWidth().telosTechSurface().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(I18nR.string.telos_sync_sdcard_permission_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.error,
            )
            Text(
                stringResource(I18nR.string.telos_sync_sdcard_permission_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = { SdCardSyncHelper.openAllFilesAccessSettings(context) }) {
                Text(stringResource(I18nR.string.telos_sync_sdcard_permission_btn))
            }
        }
    }

    // 1-tap Quick Phone <-> Laptop Folder & SD Card Sync presets
    val syncVolumes = remember { listSyncVolumes(context) }
    val quickPresets = remember(syncVolumes) { SdCardSyncHelper.quickLaptopPresets(syncVolumes) }
    if (quickPresets.isNotEmpty()) {
        Column(Modifier.fillMaxWidth().telosTechSurface().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(I18nR.string.telos_sync_quick_laptop_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(I18nR.string.telos_sync_quick_laptop_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val onPresetClick: (QuickSyncPreset) -> Unit = { preset ->
                if (!SdCardSyncHelper.isVolumeSafeForSync(preset.path)) {
                    Toast.makeText(context, context.getString(I18nR.string.telos_sync_sdcard_unmounted), Toast.LENGTH_SHORT).show()
                } else {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            engine.shareFolder(
                                path = preset.path.absolutePath,
                                label = preset.label,
                                type = "sendreceive",
                                deviceIds = remoteDevices.map { it.id },
                            )
                        }
                        reload()
                    }
                }
            }
            quickPresets.chunked(2).forEach { rowPresets ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowPresets.forEach { preset ->
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = { onPresetClick(preset) },
                        ) {
                            Text(preset.label, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    Column(Modifier.fillMaxWidth().telosTechSurface().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SyncIcon(BaseR.drawable.share_24px)
            Column(Modifier.weight(1f)) {
                Text(stringResource(I18nR.string.telos_sync_this_device), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(I18nR.string.telos_sync_status_running, remoteDevices.size, folders.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(deviceId.ifBlank { "…" }, style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({
                context.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("Syncthing", deviceId))
                Toast.makeText(context, I18nR.string.telos_shizuku_copied, Toast.LENGTH_SHORT).show()
            }, enabled = deviceId.isNotBlank()) { Text(stringResource(I18nR.string.telos_sync_copy_id)) }
            OutlinedButton({ reload() }, enabled = !loading) { Text(stringResource(I18nR.string.hc_refresh)) }
        }
    }
    TelosCyberSectionLabel(stringResource(I18nR.string.telos_sync_folders, folders.size))
    folders.forEach { folder ->
        Column(Modifier.fillMaxWidth().telosTechSurface().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SyncIcon(BaseR.drawable.folder_24px)
                Column {
                    Text(folder.label.ifBlank { folder.id }, style = MaterialTheme.typography.titleMedium)
                    Text("${folder.path} · ${folder.type}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    Button({ share = true }, Modifier.fillMaxWidth()) { Text(stringResource(I18nR.string.telos_sync_share_local)) }
    TelosCyberSectionLabel(stringResource(I18nR.string.telos_sync_devices, remoteDevices.size))
    Text(stringResource(I18nR.string.telos_sync_add_device_hint), style = MaterialTheme.typography.bodySmall)
    Field(stringResource(I18nR.string.telos_sync_device_id), peer) { peer = it }
    OutlinedButton({
        scope.launch {
            val ok = runCatching { withContext(Dispatchers.IO) { engine.addDevice(peer, "") } }.isSuccess
            if (ok) {
                Toast.makeText(context, I18nR.string.telos_sync_device_added, Toast.LENGTH_SHORT).show()
                peer = ""
                reload()
            } else {
                Toast.makeText(context, I18nR.string.telos_sync_syncthing_error, Toast.LENGTH_SHORT).show()
            }
        }
    }, enabled = peer.length >= 16) { Text(stringResource(I18nR.string.telos_sync_add_device)) }
    remoteDevices.forEach { Text("• ${it.name} (${it.id.take(7)}…)", style = MaterialTheme.typography.bodyMedium) }
    if (pending.isNotEmpty()) {
        TelosCyberSectionLabel(stringResource(I18nR.string.telos_sync_pending_folders))
        pending.forEach { item ->
            OutlinedButton({ receive = item }, Modifier.fillMaxWidth()) { Text(item.label.ifBlank { item.id }) }
        }
    }
    if (share) FolderWizard(send = true, receive = true, onDismiss = { share = false }) { label, path, type ->
        scope.launch {
            val ok = runCatching { withContext(Dispatchers.IO) { engine.shareFolder(label, path, type, remoteDevices.map { it.id }) } }.isSuccess
            if (ok) Toast.makeText(context, I18nR.string.telos_sync_folder_shared, Toast.LENGTH_SHORT).show()
            share = false
            reload()
        }
    }
    receive?.let { item ->
        FolderWizard(send = false, receive = true, onDismiss = { receive = null }) { _, path, type ->
            scope.launch {
                val ok = runCatching { withContext(Dispatchers.IO) { engine.acceptPending(item, path, type) } }.isSuccess
                if (ok) Toast.makeText(context, I18nR.string.telos_sync_folder_shared, Toast.LENGTH_SHORT).show()
                receive = null
                reload()
            }
        }
    }
}

@Composable
private fun SyncthingGuideStep(done: Boolean, title: String, description: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = if (done) "✓" else "•",
            style = MaterialTheme.typography.titleSmall,
            color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FolderWizard(send: Boolean, receive: Boolean, onDismiss: () -> Unit, save: (String, String, String) -> Unit) {
    val context = LocalContext.current
    val volumes = remember { listSyncVolumes(context) }
    val sd = volumes.firstOrNull { it.removable }
    val internal = volumes.firstOrNull { !it.removable } ?: SyncVolume("primary", "Internal", Environment.getExternalStorageDirectory(), false)
    var label by remember { mutableStateOf("") }
    var path by remember { mutableStateOf(internal.path.path) }
    var mode by remember { mutableStateOf(SyncthingFolders.typeFlag(send, receive)) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) resolveDocumentTree(context, uri)?.let { path = it.path }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = de.mm20.launcher2.ui.component.virtualAppPopup(),
        title = { Text(stringResource(if (receive && !send) I18nR.string.telos_sync_receive_remote else I18nR.string.telos_sync_share_local)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(stringResource(I18nR.string.telos_sync_folder_label), label) { label = it }
                TelosCyberSectionLabel(stringResource(I18nR.string.telos_sync_pick_storage))
                Strip {
                    TelosTechPill(stringResource(I18nR.string.telos_sync_entire_internal), path == internal.path.path, { path = internal.path.path })
                    if (sd != null) TelosTechPill(stringResource(I18nR.string.telos_sync_entire_sd), path == sd.path.path, { path = sd.path.path })
                    else Text(stringResource(I18nR.string.telos_sync_sd_missing), style = MaterialTheme.typography.bodySmall)
                }
                volumes.filter { it.path.path != path }.forEach { volume ->
                    TelosTechPill(volume.label, false, { path = volume.path.path })
                }
                OutlinedButton({ picker.launch(null) }) { Text(stringResource(I18nR.string.hc_browse)) }
                Text(path, style = MaterialTheme.typography.bodySmall)
                Strip {
                    TelosTechPill(stringResource(I18nR.string.telos_sync_folder_send), mode == "sendonly", { mode = "sendonly" })
                    TelosTechPill(stringResource(I18nR.string.telos_sync_folder_receive), mode == "receiveonly", { mode = "receiveonly" })
                    TelosTechPill(stringResource(I18nR.string.telos_sync_folder_both), mode == "sendreceive", { mode = "sendreceive" })
                }
            }
        },
        confirmButton = {
            TextButton({ save(label.ifBlank { FileName(path) }, path, mode) }, enabled = path.isNotBlank()) {
                Text(stringResource(I18nR.string.hc_save))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(I18nR.string.hc_cancel)) } },
    )
}

private fun FileName(path: String) = java.io.File(path).name.ifBlank { "folder" }
