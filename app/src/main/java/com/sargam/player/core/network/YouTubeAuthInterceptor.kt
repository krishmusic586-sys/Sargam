package com.sargam.player.core.network

import com.sargam.player.core.logging.AppLog
import com.sargam.player.data.local.auth.SecureAuthStorage
import com.sargam.player.data.repository.YouTubeAuthRepository
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * YouTubeAuthInterceptor automatically injects YouTube Music authentication headers
 * (Cookie, SAPISIDHASH Authorization, Origin, X-Origin, X-Goog-AuthUser, visitorData)
 * into all requests directed to music.youtube.com when credentials exist in SecureAuthStorage.
 *
 * When signed out, requests proceed unmodified.
 * On HTTP 401 or 403, triggers onAuthFailure to silently transition state to signed-out.
 */
@Singleton
class YouTubeAuthInterceptor @Inject constructor(
    private val secureAuthStorage: SecureAuthStorage
) : Interceptor {

    private var onAuthFailureCallback: (() -> Unit)? = null

    fun setOnAuthFailureCallback(callback: () -> Unit) {
        this.onAuthFailureCallback = callback
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val url = originalRequest.url

        if (url.host == "music.youtube.com" && secureAuthStorage.hasCredentials()) {
            val cookies = secureAuthStorage.getCookies()
            val sapisid = secureAuthStorage.getSapisid()

            if (!cookies.isNullOrBlank() && !sapisid.isNullOrBlank()) {
                val authHeader = YouTubeAuthRepository.generateSapisidHash(sapisid)
                val newRequestBuilder = originalRequest.newBuilder()
                    .header("Cookie", cookies)
                    .header("Authorization", authHeader)
                    .header("X-Origin", YouTubeAuthRepository.YOUTUBE_ORIGIN)
                    .header("Origin", YouTubeAuthRepository.YOUTUBE_ORIGIN)
                    .header("X-Goog-AuthUser", "0")

                val visitorData = YouTubeAuthRepository.extractCookieValue(cookies, "VISITOR_INFO1_LIVE")
                if (!visitorData.isNullOrBlank()) {
                    newRequestBuilder.header("X-Goog-Visitor-Id", visitorData)
                }

                val response = chain.proceed(newRequestBuilder.build())

                if (response.code == 401 || response.code == 403) {
                    AppLog.w("YouTubeAuth", "Received HTTP ${response.code} from music.youtube.com, triggering silent logout")
                    onAuthFailureCallback?.invoke()
                }

                return response
            }
        }

        return chain.proceed(originalRequest)
    }
}
