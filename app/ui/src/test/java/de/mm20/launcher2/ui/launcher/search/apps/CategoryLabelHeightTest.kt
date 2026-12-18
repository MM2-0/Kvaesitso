package de.mm20.launcher2.ui.launcher.search.apps

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryLabelHeightTest {
    private val density = Density(density = 3f, fontScale = 1f)

    @Test
    fun launcherThemeUsesRelativeLineHeight() {
        assertEquals(16.dp, density.categoryLabelHeight(12.sp, (16f / 12f).em))
        assertEquals(21.dp, density.categoryLabelHeight(14.sp, 1.5.em))
    }

    @Test
    fun absoluteLineHeightIsIndependentOfFontSize() {
        assertEquals(18.dp, density.categoryLabelHeight(14.sp, 18.sp))
    }

    @Test
    fun unspecifiedUnitsFallBackToBodySmall() {
        assertEquals(16.dp, density.categoryLabelHeight(TextUnit.Unspecified, TextUnit.Unspecified))
    }
}
