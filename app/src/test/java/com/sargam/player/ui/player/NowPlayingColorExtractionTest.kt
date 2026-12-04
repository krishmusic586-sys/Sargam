package com.sargam.player.ui.player

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.sargam.player.core.designsystem.palette.CoverColorCache
import com.sargam.player.core.designsystem.palette.PaletteColors
import com.sargam.player.core.designsystem.palette.extractCoverColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NowPlayingColorExtractionTest {

    @Test
    fun extractCoverColors_areaDominance_returnsBlueBaseAndExcludesRed() {
        val width = 64
        val height = 64
        val total = width * height
        val pixels = IntArray(total)

        // 85% blue pixels
        val blueCount = (total * 0.85f).toInt()
        val blueColor = AndroidColor.rgb(30, 100, 220)
        for (i in 0 until blueCount) {
            pixels[i] = blueColor
        }

        // 3% red square
        val redCount = (total * 0.03f).toInt()
        val redColor = AndroidColor.rgb(220, 20, 30)
        for (i in blueCount until blueCount + redCount) {
            pixels[i] = redColor
        }

        // Remaining 12% neutral dark gray
        val grayColor = AndroidColor.rgb(40, 40, 45)
        for (i in (blueCount + redCount) until total) {
            pixels[i] = grayColor
        }

        val bitmap = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        val palette = extractCoverColors(bitmap)

        fun getHue(colorInt: Int): Float {
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(colorInt, hsl)
            return hsl[0]
        }

        fun isRed(colorInt: Int): Boolean {
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(colorInt, hsl)
            val h = hsl[0]
            val s = hsl[1]
            return s > 0.30f && (h in 0f..25f || h in 335f..360f)
        }

        val primaryInt = palette.primary.toArgb()
        val primaryHue = getHue(primaryInt)

        // Base colour must follow the main 85% area colour (blue, hue ~190-250)
        assertTrue(
            "Expected blue base colour (hue 190..250), but got hue $primaryHue",
            primaryHue in 190f..250f
        )

        // Red (3% area) must be filtered out by the 8% population threshold
        assertFalse("Primary color must not be red", isRed(palette.primary.toArgb()))
        assertFalse("Secondary color must not be red", isRed(palette.secondary.toArgb()))
        assertFalse("Tertiary color must not be red", isRed(palette.tertiary.toArgb()))

        // Contrast against white text must be >= 4.5:1 (WCAG AA)
        val contrast = ColorUtils.calculateContrast(AndroidColor.WHITE, primaryInt)
        assertTrue(
            "Base colour contrast with white text must be >= 4.5:1, got $contrast",
            contrast >= 4.5
        )
    }

    @Test
    fun coverColorCache_cachesPerCoverUrl() {
        CoverColorCache.clear()
        val testUrl = "https://example.com/cover/art123.jpg"

        val testPalette = PaletteColors(
            primary = androidx.compose.ui.graphics.Color(0xFF1E64DC),
            secondary = androidx.compose.ui.graphics.Color(0xFF2E7AE6),
            tertiary = androidx.compose.ui.graphics.Color(0xFF0F4499)
        )

        CoverColorCache.put(testUrl, testPalette)

        val retrieved = CoverColorCache.get(testUrl)
        assertNotNull(retrieved)
        assertEquals(testPalette.primary, retrieved?.primary)
    }
}
