package de.mm20.launcher2.ui.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SdCardSyncHelperTest {

    @Test
    fun quickLaptopPresets_includesSdCardAndStandardFolders() {
        val internal = SyncVolume("primary", "Internal", File("/storage/emulated/0"), removable = false)
        val sd = SyncVolume("ABCD-1234", "SD Card", File("/storage/ABCD-1234"), removable = true)

        val presets = SdCardSyncHelper.quickLaptopPresets(listOf(internal, sd))
        assertEquals(4, presets.size)
        assertTrue(presets.first().isSdCard)
        assertEquals("/storage/ABCD-1234", presets.first().path.path)
        assertTrue(presets.any { it.id == "camera" && it.path.path.endsWith("DCIM/Camera") })
        assertTrue(presets.any { it.id == "downloads" })
        assertTrue(presets.any { it.id == "documents" })
    }

    @Test
    fun isVolumeSafeForSync_detectsMissingDirectory() {
        val missing = File("/nonexistent/telos_sd_test_volume")
        assertFalse(SdCardSyncHelper.isVolumeSafeForSync(missing))
    }

    @Test
    fun formatFreeSpaceGb_formatsHumanReadable() {
        assertEquals("0 GB", SdCardSyncHelper.formatFreeSpaceGb(0L))
        assertEquals("2.0 GB", SdCardSyncHelper.formatFreeSpaceGb(2L * 1024 * 1024 * 1024))
    }
}
