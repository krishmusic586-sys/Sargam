package com.sargam.player.core.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import com.sargam.player.core.logging.AppLog
import com.sargam.player.domain.util.CoverSize
import com.sargam.player.domain.util.ImageSizing

/**
 * AsyncArtworkImage loads album artwork following Sargam's fallback order:
 * 1. Target URI scaled to high-DPI target size with fallback chain
 * 2. Remote cover art fallback URI
 * 3. Procedural neutral dark container with music note icon [PlaceholderArtwork]
 *
 * Implements smooth transition between song covers with zero flicker:
 * - Keeps previous decoded cover on screen until new cover decodes (150ms crossfade)
 * - Displays placeholder only if no cover URL exists or all fallbacks fail
 * - Stable key caching preventing redundant painter resets while same URL is shown
 * - Uses shared thumbnail size (544px) across lists and mini player for instant memory cache hits
 * - Preloads thumbnail into full player placeholder to prevent any blank gap when expanding
 */
@Composable
fun AsyncArtworkImage(
    artworkUri: String?,
    seed: String,
    modifier: Modifier = Modifier,
    songKey: String? = null,
    fallbackUri: String? = null,
    shape: Shape = RoundedCornerShape(14.dp),
    alignment: Alignment = Alignment.Center,
    fontSize: TextUnit = 16.sp,
    targetPx: Int = ImageSizing.PIXELS_THUMBNAIL,
    contentDescription: String? = null,
    debugTag: String? = null,
    keepPreviousWhileLoading: Boolean = false
) {
    Box(
        modifier = modifier.clip(shape)
    ) {
        val targetUri = artworkUri?.ifBlank { null } ?: fallbackUri?.ifBlank { null }

        if (!targetUri.isNullOrBlank()) {
            val candidateChain = remember(targetUri, targetPx) {
                ImageSizing.getFallbackChain(targetUri, targetPx)
            }
            var candidateIndex by remember(targetUri, targetPx) { mutableStateOf(0) }
            val activeUrl = candidateChain.getOrNull(candidateIndex) ?: targetUri

            val effectiveTag = debugTag ?: when {
                targetPx >= ImageSizing.PIXELS_NOW_PLAYING -> "Now Playing cover"
                targetPx == ImageSizing.PIXELS_ARTIST_HEADER || targetPx == ImageSizing.PIXELS_ARTIST_PHOTO -> "Artist photo"
                else -> null
            }

            val context = LocalContext.current
            val isFullSize = targetPx >= ImageSizing.PIXELS_NOW_PLAYING
            val cacheKey = remember(activeUrl, isFullSize) {
                val coverSize = if (isFullSize) CoverSize.FULL else CoverSize.THUMBNAIL
                ImageSizing.coverCacheKey(targetUri, coverSize) ?: activeUrl
            }
            val thumbKey = remember(targetUri) {
                ImageSizing.coverCacheKey(targetUri, CoverSize.THUMBNAIL)
            }

            val imageRequest = remember(activeUrl, cacheKey, targetPx) {
                ImageRequest.Builder(context)
                    .data(activeUrl)
                    .crossfade(150)
                    .memoryCacheKey(cacheKey)
                    .diskCacheKey(cacheKey)
                    .memoryCachePolicy(coil.request.CachePolicy.ENABLED)
                    .precision(Precision.EXACT)
                    .scale(Scale.FILL)
                    .transformations(ImageSizing.SquareCoverTransformation)
                    .apply {
                        if (targetPx > 0) {
                            size(targetPx, targetPx)
                        }
                        if (isFullSize && !thumbKey.isNullOrBlank()) {
                            // Instant bitmap hit from mini player / thumbnail cache when expanding
                            placeholderMemoryCacheKey(thumbKey)
                        }
                        if (effectiveTag != null) {
                            listener(
                                onSuccess = { _, result ->
                                    val w = result.drawable.intrinsicWidth
                                    val h = result.drawable.intrinsicHeight
                                    val cache = when (result.dataSource) {
                                        coil.decode.DataSource.MEMORY -> "memory hit"
                                        coil.decode.DataSource.DISK -> "disk hit"
                                        coil.decode.DataSource.NETWORK -> "network miss"
                                        else -> result.dataSource.name.lowercase()
                                    }
                                    AppLog.i(
                                        "IMGDBG",
                                        "[$effectiveTag] stored='$targetUri' sized='$activeUrl' reqPx=$targetPx decoded=${w}x${h} cache=$cache"
                                    )
                                },
                                onError = { _, result ->
                                    AppLog.w(
                                        "IMGDBG",
                                        "[$effectiveTag] FAILED stored='$targetUri' sized='$activeUrl' reqPx=$targetPx error=${result.throwable.message}"
                                    )
                                }
                            )
                        }
                    }
                    .build()
            }

            val painter = rememberAsyncImagePainter(
                model = imageRequest
            )

            // Hold last ready cover until the new song's bitmap decodes to prevent black flashes or ghost stacks
            var presentedArtwork by remember(if (keepPreviousWhileLoading) Unit else (songKey ?: targetUri)) {
                mutableStateOf<Pair<String, Painter>?>(null)
            }
            val painterState = painter.state

            when (painterState) {
                is AsyncImagePainter.State.Success -> {
                    val ready = painterState.painter
                    if (presentedArtwork?.first != activeUrl || presentedArtwork?.second !== ready) {
                        presentedArtwork = activeUrl to ready
                    }
                }
                is AsyncImagePainter.State.Error -> {
                    if (candidateIndex + 1 < candidateChain.size) {
                        LaunchedEffect(candidateIndex, activeUrl) {
                            candidateIndex++
                        }
                    } else if (!keepPreviousWhileLoading) {
                        presentedArtwork = null
                    }
                }
                else -> {}
            }

            Crossfade(
                targetState = presentedArtwork,
                animationSpec = tween(durationMillis = 200),
                label = "cover_crossfade"
            ) { artworkPair ->
                if (artworkPair != null) {
                    Image(
                        painter = artworkPair.second,
                        contentDescription = contentDescription,
                        contentScale = ContentScale.Crop,
                        alignment = alignment,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    PlaceholderArtwork(
                        seed = seed,
                        modifier = Modifier.fillMaxSize(),
                        shape = shape,
                        fontSize = fontSize
                    )
                }
            }
        } else {
            PlaceholderArtwork(
                seed = seed,
                modifier = Modifier.fillMaxSize(),
                shape = shape,
                fontSize = fontSize
            )
        }
    }
}
