package com.sargam.player.core.network

import okhttp3.Interceptor
import okhttp3.Response
import java.util.concurrent.TimeUnit

/**
 * RateLimitInterceptor ensures rate-limited endpoints (such as MusicBrainz)
 * are not queried more frequently than 1 request per second, respecting their API terms of service.
 */
class RateLimitInterceptor(
    private val hostRegex: Regex = Regex(".*musicbrainz\\.org.*"),
    private val minIntervalMs: Long = 1000L
) : Interceptor {

    private var lastRequestTimestamp = 0L
    private val lock = Any()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val host = request.url.host

        if (hostRegex.matches(host)) {
            synchronized(lock) {
                val now = System.currentTimeMillis()
                val elapsed = now - lastRequestTimestamp
                if (elapsed < minIntervalMs) {
                    val sleepMs = minIntervalMs - elapsed
                    try {
                        TimeUnit.MILLISECONDS.sleep(sleepMs)
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                    }
                }
                lastRequestTimestamp = System.currentTimeMillis()
            }
        }

        return chain.proceed(request)
    }
}
