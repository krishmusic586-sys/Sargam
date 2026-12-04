package com.sargam.player.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamCacheTest {

    data class TestCachedStream(
        val url: String,
        val expiresAtMs: Long,
        val timestamp: Long = System.currentTimeMillis()
    ) {
        fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs >= expiresAtMs
    }

    private fun parseExpiryMs(url: String, nowMs: Long = System.currentTimeMillis()): Long {
        val expireSec = Regex("[?&]expire=(\\d+)").find(url)?.groupValues?.get(1)?.toLongOrNull()
        return if (expireSec != null) {
            (expireSec * 1000L) - 5 * 60 * 1000L
        } else {
            nowMs + 5 * 60 * 60 * 1000L
        }
    }

    @Test
    fun streamCache_withExplicitUrlExpireParameter_respectsSafetyMargin() {
        val expireSec = 1735000000L
        val url = "https://rr1---sn-4g5edn6r.googlevideo.com/videoplayback?expire=$expireSec&ei=xyz"
        val nowMs = 1734980000000L // 20,000 seconds before expiry

        val expiresAtMs = parseExpiryMs(url, nowMs)
        val expectedExpiresAtMs = (expireSec * 1000L) - 5 * 60 * 1000L

        org.junit.Assert.assertEquals(expectedExpiresAtMs, expiresAtMs)

        val cachedStream = TestCachedStream(url, expiresAtMs)
        assertFalse(cachedStream.isExpired(nowMs))

        // Right at safety margin boundary
        assertTrue(cachedStream.isExpired(expectedExpiresAtMs))
        // After expire time
        assertTrue(cachedStream.isExpired(expireSec * 1000L))
    }

    @Test
    fun streamCache_withoutExpireParameter_defaultsTo5Hours() {
        val now = 10_000_000L
        val url = "https://example.com/audio/stream.m4a"

        val expiresAtMs = parseExpiryMs(url, now)
        val fiveHoursMs = 5 * 60 * 60 * 1000L

        org.junit.Assert.assertEquals(now + fiveHoursMs, expiresAtMs)

        val cachedStream = TestCachedStream(url, expiresAtMs, timestamp = now)
        // 4 hours later: still valid
        assertFalse(cachedStream.isExpired(now + 4 * 60 * 60 * 1000L))
        // 5 hours later: expired
        assertTrue(cachedStream.isExpired(now + fiveHoursMs + 1000L))
    }
}
