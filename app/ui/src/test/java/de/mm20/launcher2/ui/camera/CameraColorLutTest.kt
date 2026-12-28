package de.mm20.launcher2.ui.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class CameraColorLutTest {
    @Test fun interpolatesCubeWithRedVaryingFastestAndPreservesAlpha() {
        val swapRedBlue = buildString {
            appendLine("LUT_3D_SIZE 2")
            for (b in 0..1) for (g in 0..1) for (r in 0..1) appendLine("$b $g $r")
        }
        val lut = CameraColorLut.read(swapRedBlue.byteInputStream())
        assertEquals(0x7fff8040, lut.transform(0x7f4080ff))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMissingEntries() {
        CameraColorLut.read("LUT_3D_SIZE 2\n0 0 0".byteInputStream())
    }
}
