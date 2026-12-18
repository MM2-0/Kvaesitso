package de.mm20.launcher2.applications

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class AppCategoryTest {
    @Test
    fun androidCategoryTakesPriorityOverFallbacks() {
        assertEquals(AppCategory.GAMES, AppCategory.classify("com.android.settings", ApplicationInfo.CATEGORY_GAME))
        assertEquals(AppCategory.ENTERTAINMENT, AppCategory.classify("example.player", ApplicationInfo.CATEGORY_AUDIO))
    }

    @Test
    fun usesLocalFallbackForAppsWithoutACategory() {
        assertEquals(AppCategory.UTILITIES, AppCategory.classify("com.android.settings", ApplicationInfo.CATEGORY_UNDEFINED))
        assertEquals(AppCategory.PRODUCTIVITY, AppCategory.classify("com.android.calendar", null))
    }

    @Test
    fun recognizesNewGroupsAndManufacturerApps() {
        assertEquals(AppCategory.HEALTH_FITNESS, AppCategory.classify("com.hevy", null))
        assertEquals(AppCategory.EDUCATION, AppCategory.classify("pes.pesu", null))
        assertEquals(AppCategory.DEVELOPER_TOOLS, AppCategory.classify("com.github.android", ApplicationInfo.CATEGORY_PRODUCTIVITY))
        assertEquals(AppCategory.UTILITIES, AppCategory.classify("com.sec.android.app.clockpackage", null))
    }

    @Test
    fun recognizesRegionalPackages() {
        assertEquals(AppCategory.SHOPPING, AppCategory.classify("in.amazon.mShop.android.shopping", null))
        assertEquals(AppCategory.TRAVEL_MAPS, AppCategory.classify("com.aum.nammametro", null))
        assertEquals(AppCategory.TRAVEL_MAPS, AppCategory.classify("com.disha.quickride", null))
    }

    @Test
    fun builtInToolsRequireAnExactSegmentAndSystemFlag() {
        fun category(id: String, system: Boolean = true, metadata: Int? = null) =
            AppCategory.classify(id, metadata, system)

        assertEquals(AppCategory.UTILITIES, category("com.vendor.deskclock"))
        assertEquals(AppCategory.CREATIVITY, category("com.vendor.camera"))
        assertEquals(AppCategory.PRODUCTIVITY, category("com.vendor.notes"))
        assertEquals(AppCategory.SOCIAL, category("com.vendor.notes", metadata = ApplicationInfo.CATEGORY_SOCIAL))
        assertEquals(AppCategory.OTHER, category("com.example.camera", system = false))
        assertEquals(AppCategory.OTHER, category("com.vendor.camerastore"))
        assertEquals(AppCategory.OTHER, category("com.vendor.camera.plugin"))
    }

    @Test
    fun unrecognizedAppsRemainAccessible() {
        assertEquals(AppCategory.OTHER, AppCategory.classify("example.app", null))
        assertEquals(AppCategory.OTHER, AppCategory.classify("example.app", Int.MAX_VALUE))
    }
}
