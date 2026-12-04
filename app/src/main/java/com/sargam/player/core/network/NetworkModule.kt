package com.sargam.player.core.network

import android.content.Context
import com.sargam.player.core.logging.AppLog
import com.sargam.player.data.remote.api.DeezerApi
import com.sargam.player.data.remote.api.ItunesApi
import com.sargam.player.data.remote.api.LastFmApi
import com.sargam.player.data.remote.api.LrcLibApi
import com.sargam.player.data.remote.api.MusicBrainzApi
import com.sargam.player.data.remote.api.TheAudioDbApi
import com.sargam.player.data.remote.api.WikipediaApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        @ApplicationContext context: Context,
        youTubeAuthInterceptor: YouTubeAuthInterceptor
    ): OkHttpClient {
        val cacheDir = File(context.cacheDir, "http_cache")
        val cacheSize = 10L * 1024L * 1024L // 10 MB

        return OkHttpClient.Builder()
            .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
            .cache(Cache(cacheDir, cacheSize))
            .addInterceptor(UserAgentInterceptor())
            .addInterceptor(RateLimitInterceptor())
            .addInterceptor(youTubeAuthInterceptor)
            .addInterceptor { chain ->
                val request = chain.request()
                val isDeezer = request.url.host.contains("deezer.com")
                try {
                    val response = chain.proceed(request)
                    if (isDeezer && !response.isSuccessful) {
                        AppLog.logDeezerFailure(request.url.encodedPath, response.code, null)
                    }
                    response
                } catch (e: Exception) {
                    if (isDeezer) {
                        AppLog.logDeezerFailure(request.url.encodedPath, null, e)
                    }
                    throw e
                }
            }
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private fun createRetrofit(baseUrl: String, okHttpClient: OkHttpClient, json: Json): Retrofit {
        val contentType = "application/json".toMediaType()
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideDeezerApi(okHttpClient: OkHttpClient, json: Json): DeezerApi =
        createRetrofit("https://api.deezer.com/", okHttpClient, json).create(DeezerApi::class.java)

    @Provides
    @Singleton
    fun provideItunesApi(okHttpClient: OkHttpClient, json: Json): ItunesApi =
        createRetrofit("https://itunes.apple.com/", okHttpClient, json).create(ItunesApi::class.java)

    @Provides
    @Singleton
    fun provideMusicBrainzApi(okHttpClient: OkHttpClient, json: Json): MusicBrainzApi =
        createRetrofit("https://musicbrainz.org/", okHttpClient, json).create(MusicBrainzApi::class.java)

    @Provides
    @Singleton
    fun provideWikipediaApi(okHttpClient: OkHttpClient, json: Json): WikipediaApi =
        createRetrofit("https://en.wikipedia.org/", okHttpClient, json).create(WikipediaApi::class.java)

    @Provides
    @Singleton
    fun provideLastFmApi(okHttpClient: OkHttpClient, json: Json): LastFmApi =
        createRetrofit("https://ws.audioscrobbler.com/", okHttpClient, json).create(LastFmApi::class.java)

    @Provides
    @Singleton
    fun provideTheAudioDbApi(okHttpClient: OkHttpClient, json: Json): TheAudioDbApi =
        createRetrofit("https://theaudiodb.com/", okHttpClient, json).create(TheAudioDbApi::class.java)

    @Provides
    @Singleton
    fun provideLrcLibApi(okHttpClient: OkHttpClient, json: Json): LrcLibApi =
        createRetrofit("https://lrclib.net/", okHttpClient, json).create(LrcLibApi::class.java)
}
