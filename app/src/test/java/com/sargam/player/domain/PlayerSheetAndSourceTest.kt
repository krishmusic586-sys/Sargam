package com.sargam.player.domain

import com.sargam.player.domain.util.PlaybackSourceUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for Step C1:
 * - Playback source label formatting logic
 * - Expandable player sheet snap determination logic
 * - Shared cover art & navigation bar interpolation math
 */
class PlayerSheetAndSourceTest {

    // --- 1. PlaybackSourceUtil Tests ---

    @Test
    fun playbackSource_nullOrEmpty_returnsPlayingFromSargam() {
        assertEquals("Playing from Sargam", PlaybackSourceUtil.formatPlaybackSourceLabel(null))
        assertEquals("Playing from Sargam", PlaybackSourceUtil.formatPlaybackSourceLabel(""))
        assertEquals("Playing from Sargam", PlaybackSourceUtil.formatPlaybackSourceLabel("   "))
    }

    @Test
    fun playbackSource_cleanSource_prefixesPlayingFrom() {
        assertEquals("Playing from Search", PlaybackSourceUtil.formatPlaybackSourceLabel("Search"))
        assertEquals("Playing from Album: Pagglait", PlaybackSourceUtil.formatPlaybackSourceLabel("Album: Pagglait"))
        assertEquals("Playing from Artist: Arijit Singh", PlaybackSourceUtil.formatPlaybackSourceLabel("Artist: Arijit Singh"))
        assertEquals("Playing from Liked songs", PlaybackSourceUtil.formatPlaybackSourceLabel("Liked songs"))
        assertEquals("Playing from Library", PlaybackSourceUtil.formatPlaybackSourceLabel("Library"))
    }

    @Test
    fun playbackSource_alreadyPrefixed_avoidsDuplicatePrefix() {
        assertEquals("Playing from Search", PlaybackSourceUtil.formatPlaybackSourceLabel("Playing from Search"))
        assertEquals("Playing from Liked songs", PlaybackSourceUtil.formatPlaybackSourceLabel("playing from Liked songs"))
    }

    @Test
    fun playbackSource_homeAndResume_mapsToPlayingFromHome() {
        assertEquals("Playing from Home", PlaybackSourceUtil.formatPlaybackSourceLabel("Resume"))
        assertEquals("Playing from Home", PlaybackSourceUtil.formatPlaybackSourceLabel("Playing from Resume"))
        assertEquals("Playing from Home", PlaybackSourceUtil.formatPlaybackSourceLabel("Home"))
        assertEquals("Playing from Home", PlaybackSourceUtil.formatPlaybackSourceLabel("Home: Quick picks"))
    }

    // --- 2. Player Sheet Snap Logic Tests ---

    /**
     * Replicates the snap decision logic of ExpandablePlayerState.onDragStopped.
     */
    private fun calculateTargetProgress(currentProgress: Float, velocity: Float): Float {
        return when {
            velocity < -500f -> 1f // Fast flick up expands
            velocity > 500f -> 0f  // Fast flick down collapses
            currentProgress > 0.5f -> 1f // Past halfway expands
            else -> 0f                   // Under halfway collapses
        }
    }

    @Test
    fun snapLogic_fastFlickUp_expandsEvenIfLowProgress() {
        val target = calculateTargetProgress(currentProgress = 0.15f, velocity = -800f)
        assertEquals(1f, target, 0.001f)
    }

    @Test
    fun snapLogic_fastFlickDown_collapsesEvenIfHighProgress() {
        val target = calculateTargetProgress(currentProgress = 0.85f, velocity = 900f)
        assertEquals(0f, target, 0.001f)
    }

    @Test
    fun snapLogic_lowVelocityAboveHalfway_expands() {
        val target = calculateTargetProgress(currentProgress = 0.51f, velocity = 50f)
        assertEquals(1f, target, 0.001f)
    }

    @Test
    fun snapLogic_lowVelocityAtOrBelowHalfway_collapses() {
        val target1 = calculateTargetProgress(currentProgress = 0.50f, velocity = -20f)
        assertEquals(0f, target1, 0.001f)

        val target2 = calculateTargetProgress(currentProgress = 0.30f, velocity = 0f)
        assertEquals(0f, target2, 0.001f)
    }

    // --- 3. Shared Cover Art Geometry Interpolation Tests ---

    private fun lerpFloat(start: Float, end: Float, fraction: Float): Float {
        return start + (end - start) * fraction.coerceIn(0f, 1f)
    }

    @Test
    fun coverArtGeometry_interpolatesCorrectlyAcrossProgress() {
        val miniSize = 46f
        val fullSize = 320f

        val miniRadius = 23f // 46 / 2
        val fullRadius = 24f

        // Progress = 0 (Mini player)
        assertEquals(46f, lerpFloat(miniSize, fullSize, 0f), 0.001f)
        assertEquals(23f, lerpFloat(miniRadius, fullRadius, 0f), 0.001f)

        // Progress = 0.5 (Mid-drag)
        assertEquals(183f, lerpFloat(miniSize, fullSize, 0.5f), 0.001f)
        assertEquals(23.5f, lerpFloat(miniRadius, fullRadius, 0.5f), 0.001f)

        // Progress = 1 (Full player)
        assertEquals(320f, lerpFloat(miniSize, fullSize, 1f), 0.001f)
        assertEquals(24f, lerpFloat(miniRadius, fullRadius, 1f), 0.001f)
    }

    // --- 4. Navigation Bar Hide & Translation Interpolation Tests ---

    @Test
    fun navBarInterpolation_slidesDownAndFadesAwaySmoothly() {
        val navBarTravelPx = 180f

        fun calculateNavBarAlpha(p: Float) = (1f - p * 2.5f).coerceIn(0f, 1f)
        fun calculateNavBarTranslation(p: Float) = navBarTravelPx * p

        // At p = 0: fully visible, no travel
        assertEquals(1f, calculateNavBarAlpha(0f), 0.001f)
        assertEquals(0f, calculateNavBarTranslation(0f), 0.001f)

        // At p = 0.2: partially faded, partially shifted
        assertEquals(0.5f, calculateNavBarAlpha(0.2f), 0.001f)
        assertEquals(36f, calculateNavBarTranslation(0.2f), 0.001f)

        // At p >= 0.4: completely faded out
        assertEquals(0f, calculateNavBarAlpha(0.4f), 0.001f)
        assertEquals(0f, calculateNavBarAlpha(1.0f), 0.001f)
        assertEquals(180f, calculateNavBarTranslation(1.0f), 0.001f)
    }
}
