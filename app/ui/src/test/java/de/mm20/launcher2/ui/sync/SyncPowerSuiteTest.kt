package de.mm20.launcher2.ui.sync

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPowerSuiteTest {

    @Test
    fun canRunTransfer_enforcesWifiSsidBatteryAndRoaming() {
        val cond = SharedTransferConditions(
            wifiOnly = true,
            allowedSsids = setOf("HomeWiFi"),
            chargingOnly = false,
            minBatteryPercent = 25,
            blockOnRoaming = true,
        )
        assertTrue(SyncPowerSuite.canRunTransfer(cond, onWifi = true, currentSsid = "HomeWiFi", isCharging = false, batteryPercent = 50, isRoaming = false))
        assertFalse(SyncPowerSuite.canRunTransfer(cond, onWifi = false, currentSsid = null, isCharging = true, batteryPercent = 100, isRoaming = false))
        assertFalse(SyncPowerSuite.canRunTransfer(cond, onWifi = true, currentSsid = "CafeWiFi", isCharging = true, batteryPercent = 100, isRoaming = false))
        assertFalse(SyncPowerSuite.canRunTransfer(cond, onWifi = true, currentSsid = "HomeWiFi", isCharging = false, batteryPercent = 15, isRoaming = false))
        assertFalse(SyncPowerSuite.canRunTransfer(cond, onWifi = true, currentSsid = "HomeWiFi", isCharging = true, batteryPercent = 90, isRoaming = true))
    }

    @Test
    fun convertResilioIgnoreListToStignore_preservesRulesAndExcludesResilioMetadata() {
        val resilio = """
            # Resilio defaults
            .DS_Store
            Thumbs.db
            temp\*.bak
        """.trimIndent()
        val stignore = SyncPowerSuite.convertResilioIgnoreListToStignore(resilio)
        assertTrue(stignore.contains(".sync"))
        assertTrue(stignore.contains("*.!sync"))
        assertTrue(stignore.contains(".DS_Store"))
        assertTrue(stignore.contains("temp/*.bak"))
    }
}
