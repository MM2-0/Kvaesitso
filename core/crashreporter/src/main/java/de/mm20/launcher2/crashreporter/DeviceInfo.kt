package de.mm20.launcher2.crashreporter

import android.os.Build

enum class AppChannel(val value: String) {
    GitHub("GitHub"),
    FDroid("F-Droid"),
    Nightly("Nightly"),
    Debug("Debug"),
    Custom("Custom")
}

data class DeviceInfo(
    val appVersion: String,
    val appChannel: AppChannel,
    val manufacturer: String = Build.MANUFACTURER,
    val model: String = Build.MODEL,
    val product: String = Build.PRODUCT,
    val androidVersion: String = if (Build.VERSION.SDK_INT >= 30) Build.VERSION.RELEASE_OR_CODENAME else Build.VERSION.RELEASE,
    val buildNumber: String = Build.ID,
    val buildTags: String = Build.TAGS,
    val abis: List<String> = Build.SUPPORTED_ABIS.toList()
) {
    fun toFormattedString(): String {
        return "App Version: $appVersion\n" +
                "App Channel: $appChannel\n" +
                "Manufacturer: $manufacturer\n" +
                "Model: $model\n" +
                "Product: $product\n" +
                "Android Version: $androidVersion\n" +
                "Build Number: $buildNumber\n" +
                "Build Tags: $buildTags\n" +
                "ABIs: ${abis.joinToString(", ")}"
    }
}