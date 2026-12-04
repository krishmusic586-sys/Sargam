package com.sargam.player

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.rememberNavController
import com.sargam.player.core.designsystem.SargamAccentWhite
import com.sargam.player.core.designsystem.SargamTextSecondary
import com.sargam.player.core.designsystem.SargamTheme
import com.sargam.player.core.logging.AppLog
import com.sargam.player.data.local.database.dao.ArtistMetadataDao
import com.sargam.player.data.local.database.dao.FollowedArtistDao
import com.sargam.player.data.repository.FollowedArtistRepository
import com.sargam.player.domain.repository.SettingsRepository
import com.sargam.player.domain.source.MusicSource
import com.sargam.player.ui.navigation.SargamNavHost
import com.sargam.player.ui.splash.SplashScreen
import com.sargam.player.ui.onboarding.DEFAULT_SUGGESTED_ARTIST_NAMES
import com.sargam.player.ui.onboarding.OnboardingArtistPreloader
import com.sargam.player.ui.onboarding.OnboardingFlow
import com.sargam.player.ui.onboarding.OnboardingScreen
import com.sargam.player.ui.onboarding.OnboardingStep
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import java.util.Locale
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * MainActivity is the single Activity hosting Sargam's Compose UI.
 * Connects reactive DataStore settings for Theme (System / Light / Dark) and Accent Color.
 * Also monitors previous session crashes and displays the one-time log sharing prompt.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var musicSource: MusicSource

    @Inject
    lateinit var artistMetadataDao: ArtistMetadataDao

    @Inject
    lateinit var followedArtistDao: FollowedArtistDao

    @Inject
    lateinit var followedArtistRepository: FollowedArtistRepository

    @Inject
    lateinit var onboardingArtistPreloader: OnboardingArtistPreloader

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        enableEdgeToEdge()
        com.sargam.player.core.logging.JankMonitor.init(this)
        onboardingArtistPreloader.preload(DEFAULT_SUGGESTED_ARTIST_NAMES)

        setContent {
            val systemDark = isSystemInDarkTheme()
            val themePreference by settingsRepository.selectedTheme.collectAsState(initial = "Dark")
            val isDark = when (themePreference) {
                "Light" -> false
                "Dark" -> true
                else -> systemDark
            }
            val accentHex by settingsRepository.accentColorHex.collectAsState(initial = "#FFFFFF")
            val accentColor = remember(accentHex) {
                try {
                    Color(android.graphics.Color.parseColor(accentHex))
                } catch (_: Exception) {
                    SargamAccentWhite
                }
            }

            val crashLastText = remember { AppLog.getCrashLastText(this@MainActivity) }
            var showCrashDialog by remember { mutableStateOf(AppLog.hasCrashOccurred(this@MainActivity) || !crashLastText.isNullOrBlank()) }
            val onboardingCompleted by settingsRepository.onboardingCompleted.collectAsState(initial = null)
            val reduceAnimation by settingsRepository.reduceAnimation.collectAsState(initial = false)
            var showSplash by remember { mutableStateOf(!hasShownColdStartSplash) }
            val scope = rememberCoroutineScope()

            val appLanguage by settingsRepository.appLanguage.collectAsState(initial = "System")
            val targetLocale = when (appLanguage.lowercase()) {
                "hindi", "hi" -> Locale("hi")
                "english", "en" -> Locale("en")
                else -> null
            }
            val currentConfig = LocalConfiguration.current
            val updatedConfig = remember(targetLocale, currentConfig) {
                if (targetLocale != null) {
                    Configuration(currentConfig).apply {
                        setLocale(targetLocale)
                    }
                } else {
                    currentConfig
                }
            }

            CompositionLocalProvider(LocalConfiguration provides updatedConfig) {
                SargamTheme(darkTheme = isDark, accentColor = accentColor) {
                    Crossfade(
                        targetState = showSplash,
                        animationSpec = tween(300),
                        label = "SplashToHomeTransition"
                    ) { isShowingSplash ->
                        if (isShowingSplash) {
                            SplashScreen(
                                reduceAnimations = reduceAnimation,
                                onFinish = {
                                    hasShownColdStartSplash = true
                                    showSplash = false
                                }
                            )
                        } else {
                            if (onboardingCompleted == false) {
                                var onboardingStep by rememberSaveable { mutableStateOf(OnboardingStep.NAME) }
                                var showOnboardingSignIn by rememberSaveable { mutableStateOf(false) }

                                Box(modifier = Modifier.fillMaxSize()) {
                                    OnboardingScreen(
                                        musicSource = musicSource,
                                        artistMetadataDao = artistMetadataDao,
                                        currentStep = onboardingStep,
                                        onStepChange = { onboardingStep = it },
                                        onSignInWithGoogleClick = { showOnboardingSignIn = true },
                                        onComplete = { name, languages, artists ->
                                            scope.launch {
                                                if (name.isNotBlank()) {
                                                    settingsRepository.setProfileName(name)
                                                }
                                                settingsRepository.setSelectedLanguages(languages)
                                                settingsRepository.setOnboardedArtists(artists)
                                                if (artists.isNotEmpty()) {
                                                    followedArtistRepository.followArtistsFromPicker(artists)
                                                }
                                                settingsRepository.setOnboardingCompleted(true)
                                            }
                                        }
                                    )

                                    if (showOnboardingSignIn) {
                                        com.sargam.player.ui.auth.YouTubeSignInScreen(
                                            onDismiss = {
                                                showOnboardingSignIn = false
                                                onboardingStep = OnboardingFlow.stepAfterSignInBack()
                                            },
                                            onSignInSuccess = {
                                                showOnboardingSignIn = false
                                                onboardingStep = OnboardingFlow.nextAfterSignIn()
                                            }
                                        )
                                    }
                                }
                            } else if (onboardingCompleted == true) {
                                val navController = rememberNavController()
                                SargamNavHost(navController = navController)
                            }
                        }
                    }

                if (showCrashDialog) {
                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val snippet = remember(crashLastText) {
                        crashLastText?.lines()?.take(6)?.joinToString("\n")
                            ?: "A crash occurred during your previous session."
                    }

                    AlertDialog(
                        onDismissRequest = {
                            AppLog.clearCrashLast(this@MainActivity)
                            showCrashDialog = false
                        },
                        title = {
                            Text("Sargam crashed last time", color = Color.White, fontWeight = FontWeight.Bold)
                        },
                        text = {
                            Column {
                                Text(
                                    "A crash occurred during your previous session. You can copy the crash log or share it to resolve the issue.",
                                    color = SargamTextSecondary,
                                    fontSize = 14.sp
                                )
                                if (!crashLastText.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = snippet,
                                        color = Color(0xFFFF8A80),
                                        fontSize = 11.sp,
                                        maxLines = 5
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            Row {
                                TextButton(
                                    onClick = {
                                        val fullLog = crashLastText ?: "No crash log found"
                                        val clip = ClipData.newPlainText("Sargam Crash Log", fullLog)
                                        clipboard?.setPrimaryClip(clip)
                                        AppLog.clearCrashLast(this@MainActivity)
                                        showCrashDialog = false
                                    }
                                ) {
                                    Text("Copy log", color = Color(0xFF64B5F6), fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        AppLog.clearCrashLast(this@MainActivity)
                                        showCrashDialog = false
                                        AppLog.shareCrashLog(this@MainActivity)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                                ) {
                                    Text("Open crash log", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    AppLog.clearCrashLast(this@MainActivity)
                                    showCrashDialog = false
                                }
                            ) {
                                Text("Dismiss", color = Color.White)
                            }
                        },
                        containerColor = Color(0xFF1E1E24)
                    )
                }
            }
        }
    }
    }

    companion object {
        private var hasShownColdStartSplash = false
    }
}
