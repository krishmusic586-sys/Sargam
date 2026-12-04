package com.sargam.player.core.designsystem.glass

import android.app.ActivityManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sargam.player.core.logging.AppLog
import com.sargam.player.core.logging.JankMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * GlassPerformanceGuard monitors and controls liquid glass rendering (R3-1 / R3-2).
 *
 * Requirements:
 * 1. Freeze the glass while moving:
 *    - While player sheet is being dragged or animating (progress between 0 and 1)
 *    - While Home/Library lists are scrolling or flinging
 *    -> Draw glass layers cheaply: solid translucent fill (background colour at ~80% alpha, 1dp white-12% border)
 *       instead of a live blur or shader.
 *    - When motion has settled for 150 ms, fade (120 ms) back to the real glass.
 * 2. Low-RAM devices (isLowRamDevice or memoryClass <= 128) default glass OFF (plain translucent fills).
 * 3. JankStats integration: Log "slow frames: n / total" with tag "SargamJank" when a slide or scroll ends.
 */
object GlassPerformanceGuard {
    private const val TAG = "GLASS"
    private const val SAMPLE_LIMIT = 60
    private const val JANK_THRESHOLD_NS = 32_000_000L // 32 ms (~30 fps cutoff)
    private const val JANK_MAX_ALLOWED = 15 // > 25% janky frames triggers fallback

    var fallbackTriggered by mutableStateOf(false)
        private set

    // Tracks active motion sources ("PlayerSlide", "HomeScroll", "LibraryScroll")
    private val activeMotions = ConcurrentHashMap<String, Boolean>()

    var isMotionActive by mutableStateOf(false)
        private set

    var isGlassFrozen by mutableStateOf(false)
        private set

    private var settleJob: Job? = null
    private val guardScope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())

    private var sampleCount = 0
    private var jankyCount = 0
    private var isCompleted = false

    fun shouldFallback(): Boolean = fallbackTriggered

    fun isLowRamDevice(context: Context): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        return am.isLowRamDevice || am.memoryClass <= 128
    }

    /**
     * Reports active motion (drag, fling, or scroll) from a UI component (R3-1).
     */
    fun setMotion(source: String, moving: Boolean) {
        if (moving) {
            val wasEmpty = activeMotions.isEmpty()
            activeMotions[source] = true
            isMotionActive = true
            settleJob?.cancel()
            settleJob = null
            isGlassFrozen = true

            if (wasEmpty) {
                JankMonitor.startTracking(source)
            }
        } else {
            activeMotions.remove(source)
            JankMonitor.stopTracking(source)

            if (activeMotions.isEmpty()) {
                isMotionActive = false
                // Motion has stopped: wait 150 ms before unfreezing glass
                settleJob?.cancel()
                settleJob = guardScope.launch {
                    delay(150)
                    isGlassFrozen = false
                }
            }
        }
    }

    @Synchronized
    fun recordFrame(frameDurationNs: Long) {
        if (isCompleted || fallbackTriggered) return
        sampleCount++
        if (frameDurationNs > JANK_THRESHOLD_NS) {
            jankyCount++
        }
        if (sampleCount >= SAMPLE_LIMIT) {
            isCompleted = true
            if (jankyCount > JANK_MAX_ALLOWED) {
                fallbackTriggered = true
                AppLog.w(TAG, "Glass dynamic blur triggered fallback guard: $jankyCount/$SAMPLE_LIMIT janky frames during scroll. Switching to obsidian fallback.")
            } else {
                AppLog.i(TAG, "Glass dynamic blur verified smooth: $jankyCount/$SAMPLE_LIMIT janky frames.")
            }
        }
    }

    fun reset() {
        sampleCount = 0
        jankyCount = 0
        isCompleted = false
        fallbackTriggered = false
        activeMotions.clear()
        isMotionActive = false
        isGlassFrozen = false
        settleJob?.cancel()
        settleJob = null
    }
}
