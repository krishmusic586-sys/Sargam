package com.sargam.player.core.logging

import android.app.Activity
import androidx.metrics.performance.JankStats
import com.sargam.player.BuildConfig

/**
 * JankMonitor tracks slow/janky frame performance during user interactions (R3-4).
 *
 * Requirements:
 * - Active in debug build only (BuildConfig.DEBUG). Zero overhead in release builds.
 * - Logs "slow frames: n / total" at the end of each player slide and each Home scroll.
 * - Log tag: "SargamJank".
 */
object JankMonitor {
    private const val TAG = "SargamJank"

    private var jankStats: JankStats? = null
    private var trackingSource: String? = null
    private var totalFrames = 0
    private var slowFrames = 0

    fun init(activity: Activity) {
        if (!BuildConfig.DEBUG) return
        try {
            jankStats = JankStats.createAndTrack(activity.window) { frameData ->
                if (trackingSource != null) {
                    totalFrames++
                    if (frameData.isJank) {
                        slowFrames++
                    }
                }
            }
        } catch (e: Throwable) {
            AppLog.w(TAG, "Failed to initialize JankStats: ${e.message}")
        }
    }

    fun startTracking(source: String) {
        if (!BuildConfig.DEBUG) return
        trackingSource = source
        totalFrames = 0
        slowFrames = 0
        jankStats?.isTrackingEnabled = true
    }

    fun stopTracking(source: String) {
        if (!BuildConfig.DEBUG) return
        if (trackingSource == source) {
            val total = totalFrames
            val slow = slowFrames
            trackingSource = null
            if (total > 0) {
                AppLog.d(TAG, "slow frames: $slow / $total ($source)")
            }
        }
    }
}
