package de.mm20.launcher2.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TelosBuiltInIconPackTest {

    @Test
    fun builtInPack_coversPopularGlobalAndGreekApps() {
        assertTrue(TelosBuiltInIconPack.supportedPackageCount() >= 30)
        assertNotNull(TelosBuiltInIconPack.specForPackage("com.whatsapp"))
        assertNotNull(TelosBuiltInIconPack.specForPackage("gr.gov.wallet"))
        assertNotNull(TelosBuiltInIconPack.specForPackage("com.e_food.android"))
        assertEquals("VPN", TelosBuiltInIconPack.specForPackage("com.surfshark.vpnclient.android")?.category)
    }

    @Test
    fun extractDominantBrandColor_prefersVibrantBrandHueOverWhiteBlackAndTransparent() {
        val transparent = 0x00000000
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        val gray = 0xFF888888.toInt()
        val spotifyGreen = 0xFF1DB954.toInt()

        val pixels = IntArray(100) { i ->
            when {
                i < 40 -> transparent
                i < 60 -> white
                i < 75 -> black
                i < 85 -> gray
                else -> spotifyGreen
            }
        }
        assertEquals(spotifyGreen, TelosBuiltInIconPack.extractDominantBrandColor(pixels))
    }

    @Test
    fun extractDominantBrandColor_fallsBackWhenNoVibrantPixels() {
        val fallback = 0xFF38BDF8.toInt()
        val pixels = IntArray(16) { 0xFFFFFFFF.toInt() }
        assertEquals(fallback, TelosBuiltInIconPack.extractDominantBrandColor(pixels, fallback))
        assertEquals(fallback, TelosBuiltInIconPack.extractDominantBrandColor(IntArray(0), fallback))
    }
}
