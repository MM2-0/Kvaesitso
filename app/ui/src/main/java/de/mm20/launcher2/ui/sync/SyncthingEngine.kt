package de.mm20.launcher2.ui.sync

import android.content.Context
import android.os.Build
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal data class SyncthingDevice(val id: String, val name: String)
internal data class SyncthingFolder(
    val id: String, val label: String, val path: String, val type: String,
)
internal data class SyncthingPending(val id: String, val label: String, val from: String)

internal object SyncthingFolders {
    fun typeFlag(send: Boolean, receive: Boolean) = when {
        send && receive -> "sendreceive"
        receive -> "receiveonly"
        else -> "sendonly"
    }
    fun folderId(label: String) = label.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "folder" }.take(64)
}

internal class SyncthingEngine(private val context: Context) {
    private val home = File(context.noBackupFilesDir, "syncthing")
    private val binary = File(context.filesDir, "syncthing")
    @Volatile private var process: Process? = null
    @Volatile private var apiKey: String = ""
    @Volatile private var port: Int = 18384

    suspend fun status(): Result<Pair<String, List<SyncthingFolder>>> = withContext(Dispatchers.IO) {
        runCatching {
            startLocked()
            val me = json("GET", "/rest/system/status").getString("myID")
            val folders = array("/rest/config/folders").let { items ->
                (0 until items.length()).map { i ->
                    val f = items.getJSONObject(i)
                    SyncthingFolder(f.getString("id"), f.optString("label", f.getString("id")), f.getString("path"), f.optString("type", "sendreceive"))
                }
            }
            me to folders
        }
    }

    suspend fun devices(): List<SyncthingDevice> = withContext(Dispatchers.IO) {
        val array = array("/rest/config/devices")
        (0 until array.length()).map { i ->
            val d = array.getJSONObject(i)
            SyncthingDevice(d.getString("deviceID"), d.optString("name", d.getString("deviceID").take(7)))
        }
    }

    suspend fun pending(): List<SyncthingPending> = withContext(Dispatchers.IO) {
        val obj = json("GET", "/rest/cluster/pending/folders")
        obj.keys().asSequence().map { id ->
            val offered = obj.getJSONObject(id).optJSONObject("offeredBy")
            val from = offered?.keys()?.asSequence()?.firstOrNull().orEmpty()
            val label = offered?.optJSONObject(from)?.optString("label").orEmpty().ifBlank { id }
            SyncthingPending(id, label, from)
        }.toList()
    }

    suspend fun addDevice(id: String, name: String) = withContext(Dispatchers.IO) {
        val device = JSONObject().put("deviceID", id.filter { it.isLetterOrDigit() }).put("name", name.ifBlank { "Device" }).put("addresses", JSONArray().put("dynamic"))
        json("POST", "/rest/config/devices", device)
    }

    suspend fun shareFolder(
        label: String,
        path: String,
        type: String,
        deviceIds: List<String>,
        explicitFolderId: String? = null,
    ) = withContext(Dispatchers.IO) {
        File(path).mkdirs()
        val devices = JSONArray()
        deviceIds.filter { it.isNotBlank() }.forEach { devices.put(JSONObject().put("deviceID", it)) }
        val resolvedId = explicitFolderId?.takeIf { it.isNotBlank() }
            ?: (SyncthingFolders.folderId(label) + "-" + UUID.randomUUID().toString().take(8))
        val body = JSONObject()
            .put("id", resolvedId)
            .put("label", label.ifBlank { resolvedId })
            .put("path", path)
            .put("type", type)
            .put("devices", devices)
            .put("rescanIntervalS", 60)
            .put("fsWatcherEnabled", true)
        json("POST", "/rest/config/folders", body)
    }

    suspend fun acceptPending(folder: SyncthingPending, path: String, type: String) = withContext(Dispatchers.IO) {
        shareFolder(
            label = folder.label.ifBlank { folder.id },
            path = path,
            type = type,
            deviceIds = listOf(folder.from).filter { it.isNotBlank() },
            explicitFolderId = folder.id,
        )
    }

    private fun startLocked() {
        if (process?.isAlive == true && apiKey.isNotBlank()) return
        ensureBinary()
        home.mkdirs()
        File(home, ".stignore").createNewFile()
        val gui = File(home, "config.xml")
        process = ProcessBuilder(
            binary.absolutePath, "serve", "--home=${home.path}", "--no-browser",
            "--gui-address=127.0.0.1:$port", "--no-upgrade",
        ).directory(home).redirectErrorStream(true).apply {
            environment()["STNODEFAULTFOLDER"] = "1"
            environment()["STNOUPGRADE"] = "1"
        }.start()
        repeat(40) {
            if (gui.isFile) {
                apiKey = Regex("<apikey>([^<]+)</apikey>").find(gui.readText())?.groupValues?.get(1).orEmpty()
                if (apiKey.isNotBlank()) {
                    // Wait until the local REST API actually accepts connections.
                    if (runCatching { json("GET", "/rest/system/ping") }.isSuccess) return
                }
            }
            Thread.sleep(250)
        }
        check(apiKey.isNotBlank()) { "syncthing gui key missing" }
    }

    private val versionFile = File(context.filesDir, "syncthing.version")

    fun installedVersion(): String? =
        if (versionFile.isFile) versionFile.readText().trim().takeIf { it.isNotEmpty() } else null

    suspend fun updateToLatest(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            process?.destroy()
            process = null
            ensureBinary(forceUpdate = true)
            installedVersion() ?: "latest"
        }
    }

    private fun ensureBinary(forceUpdate: Boolean = false) {
        if (!forceUpdate && binary.isFile && binary.canExecute() && binary.length() > 1_000_000) return
        val arch = when {
            Build.SUPPORTED_ABIS.contains("arm64-v8a") -> "arm64"
            Build.SUPPORTED_ABIS.contains("x86_64") -> "amd64"
            else -> error("syncthing needs arm64")
        }
        val api = URL("https://api.github.com/repos/syncthing/syncthing/releases/latest").openConnection() as HttpURLConnection
        api.setRequestProperty("User-Agent", "Telos-Sync")
        api.connectTimeout = 15000
        api.readTimeout = 30000
        val release = api.inputStream.bufferedReader().use { JSONObject(it.readText()) }
        val tag = release.getString("tag_name")
        if (!forceUpdate && installedVersion() == tag && binary.isFile && binary.canExecute()) return
        val asset = "syncthing-linux-$arch-$tag.tar.gz"
        val sumsUrl = release.getJSONArray("assets").let { assets ->
            (0 until assets.length()).map { assets.getJSONObject(it) }.first { it.getString("name").startsWith("sha256sum") && it.getString("name").endsWith(".txt") }
        }.getString("browser_download_url")
        val expected = URL(sumsUrl).openStream().bufferedReader().use { it.readText() }
            .lineSequence().map { it.trim().split(Regex("\\s+")) }
            .first { it.size >= 2 && it.last().endsWith(asset) }.first()
        val archiveUrl = release.getJSONArray("assets").let { assets ->
            (0 until assets.length()).map { assets.getJSONObject(it) }.first { it.getString("name") == asset }
        }.getString("browser_download_url")
        val gz = File.createTempFile("st", ".tgz", context.cacheDir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            URL(archiveUrl).openStream().use { input ->
                java.security.DigestInputStream(input, digest).use { src -> gz.outputStream().use { src.copyTo(it) } }
            }
            if (digest.digest().hex() != expected) throw SecurityException("syncthing checksum")
            val unpack = File(context.cacheDir, "st-unpack").apply { deleteRecursively(); mkdirs() }
            val tar = ProcessBuilder("tar", "-xzf", gz.absolutePath, "-C", unpack.absolutePath).start()
            check(tar.waitFor() == 0)
            val root = unpack.canonicalFile
            val found = unpack.walkTopDown().first { it.isFile && it.name == "syncthing" }
            check(found.canonicalFile.path.startsWith(root.path + "/")) { "zip slip" }
            found.copyTo(binary, overwrite = true)
            binary.setExecutable(true, false)
            versionFile.writeText(tag)
            unpack.deleteRecursively()
        } finally {
            gz.delete()
        }
    }

    private fun array(path: String): JSONArray {
        val trimmed = request("GET", path, null).trim()
        return if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONArray()
    }

    private fun json(method: String, path: String, body: JSONObject? = null): JSONObject {
        val trimmed = request(method, path, body).trim()
        return if (trimmed.startsWith("{")) JSONObject(trimmed) else JSONObject()
    }

    private fun request(method: String, path: String, body: JSONObject?): String {
        val conn = URL("http://127.0.0.1:$port$path").openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.setRequestProperty("X-API-Key", apiKey)
        conn.connectTimeout = 8000
        conn.readTimeout = 15000
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
        }
        val text = (if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream).bufferedReader().use { it.readText() }
        check(conn.responseCode in 200..299) { text.take(200) }
        return text
    }
}
