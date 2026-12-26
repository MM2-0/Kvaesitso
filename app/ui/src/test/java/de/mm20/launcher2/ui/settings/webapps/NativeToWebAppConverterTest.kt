package de.mm20.launcher2.ui.settings.webapps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeToWebAppConverterTest {

    @Test
    fun matchInstalledPackages_findsConvertibleAndSkipsExisting() {
        val installed = setOf(
            "com.google.android.apps.bard",
            "com.openai.chatgpt",
            "com.instagram.android",
            "gr.eurobank.mobile",
            "com.unknown.random.app",
        )
        val existing = setOf("https://www.instagram.com/")
        val matches = NativeToWebAppConverter.matchInstalledPackages(installed, existing)

        assertEquals(3, matches.size)
        assertTrue(matches.any { it.name == "Gemini" && it.category == "AI" })
        assertTrue(matches.any { it.name == "ChatGPT" && it.category == "AI" })
        assertTrue(matches.any { it.name == "Eurobank" && it.category == "Banking" })
    }
}
