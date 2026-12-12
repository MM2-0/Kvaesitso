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
    fun unrecognizedAppsRemainAccessible() {
        assertEquals(AppCategory.OTHER, AppCategory.classify("example.app", null))
        assertEquals(AppCategory.OTHER, AppCategory.classify("example.app", Int.MAX_VALUE))
    }
}
