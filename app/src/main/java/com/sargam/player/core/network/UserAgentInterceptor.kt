package com.sargam.player.core.network

import com.sargam.player.BuildConfig
import okhttp3.Interceptor
import okhttp3.Response

/**
 * UserAgentInterceptor adds a compliant User-Agent header to all outbound network requests.
 * MusicBrainz explicitly requires: "User-Agent: AppName/Version ( contact-email-or-url )".
 *
 * Contact information is loaded dynamically from BuildConfig.MUSICBRAINZ_CONTACT
 * (sourced from local.properties) to prevent committing personal contact details.
 */
class UserAgentInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val host = request.url.host
        val originalUserAgent = request.header("User-Agent")

        val newRequest = if (host.contains("musicbrainz.org")) {
            val contact = BuildConfig.MUSICBRAINZ_CONTACT.trim().ifBlank { "anonymous" }
            request.newBuilder()
                .header("User-Agent", "Sargam/1.0 ($contact)")
                .build()
        } else if (originalUserAgent.isNullOrBlank()) {
            request.newBuilder()
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
                .build()
        } else {
            request
        }
        return chain.proceed(newRequest)
    }
}
