package com.sargam.player.domain.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import coil.Coil
import coil.request.ImageRequest
import coil.size.Size
import coil.transform.Transformation
import com.sargam.player.domain.model.Song
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Standard cover sizes across Sargam.
 * THUMBNAIL (544px) is shared across lists, cards, and mini player so images are cached once.
 * FULL (1000px) is used for the full Now Playing sheet cover.
 */
enum class CoverSize(val px: Int) {
    THUMBNAIL(544),
    FULL(1000)
}

/**
 * Helper to ensure sharp, density-appropriate image URLs across Sargam.
 * Handles rewriting size suffixes for YouTube Music/Google Content URLs
 * and fallback chains for YouTube thumbnails.
 */
object ImageSizing {
    const val PIXELS_THUMBNAIL = 544
    const val PIXELS_NOW_PLAYING = 1000
    const val PIXELS_LIST_ROW = 544
    const val PIXELS_SMALL_CARD = 544
    const val PIXELS_WIDE_CARD = 544
    const val PIXELS_ALBUM_GRID = 544
    const val PIXELS_MIX_COLLAGE = 240
    const val PIXELS_MINI_PLAYER = 144
    const val PIXELS_LIST_ICON = 144
    const val PIXELS_ARTIST_HEADER = 1080
    const val PIXELS_ARTIST_PHOTO = 400
    const val PIXELS_BLUR_SOURCE = 64

    private val W_H_REGEX = Regex("=w\\d+-h\\d+")
    private val W_SINGLE_REGEX = Regex("=w\\d+(?=[^0-9]|$)")
    private val S_REGEX = Regex("=s\\d+(?=[^0-9]|$)")
    private val YTIMG_REGEX = Regex("/(default|mqdefault|hqdefault|sddefault|maxresdefault)\\.jpg(\\?.*)?$")

    /**
     * Standardized cover URL getter used by lists, mini player, and full player.
     */
    fun coverUrl(song: Song?, size: CoverSize = CoverSize.THUMBNAIL): String? {
        return coverUrl(song?.artworkUri, size)
    }

    fun coverUrl(url: String?, size: CoverSize = CoverSize.THUMBNAIL): String? {
        if (url.isNullOrBlank()) return null
        return forPx(url, size.px)
    }

    /**
     * Standardized cache key ensuring identical Coil memoryCacheKey and diskCacheKey.
     */
    fun coverCacheKey(song: Song?, size: CoverSize = CoverSize.THUMBNAIL): String? {
        return coverCacheKey(song?.artworkUri, size)
    }

    fun coverCacheKey(url: String?, size: CoverSize = CoverSize.THUMBNAIL): String? {
        if (url.isNullOrBlank()) return null
        return coverUrl(url, size)
    }

    /**
     * Preloads the cover of a tapped song before player UI transitions.
     */
    fun preloadCover(context: Context, song: Song?, size: CoverSize = CoverSize.THUMBNAIL) {
        if (song == null) return
        val url = coverUrl(song, size) ?: return
        val key = coverCacheKey(song, size) ?: return
        try {
            val imageLoader = Coil.imageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(url)
                .memoryCacheKey(key)
                .diskCacheKey(key)
                .size(size.px, size.px)
                .scale(coil.size.Scale.FILL)
                .transformations(SquareCoverTransformation)
                .build()
            imageLoader.enqueue(request)
        } catch (_: Throwable) {
            // Ignore in environments where Android Context / Coil is uninitialized
        }
    }

    /**
     * Rewrites image URLs to request the specified dimension in pixels.
     * Keeps any additional parameters (e.g. -l90-rj, -c, etc.).
     * Leaves URLs without known size patterns untouched.
     */
    fun forPx(url: String?, px: Int): String? {
        if (url.isNullOrBlank()) return null

        if (url.contains("=w") && W_H_REGEX.containsMatchIn(url)) {
            return W_H_REGEX.replace(url, "=w$px-h$px")
        }

        if (url.contains("=w") && W_SINGLE_REGEX.containsMatchIn(url)) {
            return W_SINGLE_REGEX.replace(url, "=w$px-h$px")
        }

        if (url.contains("=s") && S_REGEX.containsMatchIn(url)) {
            return S_REGEX.replace(url, "=s$px")
        }

        if (url.contains("i.ytimg.com") || url.contains("img.youtube.com")) {
            val chain = getYtImgFallbackOrder(url)
            return chain.firstOrNull() ?: url
        }

        if ((url.contains("googleusercontent.com") || url.contains("ggpht.com")) && !url.contains("=w") && !url.contains("=s")) {
            return if (url.contains("?")) "$url&=w$px-h$px" else "$url=w$px-h$px"
        }

        return url
    }

    /**
     * Returns the fallback order for i.ytimg.com and img.youtube.com URLs:
     * maxresdefault -> sddefault -> hqdefault -> mqdefault -> default.
     */
    fun getYtImgFallbackOrder(url: String): List<String> {
        if (!url.contains("i.ytimg.com") && !url.contains("img.youtube.com")) return listOf(url)
        val match = YTIMG_REGEX.find(url) ?: return listOf(url)
        val query = match.groupValues.getOrNull(2) ?: ""
        val baseUrl = url.substring(0, match.range.first)
        return listOf(
            "$baseUrl/maxresdefault.jpg$query",
            "$baseUrl/sddefault.jpg$query",
            "$baseUrl/hqdefault.jpg$query",
            "$baseUrl/mqdefault.jpg$query",
            "$baseUrl/default.jpg$query"
        ).distinct()
    }

    /**
     * Resolves the candidate URL chain for loading an image.
     */
    fun getFallbackChain(url: String?, px: Int): List<String> {
        if (url.isNullOrBlank()) return emptyList()
        if (url.contains("i.ytimg.com") || url.contains("img.youtube.com")) {
            return getYtImgFallbackOrder(url)
        }
        val sized = forPx(url, px)
        return if (sized != null && sized != url) {
            listOf(sized, url)
        } else if (sized != null) {
            listOf(sized)
        } else {
            emptyList()
        }
    }

    /**
     * Trims dark letterbox/pillarbox bars from non-square thumbnails (e.g. 4:3 hqdefault.jpg
     * or 16:9 YouTube frames) and returns a centered square crop.
     * Shared across Mini Player, Now Playing, cards, and MediaSession notification artwork.
     */
    fun cropSquareBitmap(source: Bitmap): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= 1 || height <= 1) return source

        var left = 0
        var right = width
        var top = 0
        var bottom = height

        val needLetterboxTrim = width != height
        if (needLetterboxTrim && source.config != Bitmap.Config.HARDWARE) {
            val maxTrimY = (height * 0.30f).roundToInt()
            val maxTrimX = (width * 0.30f).roundToInt()

            while (top < maxTrimY && bottom - top > height * 0.40f && isRowBlackBar(source, top, width)) {
                top++
            }
            while (height - bottom < maxTrimY && bottom - top > height * 0.40f && isRowBlackBar(source, bottom - 1, width)) {
                bottom--
            }
            while (left < maxTrimX && right - left > width * 0.40f && isColumnBlackBar(source, left, top, bottom)) {
                left++
            }
            while (width - right < maxTrimX && right - left > width * 0.40f && isColumnBlackBar(source, right - 1, top, bottom)) {
                right--
            }
        }

        val trimmedW = (right - left).coerceAtLeast(1)
        val trimmedH = (bottom - top).coerceAtLeast(1)
        val side = min(trimmedW, trimmedH).coerceAtLeast(1)
        val cropX = (left + (trimmedW - side) / 2).coerceIn(0, (width - side).coerceAtLeast(0))
        val cropY = (top + (trimmedH - side) / 2).coerceIn(0, (height - side).coerceAtLeast(0))

        if (cropX == 0 && cropY == 0 && side == width && side == height) {
            return source
        }
        return Bitmap.createBitmap(source, cropX, cropY, side, side)
    }

    private fun isRowBlackBar(bitmap: Bitmap, y: Int, width: Int): Boolean {
        val sampleCount = 7
        val startX = width / 8
        val span = (width * 3) / 4
        if (span <= 0) return false
        for (i in 0 until sampleCount) {
            val x = (startX + (span * i) / (sampleCount - 1)).coerceIn(0, width - 1)
            if (!isNearBlackPixel(bitmap.getPixel(x, y))) return false
        }
        return true
    }

    private fun isColumnBlackBar(bitmap: Bitmap, x: Int, top: Int, bottom: Int): Boolean {
        val h = bottom - top
        if (h <= 4) return false
        val sampleCount = 7
        val startY = top + h / 8
        val span = (h * 3) / 4
        for (i in 0 until sampleCount) {
            val y = (startY + (span * i) / (sampleCount - 1)).coerceIn(top, bottom - 1)
            if (!isNearBlackPixel(bitmap.getPixel(x, y))) return false
        }
        return true
    }

    private fun isNearBlackPixel(pixel: Int): Boolean {
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        return r <= 20 && g <= 20 && b <= 20
    }

    /**
     * Shared Coil transformation applying [cropSquareBitmap] to cover art.
     */
    object SquareCoverTransformation : Transformation {
        override val cacheKey: String = "sargam_square_cover_crop_v1"

        override suspend fun transform(input: Bitmap, size: Size): Bitmap = cropSquareBitmap(input)
    }
}
