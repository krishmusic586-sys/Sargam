package com.sargam.player.player.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.core.content.ContextCompat

/**
 * BecomingNoisyReceiver pauses audio playback when an audio output becomes "noisy",
 * such as when wired headphones are unplugged or Bluetooth audio disconnects.
 */
class BecomingNoisyReceiver(
    private val context: Context,
    private val onAudioBecomingNoisy: () -> Unit
) : BroadcastReceiver() {

    private var isRegistered = false

    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
            onAudioBecomingNoisy()
        }
    }

    fun register() {
        if (!isRegistered) {
            ContextCompat.registerReceiver(
                context,
                this,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            isRegistered = true
        }
    }

    fun unregister() {
        if (isRegistered) {
            try {
                context.unregisterReceiver(this)
            } catch (_: IllegalArgumentException) {
                // Ignore if already unregistered
            }
            isRegistered = false
        }
    }
}
