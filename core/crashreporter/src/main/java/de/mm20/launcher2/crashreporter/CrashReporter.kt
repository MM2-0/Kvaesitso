package de.mm20.launcher2.crashreporter

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.balsikandar.crashreporter.CrashReporter
import com.balsikandar.crashreporter.utils.CrashUtil
import com.balsikandar.crashreporter.utils.getAppSignature
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object CrashReporter {
    fun logException(e: Exception) {
        if (e !is CancellationException) {
            CrashReporter.logException(e)
        }
        Log.e("MM20", Log.getStackTraceString(e))
    }

    suspend fun getCrashReports(): List<CrashReport> {
        val files = withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val path = CrashReporter.getCrashReportPath()?.takeIf { it.isNotEmpty() }
                ?: CrashUtil.getDefaultPath()
            File(path).listFiles { f ->
                f.lastModified() > now - 7 * 24 * 60 * 60 * 1000L
            }?.sortedByDescending { it.lastModified() }
        }
        return files?.map { CrashReport.fromFile(it, false) } ?: emptyList()
    }

    suspend fun getCrashReport(filePath: String): CrashReport {
        return CrashReport.fromFile(File(filePath), true)
    }

    fun getDeviceInformation(context: Context): DeviceInfo {
        return DeviceInfo(
            appVersion = getAppVersion(context),
            appChannel = getChannel(context),
        )
    }

    private fun getAppVersion(context: Context): String {
        try {
            val packageInfo = context.getPackageManager()
                .getPackageInfo(context.getPackageName(), 0)
            return packageInfo.versionName ?: "Unknown"
        } catch (e: PackageManager.NameNotFoundException) {
            throw RuntimeException("Could not get package name: " + e)
        }
    }

    private fun getChannel(context: Context): AppChannel {
        val signature = getAppSignature(context)
        val pkg = context.packageName
        val version = getAppVersion(context)
        return when (pkg) {
            "de.mm20.launcher2.debug" -> AppChannel.Debug
            "de.mm20.launcher2.nightly" if (signature == "C1:58:6F:DC:36:E3:54:DO:BE:1D:7B:BO:92:49:AD:5E:B7:71:59:8F" && version.endsWith("-nightly")) -> AppChannel.Nightly
            "de.mm20.launcher2.release" if (signature == "AF:1D:5F:4A:72:FB:AF:9F:CE:32:81:42:D1:ED:4A:3E:A4:E7:75:74") -> AppChannel.GitHub
            "de.mm20.launcher2.release" if (version.endsWith("-fdroid")) -> AppChannel.FDroid
            else -> AppChannel.Custom
        }
    }
}