package com.sargam.player.auth

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sargam.player.core.network.YouTubeAuthInterceptor
import com.sargam.player.data.local.auth.SecureAuthStorage
import com.sargam.player.data.local.database.SargamDatabase
import com.sargam.player.data.local.database.entity.HomeFeedEntity
import com.sargam.player.data.repository.HomeRepositoryImpl
import com.sargam.player.data.repository.YouTubeAuthRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

/**
 * Step S3 evidence test:
 * Verifies that signing out (and 401/403 silent auth failure) clears the cached
 * account Home snapshot from Room while keeping signed-out sections intact.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class AccountHomeSignOutCacheTest {

    private lateinit var context: Context
    private lateinit var db: SargamDatabase
    private lateinit var tempDir: File
    private lateinit var fakePrefs: FakeInMemorySharedPreferences
    private lateinit var secureAuthStorage: SecureAuthStorage
    private lateinit var fakeSettingsRepository: FakeSettingsRepository
    private lateinit var authRepository: YouTubeAuthRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SargamDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tempDir = Files.createTempDirectory("sargam_s3_signout_test").toFile()
        fakePrefs = FakeInMemorySharedPreferences()
        secureAuthStorage = SecureAuthStorage(
            context = null,
            customPrefs = fakePrefs,
            customFilesDir = tempDir
        )
        fakeSettingsRepository = FakeSettingsRepository()
        val interceptor = YouTubeAuthInterceptor(secureAuthStorage)
        authRepository = YouTubeAuthRepository(
            secureAuthStorage = secureAuthStorage,
            settingsRepository = fakeSettingsRepository,
            okHttpClient = OkHttpClient(),
            youTubeAuthInterceptor = interceptor,
            homeFeedDao = db.homeFeedDao()
        )
    }

    @After
    fun tearDown() {
        db.close()
        tempDir.deleteRecursively()
    }

    @Test
    fun signOut_clearsCachedAccountHomeFromRoom_keepsFallbackCache() = runBlocking {
        // Seed signed-in session + Room caches (account Home + signed-out fallback)
        secureAuthStorage.saveCredentials("SAPISID=test_sapisid", "test_sapisid")
        fakeSettingsRepository.setGoogleSignedIn(true)

        db.homeFeedDao().saveSection(
            HomeFeedEntity(
                sectionKey = HomeRepositoryImpl.ACCOUNT_HOME_CACHE_KEY,
                itemsJson = """{"quickPicks":[],"listenAgain":[]}"""
            )
        )
        db.homeFeedDao().saveSection(
            HomeFeedEntity(
                sectionKey = "QUICK_PICKS",
                itemsJson = """{"type":"Songs","songs":[]}"""
            )
        )

        assertNotNull(db.homeFeedDao().getSection(HomeRepositoryImpl.ACCOUNT_HOME_CACHE_KEY))
        assertNotNull(db.homeFeedDao().getSection("QUICK_PICKS"))

        // Sign out
        authRepository.signOut()

        // Account cache must be wiped, signed-out fallback untouched, session cleared
        assertNull(db.homeFeedDao().getSection(HomeRepositoryImpl.ACCOUNT_HOME_CACHE_KEY))
        assertNotNull(db.homeFeedDao().getSection("QUICK_PICKS"))
        assertFalse(secureAuthStorage.hasCredentials())
        assertFalse(fakeSettingsRepository.isGoogleSignedIn.first())
    }

    @Test
    fun handleAuthFailure_clearsCachedAccountHomeFromRoomSilently() = runBlocking {
        secureAuthStorage.saveCredentials("SAPISID=expired_sapisid", "expired_sapisid")
        fakeSettingsRepository.setGoogleSignedIn(true)
        db.homeFeedDao().saveSection(
            HomeFeedEntity(
                sectionKey = HomeRepositoryImpl.ACCOUNT_HOME_CACHE_KEY,
                itemsJson = """{"quickPicks":[]}"""
            )
        )

        authRepository.handleAuthFailure()

        assertNull(db.homeFeedDao().getSection(HomeRepositoryImpl.ACCOUNT_HOME_CACHE_KEY))
        assertFalse(secureAuthStorage.hasCredentials())
        assertFalse(fakeSettingsRepository.isGoogleSignedIn.first())
        assertTrue(authRepository.isSessionExpired.value)
    }
}
