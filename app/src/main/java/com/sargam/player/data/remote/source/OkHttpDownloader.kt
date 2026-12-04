package com.sargam.player.data.remote.source

import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response

/**
 * Concrete OkHttp implementation of NewPipeExtractor's [Downloader].
 */
class OkHttpDownloader(private val client: OkHttpClient) : Downloader() {

    override fun execute(request: Request): Response {
        val httpMethod = request.httpMethod()
        val url = request.url()
        val headers = request.headers()
        val dataToSend = request.dataToSend()

        val reqBuilder = okhttp3.Request.Builder().url(url)
        headers?.forEach { (key, values) ->
            values.forEach { reqBuilder.addHeader(key, it) }
        }

        // Ensure a modern browser User-Agent if not set by NewPipeExtractor
        val hasUserAgent = headers?.keys?.any { it.equals("User-Agent", ignoreCase = true) } == true
        if (!hasUserAgent) {
            reqBuilder.header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
            )
        }

        val body = dataToSend?.toRequestBody()
        when (httpMethod.uppercase()) {
            "GET" -> reqBuilder.get()
            "HEAD" -> reqBuilder.head()
            "POST" -> reqBuilder.post(body ?: ByteArray(0).toRequestBody())
            else -> reqBuilder.method(httpMethod, body)
        }

        val call = client.newCall(reqBuilder.build())
        return call.execute().use { okResponse ->
            val responseBody = okResponse.body?.string() ?: ""

            Response(
                okResponse.code,
                okResponse.message,
                okResponse.headers.toMultimap(),
                responseBody,
                okResponse.request.url.toString()
            )
        }
    }
}
