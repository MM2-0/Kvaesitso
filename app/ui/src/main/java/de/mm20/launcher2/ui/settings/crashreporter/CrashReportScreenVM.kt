package de.mm20.launcher2.ui.settings.crashreporter

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import de.mm20.launcher2.crashreporter.CrashReport
import de.mm20.launcher2.crashreporter.CrashReporter
import de.mm20.launcher2.crashreporter.DeviceInfo
import kotlinx.coroutines.flow.flow
import java.io.File

class CrashReportScreenVM : ViewModel() {
    fun getCrashReport(fileName: String) = flow<CrashReport?> {
        emit(CrashReporter.getCrashReport(fileName))
    }

    fun getDeviceInformation(context: Context): DeviceInfo {
        return CrashReporter.getDeviceInformation(context)
    }

    fun createIssue(context: Context, crashReport: CrashReport) {
        val stacktrace = crashReport.stacktrace?.lines()?.let {
            if (it.size > 15) it.subList(0, 15)
                .joinToString("\n") + "\n[${it.size - 15} lines truncated]"
            else it.joinToString("\n")
        } ?: ""

        val title = formatTitle(crashReport.stacktrace ?: "")

        val deviceInfo = getDeviceInformation(context)
        val url = Uri.Builder()
            .scheme("https")
            .authority("github.com")
            .path("MM2-0/Kvaesitso/issues/new")
            .appendQueryParameter("template", "99-crash-report.yml")
            .appendQueryParameter("title", title)
            .appendQueryParameter("stacktrace", stacktrace)
            .appendQueryParameter("app_version", deviceInfo.appVersion)
            .appendQueryParameter("channel", deviceInfo.appChannel.value)
            .appendQueryParameter(
                "android_version",
                "Android ${deviceInfo.androidVersion} (${deviceInfo.buildNumber}, ${deviceInfo.buildTags})"
            )
            .appendQueryParameter(
                "device_model",
                "${deviceInfo.manufacturer} ${deviceInfo.model} (${deviceInfo.product})"
            )
            .appendQueryParameter("cpu_abi", deviceInfo.abis.joinToString())
            .build()
            .toString()

        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse(url)
        })
    }

    private fun formatTitle(stacktrace: String?): String {
        val firstLine = stacktrace?.lineSequence()?.firstOrNull()?.trim().orEmpty()
        return firstLine
            .replace(Regex(""""(?:\\.|[^"\\])*""""), "\"...\"")
            .replace(Regex("""(?<!\w)'(?:\\.|[^'\\])*'(?!\w)"""), "'...'")
            .replace(Regex("""\b[a-zA-Z][a-zA-Z0-9+.-]*://[^\s"'<>]+"""), "...")
            .replace(Regex("""\b[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\b"""), "...")
            .replace(Regex("""\b0x[0-9a-fA-F]+\b|\b\d+\b"""), "...")
            .replace(Regex("""(?:[A-Za-z_$][\w$]*\.)+([A-Z_$][\w$]*)"""), "$1")
    }

    fun shareCrashReport(context: Context, crashReport: CrashReport) {

        val uri = FileProvider.getUriForFile(
            context,
            context.applicationContext.packageName + ".fileprovider",
            File(crashReport.filePath)
        )
        val intent = Intent(Intent.ACTION_SEND)
        intent.type = "*/*"
        intent.putExtra(
            Intent.EXTRA_TEXT,
            CrashReporter.getDeviceInformation(context).toFormattedString()
        )
        intent.putExtra(Intent.EXTRA_STREAM, uri)
        context.startActivity(Intent.createChooser(intent, "Share via"))
    }

}
