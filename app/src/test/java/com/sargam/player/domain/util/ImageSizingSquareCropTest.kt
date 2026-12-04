package com.sargam.player.domain.util

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class ImageSizingSquareCropTest {

    @Test
    fun cropSquareBitmap_trimsTopBottomLetterboxBars_from4x3YouTubeThumb() {
        val w = 160
        val h = 120
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        for (y in 0 until h) {
            val isBlackBar = y < 20 || y >= 100
            val pixel = if (isBlackBar) Color.BLACK else Color.rgb(210, 90, 50)
            for (x in 0 until w) {
                bmp.setPixel(x, y, pixel)
            }
        }

        val cropped = ImageSizing.cropSquareBitmap(bmp)
        assertEquals(cropped.width, cropped.height)
        assertEquals(80, cropped.width)
        val center = cropped.getPixel(cropped.width / 2, cropped.height / 2)
        val topCorner = cropped.getPixel(4, 2)
        assertEquals(Color.rgb(210, 90, 50), center)
        assertTrue(Color.red(topCorner) > 150)
    }

    @Test
    fun cropSquareBitmap_trimsLeftRightPillarboxBars_from16x9Thumb() {
        val w = 160
        val h = 90
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val isSideBar = x < 35 || x >= 125
                bmp.setPixel(x, y, if (isSideBar) Color.BLACK else Color.rgb(60, 140, 200))
            }
        }

        val cropped = ImageSizing.cropSquareBitmap(bmp)
        assertEquals(cropped.width, cropped.height)
        assertEquals(90, cropped.width)
        assertEquals(Color.rgb(60, 140, 200), cropped.getPixel(cropped.width / 2, cropped.height / 2))
    }

    @Test
    fun cropSquareBitmap_alreadySquare_returnsSameBitmap() {
        val bmp = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        val cropped = ImageSizing.cropSquareBitmap(bmp)
        assertSame(bmp, cropped)
    }
}
