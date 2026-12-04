package com.sargam.player.domain

import com.sargam.player.domain.util.ImageSizing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageSizingTest {

    @Test
    fun suffixReplaced_withDimensions() {
        val input = "https://lh3.googleusercontent.com/music_art=w120-h120"
        val output = ImageSizing.forPx(input, 320)
        assertEquals("https://lh3.googleusercontent.com/music_art=w320-h320", output)
    }

    @Test
    fun otherParametersKept() {
        val inputWithFlags = "https://lh3.googleusercontent.com/music_art=w60-h60-l90-rj"
        val outputWithFlags = ImageSizing.forPx(inputWithFlags, 480)
        assertEquals("https://lh3.googleusercontent.com/music_art=w480-h480-l90-rj", outputWithFlags)

        val inputSquareAvatar = "https://yt3.ggpht.com/avatar=s120-c-k-c0x00ffffff-no-rj"
        val outputSquareAvatar = ImageSizing.forPx(inputSquareAvatar, 400)
        assertEquals("https://yt3.ggpht.com/avatar=s400-c-k-c0x00ffffff-no-rj", outputSquareAvatar)
    }

    @Test
    fun urlWithoutSuffix_leftUnchanged() {
        val plainUrl = "https://example.com/album_art.jpg"
        val output = ImageSizing.forPx(plainUrl, 320)
        assertEquals("https://example.com/album_art.jpg", output)

        val deezerUrl = "https://api.deezer.com/album/4567/image"
        val deezerOutput = ImageSizing.forPx(deezerUrl, 160)
        assertEquals("https://api.deezer.com/album/4567/image", deezerOutput)
    }

    @Test
    fun ytimgFallbackOrder() {
        val ytUrl = "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg"
        val fallbackOrder = ImageSizing.getYtImgFallbackOrder(ytUrl)

        assertEquals(5, fallbackOrder.size)
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg", fallbackOrder[0])
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/sddefault.jpg", fallbackOrder[1])
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", fallbackOrder[2])
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/mqdefault.jpg", fallbackOrder[3])
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/default.jpg", fallbackOrder[4])

        val forPxResult = ImageSizing.forPx(ytUrl, 1000)
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg", forPxResult)
    }
}
