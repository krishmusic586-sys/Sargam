package com.sargam.player.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.sargam.player.data.local.database.dao.ArtistMetadataDao
import com.sargam.player.data.local.database.entity.ArtistMetadataEntity
import com.sargam.player.domain.source.MusicSource
import com.sargam.player.domain.source.OnlineArtist
import com.sargam.player.domain.util.ImageSizing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val ONBOARDING_LANGUAGES = listOf(
    "Hindi",
    "English",
    "Punjabi",
    "Bhojpuri",
    "Tamil",
    "Telugu",
    "Bengali",
    "Marathi",
    "Gujarati",
    "Kannada",
    "Malayalam",
    "Haryanvi"
)

val DEFAULT_SUGGESTED_ARTIST_NAMES = listOf(
    "Arijit Singh",
    "Shreya Ghoshal",
    "Pritam",
    "Atif Aslam",
    "Diljit Dosanjh",
    "Sidhu Moose Wala",
    "A. R. Rahman",
    "Anirudh Ravichander",
    "Taylor Swift",
    "The Weeknd"
)

enum class OnboardingStep {
    NAME,
    CONNECT_ACCOUNT,
    PREFERENCES
}

/**
 * Pure step transition rules for first-run onboarding so navigation order is deterministic:
 * NAME -> CONNECT_ACCOUNT -> (Sign in OR Not now) -> PREFERENCES (artist picker) -> Home.
 * Back from Sign in returns to CONNECT_ACCOUNT without losing entered profile data.
 */
object OnboardingFlow {
    fun nextAfterName(): OnboardingStep = OnboardingStep.CONNECT_ACCOUNT
    fun nextAfterSignIn(): OnboardingStep = OnboardingStep.PREFERENCES
    fun nextAfterNotNow(): OnboardingStep = OnboardingStep.PREFERENCES
    fun stepAfterSignInBack(): OnboardingStep = OnboardingStep.CONNECT_ACCOUNT
    fun previousStep(current: OnboardingStep): OnboardingStep = when (current) {
        OnboardingStep.PREFERENCES -> OnboardingStep.CONNECT_ACCOUNT
        OnboardingStep.CONNECT_ACCOUNT -> OnboardingStep.NAME
        OnboardingStep.NAME -> OnboardingStep.NAME
    }
}

/**
 * Official multi-colour Google "G" logo drawn with vector paths.
 */
@Composable
fun GoogleLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(20.dp)) {
        val w = size.width
        val scale = w / 24f

        // Blue path
        val bluePath = Path().apply {
            moveTo(23.745f * scale, 12.27f * scale)
            cubicTo(23.745f * scale, 11.57f * scale, 23.685f * scale, 10.87f * scale, 23.555f * scale, 10.2f * scale)
            lineTo(12f * scale, 10.2f * scale)
            lineTo(12f * scale, 14.71f * scale)
            lineTo(18.6f * scale, 14.71f * scale)
            cubicTo(18.31f * scale, 16.23f * scale, 17.46f * scale, 17.53f * scale, 16.2f * scale, 18.39f * scale)
            lineTo(16.2f * scale, 21.44f * scale)
            lineTo(20.08f * scale, 21.44f * scale)
            cubicTo(22.35f * scale, 19.35f * scale, 23.745f * scale, 16.27f * scale, 23.745f * scale, 12.27f * scale)
            close()
        }
        drawPath(bluePath, color = Color(0xFF4285F4))

        // Green path
        val greenPath = Path().apply {
            moveTo(12f * scale, 24f * scale)
            cubicTo(15.24f * scale, 24f * scale, 17.95f * scale, 22.92f * scale, 19.93f * scale, 21.09f * scale)
            lineTo(16.05f * scale, 18.04f * scale)
            cubicTo(14.97f * scale, 18.76f * scale, 13.6f * scale, 19.2f * scale, 12f * scale, 19.2f * scale)
            cubicTo(8.88f * scale, 19.2f * scale, 6.23f * scale, 17.1f * scale, 5.28f * scale, 14.27f * scale)
            lineTo(1.25f * scale, 14.27f * scale)
            lineTo(1.25f * scale, 17.42f * scale)
            cubicTo(3.26f * scale, 21.36f * scale, 7.33f * scale, 24f * scale, 12f * scale, 24f * scale)
            close()
        }
        drawPath(greenPath, color = Color(0xFF34A853))

        // Yellow path
        val yellowPath = Path().apply {
            moveTo(5.28f * scale, 14.28f * scale)
            cubicTo(5.03f * scale, 13.56f * scale, 4.9f * scale, 12.79f * scale, 4.9f * scale, 12f * scale)
            cubicTo(4.9f * scale, 11.21f * scale, 5.03f * scale, 10.44f * scale, 5.28f * scale, 9.72f * scale)
            lineTo(5.28f * scale, 6.57f * scale)
            lineTo(1.25f * scale, 6.57f * scale)
            cubicTo(0.45f * scale, 8.16f * scale, 0f, 9.94f * scale, 0f, 12f * scale)
            cubicTo(0f, 14.06f * scale, 0.45f * scale, 15.84f * scale, 1.25f * scale, 17.43f * scale)
            lineTo(5.28f * scale, 14.28f * scale)
            close()
        }
        drawPath(yellowPath, color = Color(0xFFFBBC05))

        // Red path
        val redPath = Path().apply {
            moveTo(12f * scale, 4.75f * scale)
            cubicTo(13.77f * scale, 4.75f * scale, 15.35f * scale, 5.36f * scale, 16.6f * scale, 6.55f * scale)
            lineTo(20.02f * scale, 3.13f * scale)
            cubicTo(17.95f * scale, 1.19f * scale, 15.24f * scale, 0f, 12f * scale, 0f)
            cubicTo(7.33f * scale, 0f, 3.26f * scale, 2.64f * scale, 1.25f * scale, 6.57f * scale)
            lineTo(5.28f * scale, 9.72f * scale)
            cubicTo(6.23f * scale, 6.89f * scale, 8.88f * scale, 4.75f * scale, 12f * scale, 4.75f * scale)
            close()
        }
        drawPath(redPath, color = Color(0xFFEA4335))
    }
}

/**
 * Full-screen background:
 * - Vertical gradient: #B8622A (top) -> #7C3418 (middle, 50%) -> #1E0D08 (bottom)
 * - Three soft colour glows drawn with Brush.radialGradient:
 *   1. Golden #D9A23A @ 50% opacity, centre 85% x / 29% y, radius 45% width
 *   2. Copper #C97A2A @ 40% opacity, centre 7% x / 54% y, radius 45% width
 *   3. Dark red-brown #8A3A1A @ 55% opacity, centre 65% x / 79% y, radius 45% width
 */
@Composable
fun OnboardingBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val w = size.width
                val h = size.height

                // Full-screen base vertical gradient
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color(0xFFB8622A),
                        0.5f to Color(0xFF7C3418),
                        1.0f to Color(0xFF1E0D08)
                    ),
                    size = size
                )

                // 1. Golden glow
                val goldCenter = Offset(w * 0.85f, h * 0.29f)
                val goldRadius = w * 0.45f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFD9A23A).copy(alpha = 0.50f),
                            Color(0xFFD9A23A).copy(alpha = 0.0f)
                        ),
                        center = goldCenter,
                        radius = goldRadius
                    ),
                    center = goldCenter,
                    radius = goldRadius
                )

                // 2. Copper glow
                val copperCenter = Offset(w * 0.07f, h * 0.54f)
                val copperRadius = w * 0.45f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFC97A2A).copy(alpha = 0.40f),
                            Color(0xFFC97A2A).copy(alpha = 0.0f)
                        ),
                        center = copperCenter,
                        radius = copperRadius
                    ),
                    center = copperCenter,
                    radius = copperRadius
                )

                // 3. Dark red-brown glow
                val brownCenter = Offset(w * 0.65f, h * 0.79f)
                val brownRadius = w * 0.45f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF8A3A1A).copy(alpha = 0.55f),
                            Color(0xFF8A3A1A).copy(alpha = 0.0f)
                        ),
                        center = brownCenter,
                        radius = brownRadius
                    ),
                    center = brownCenter,
                    radius = brownRadius
                )
            }
    ) {
        content()
    }
}

/**
 * Screen 1 — Name ("What should we call you?")
 */
@Composable
fun OnboardingNameContent(
    userName: String,
    onUserNameChange: (String) -> Unit,
    onContinue: () -> Unit,
    onSkip: () -> Unit,
    simulatedImePadding: Dp = 0.dp
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // Scrollable Top Content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 150.dp + simulatedImePadding)
        ) {
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sargam",
                    fontFamily = FontFamily.Serif,
                    fontSize = 41.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(60.dp))

            Text(
                text = "What should\nwe call you?",
                fontFamily = FontFamily.Serif,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                lineHeight = 40.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Choose a name for your profile",
                fontSize = 16.sp,
                color = Color.White.copy(alpha = 0.80f)
            )

            Spacer(modifier = Modifier.height(32.dp))

            BasicTextField(
                value = userName,
                onValueChange = onUserNameChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Normal
                ),
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                }),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(Color.White.copy(alpha = 0.16f))
                    .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(17.dp))
                    .padding(horizontal = 20.dp),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (userName.isEmpty()) {
                            Text(
                                text = "Your name",
                                color = Color.White.copy(alpha = 0.60f),
                                fontSize = 18.sp
                            )
                        }
                        innerTextField()
                    }
                }
            )

            Spacer(modifier = Modifier.height(24.dp))
        }

        // Pinned Bottom Action Buttons (moves up with IME / simulated padding)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = simulatedImePadding)
                .padding(horizontal = 24.dp)
                .padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                )
            ) {
                Text(
                    text = "Continue",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Skip",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.75f),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onSkip() }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

/**
 * Screen 2 — Connect Your Account
 */
@Composable
fun OnboardingConnectAccountContent(
    onBack: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onNotNow: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // Scrollable Top Content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 160.dp)
        ) {
            Spacer(modifier = Modifier.height(24.dp))
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.22f))
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(60.dp))

            Text(
                text = "Bring your own\nmusic along.",
                fontFamily = FontFamily.Serif,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                lineHeight = 40.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Sign in with YouTube Music to see your liked songs, playlists and daily mixes. You can do this later too.",
                fontSize = 16.sp,
                color = Color.White.copy(alpha = 0.85f),
                lineHeight = 22.sp
            )

            Spacer(modifier = Modifier.height(24.dp))
        }

        // Pinned Bottom Action Buttons
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = onSignInWithGoogle,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    GoogleLogo(modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Sign in with Google",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onNotNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Black.copy(alpha = 0.28f),
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = "Not now",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

/**
 * Screen 3 — Preferences (Languages & Artists)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingPreferencesContent(
    selectedLanguages: MutableList<String>,
    selectedArtists: MutableList<String>,
    suggestedArtists: List<OnlineArtist>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    artistSearchResults: List<OnlineArtist>,
    onSelectArtist: (OnlineArtist) -> Unit,
    onBack: () -> Unit,
    onComplete: () -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .padding(bottom = 100.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.22f))
                            .clickable { onBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Text(
                        text = "Sargam",
                        fontFamily = FontFamily.Serif,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.size(52.dp))
                }

                Spacer(modifier = Modifier.height(28.dp))

                Text(
                    text = "What music do you love?",
                    fontSize = 30.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    lineHeight = 36.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Choose languages to personalize your Home feed",
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.80f)
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Language Chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ONBOARDING_LANGUAGES.forEach { lang ->
                        val isSelected = selectedLanguages.contains(lang)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isSelected) Color.White else Color.White.copy(alpha = 0.16f))
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.30f),
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clickable {
                                    if (isSelected) {
                                        if (selectedLanguages.size > 1) {
                                            selectedLanguages.remove(lang)
                                        }
                                    } else {
                                        selectedLanguages.add(lang)
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = lang,
                                color = if (isSelected) Color.Black else Color.White,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(36.dp))

                // Artists Section
                Text(
                    text = "Favorite artists (optional)",
                    fontSize = 22.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Pick 3 or more to curate custom mixes",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.80f)
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Search box
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 14.sp
                    ),
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                    }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp),
                    decorationBox = { innerTextField ->
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.70f),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search artists...",
                                        color = Color.White.copy(alpha = 0.60f),
                                        fontSize = 14.sp
                                    )
                                }
                                innerTextField()
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))
            }

            val isSearchingQuery = searchQuery.trim().length >= 2
            val artistsToShow = if (isSearchingQuery) {
                artistSearchResults
            } else {
                suggestedArtists
            }

            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    artistsToShow.forEachIndexed { slotIndex, slotArtist ->
                        androidx.compose.runtime.key(if (isSearchingQuery) "search_${slotArtist.id}_${slotArtist.name}" else "grid_slot_$slotIndex") {
                            AnimatedContent(
                                targetState = slotArtist.name,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(200))
                                },
                                label = "ArtistGridCellFade"
                            ) { targetName ->
                                val artist = artistsToShow.firstOrNull { it.name == targetName } ?: slotArtist
                                val isSelected = selectedArtists.contains(artist.name)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(88.dp)
                                        .clickable { onSelectArtist(artist) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(76.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.16f), CircleShape)
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.25f),
                                                shape = CircleShape
                                            )
                                    ) {
                                        val initialLetter = artist.name.trim().take(1).uppercase().ifBlank { "?" }
                                        val placeholderBlock: @Composable () -> Unit = {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.White.copy(alpha = 0.16f), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = initialLetter,
                                                    color = Color.White,
                                                    fontSize = 22.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        if (!artist.avatarUri.isNullOrBlank()) {
                                            val candidateChain = remember(artist.avatarUri) {
                                                ImageSizing.getFallbackChain(artist.avatarUri, ImageSizing.PIXELS_ARTIST_PHOTO)
                                            }
                                            var candidateIndex by remember(artist.avatarUri) { mutableStateOf(0) }
                                            val activeUrl = candidateChain.getOrNull(candidateIndex) ?: artist.avatarUri

                                            SubcomposeAsyncImage(
                                                model = ImageRequest.Builder(LocalContext.current)
                                                    .data(activeUrl)
                                                    .crossfade(150)
                                                    .build(),
                                                contentDescription = artist.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                                loading = { placeholderBlock() },
                                                error = {
                                                    if (candidateIndex + 1 < candidateChain.size) {
                                                        LaunchedEffect(candidateIndex) { candidateIndex++ }
                                                    } else {
                                                        placeholderBlock()
                                                    }
                                                }
                                            )
                                        } else {
                                            placeholderBlock()
                                        }

                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.Black.copy(alpha = 0.45f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = Color.Black,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Text(
                                        text = artist.name,
                                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.85f),
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Start listening Button with soft fade
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.35f to Color(0xFF1E0D08).copy(alpha = 0.85f),
                        1.0f to Color(0xFF1E0D08)
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Button(
                onClick = onComplete,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text(
                    text = if (selectedArtists.size >= 3) "Start listening (${selectedArtists.size} artists)" else "Start listening",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
            }
        }
    }
}

/**
 * Main Onboarding Flow:
 * Screen 1 (Name) -> Screen 2 (Connect account) -> Screen 3 (Preferences) -> Home
 */
@Composable
fun OnboardingScreen(
    musicSource: MusicSource,
    artistMetadataDao: ArtistMetadataDao? = null,
    currentStep: OnboardingStep? = null,
    onStepChange: ((OnboardingStep) -> Unit)? = null,
    onSignInWithGoogleClick: (() -> Unit)? = null,
    onComplete: (name: String, languages: Set<String>, artists: Set<String>) -> Unit
) {
    var internalStep by rememberSaveable { mutableStateOf(OnboardingStep.NAME) }
    val activeStep = currentStep ?: internalStep
    val setStep: (OnboardingStep) -> Unit = { target ->
        if (onStepChange != null) onStepChange(target) else internalStep = target
    }
    var userName by rememberSaveable { mutableStateOf("") }
    val selectedLanguages = remember { mutableStateListOf("Hindi", "English") }
    val selectedArtists = remember { mutableStateListOf<String>() }
    var searchQuery by remember { mutableStateOf("") }
    var artistSearchResults by remember { mutableStateOf<List<OnlineArtist>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    // Intercept Android back button to navigate backwards in the onboarding flow
    BackHandler(enabled = activeStep != OnboardingStep.NAME) {
        setStep(OnboardingFlow.previousStep(activeStep))
    }

    val suggestedArtists = remember {
        mutableStateListOf<OnlineArtist>().apply {
            DEFAULT_SUGGESTED_ARTIST_NAMES.forEach { name ->
                add(OnlineArtist(id = name.lowercase().replace(" ", "_"), name = name, avatarUri = null))
            }
        }
    }

    // Load suggested artist photos from Room cache or searchArtists
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            DEFAULT_SUGGESTED_ARTIST_NAMES.forEachIndexed { index, name ->
                val cached = artistMetadataDao?.getArtistMetadataSync(name)
                val cachedUrl = cached?.imageUrl
                if (!cachedUrl.isNullOrBlank()) {
                    withContext(Dispatchers.Main) {
                        if (index < suggestedArtists.size) {
                            suggestedArtists[index] = suggestedArtists[index].copy(avatarUri = cachedUrl)
                        }
                    }
                } else {
                    runCatching {
                        val results = musicSource.searchArtists(name).getOrNull()
                        val match = results?.firstOrNull()
                        val rawThumb = match?.avatarUri
                        if (!rawThumb.isNullOrBlank()) {
                            val url400 = ImageSizing.forPx(rawThumb, ImageSizing.PIXELS_ARTIST_PHOTO)
                            artistMetadataDao?.insertArtistMetadata(
                                ArtistMetadataEntity(
                                    artistName = name,
                                    canonicalName = match.name.ifBlank { name },
                                    imageUrl = url400,
                                    bannerUrl = null,
                                    about = null,
                                    aboutAttribution = null,
                                    topSongsJson = "[]",
                                    albumsJson = "[]",
                                    singlesJson = "[]",
                                    similarArtistsJson = "[]"
                                )
                            )
                            withContext(Dispatchers.Main) {
                                if (index < suggestedArtists.size) {
                                    suggestedArtists[index] = suggestedArtists[index].copy(avatarUri = url400)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val coroutineScope = rememberCoroutineScope()

    // Debounced artist search
    LaunchedEffect(searchQuery) {
        if (searchQuery.trim().length >= 2) {
            isSearching = true
            delay(400)
            withContext(Dispatchers.IO) {
                val results = musicSource.searchArtists(searchQuery.trim()).getOrDefault(emptyList())
                withContext(Dispatchers.Main) {
                    artistSearchResults = results
                    isSearching = false
                }
            }
        } else {
            artistSearchResults = emptyList()
            isSearching = false
        }
    }

    OnboardingBackground {
        AnimatedContent(
            targetState = activeStep,
            transitionSpec = {
                if (targetState.ordinal > initialState.ordinal) {
                    (slideInHorizontally(
                        animationSpec = tween(250),
                        initialOffsetX = { fullWidth -> fullWidth }
                    ) + fadeIn(animationSpec = tween(250))).togetherWith(
                        slideOutHorizontally(
                            animationSpec = tween(250),
                            targetOffsetX = { fullWidth -> -fullWidth }
                        ) + fadeOut(animationSpec = tween(250))
                    )
                } else {
                    (slideInHorizontally(
                        animationSpec = tween(250),
                        initialOffsetX = { fullWidth -> -fullWidth }
                    ) + fadeIn(animationSpec = tween(250))).togetherWith(
                        slideOutHorizontally(
                            animationSpec = tween(250),
                            targetOffsetX = { fullWidth -> fullWidth }
                        ) + fadeOut(animationSpec = tween(250))
                    )
                }
            },
            label = "OnboardingStepTransition"
        ) { step ->
            when (step) {
                OnboardingStep.NAME -> {
                    OnboardingNameContent(
                        userName = userName,
                        onUserNameChange = { userName = it },
                        onContinue = {
                            setStep(OnboardingFlow.nextAfterName())
                        },
                        onSkip = {
                            userName = ""
                            setStep(OnboardingFlow.nextAfterName())
                        }
                    )
                }
                OnboardingStep.CONNECT_ACCOUNT -> {
                    OnboardingConnectAccountContent(
                        onBack = {
                            setStep(OnboardingFlow.previousStep(OnboardingStep.CONNECT_ACCOUNT))
                        },
                        onSignInWithGoogle = {
                            onSignInWithGoogleClick?.invoke()
                        },
                        onNotNow = {
                            setStep(OnboardingFlow.nextAfterNotNow())
                        }
                    )
                }
                OnboardingStep.PREFERENCES -> {
                    OnboardingPreferencesContent(
                        selectedLanguages = selectedLanguages,
                        selectedArtists = selectedArtists,
                        suggestedArtists = suggestedArtists,
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        artistSearchResults = artistSearchResults,
                        onSelectArtist = { artist ->
                            val isSelected = selectedArtists.contains(artist.name)
                            if (isSelected) {
                                selectedArtists.remove(artist.name)
                            } else {
                                selectedArtists.add(artist.name)
                                // Ensure a selected artist from search stays visible in the single grid
                                if (suggestedArtists.none { it.name.equals(artist.name, ignoreCase = true) }) {
                                    val firstUnselectedIdx = suggestedArtists.indexOfFirst { slot ->
                                        selectedArtists.none { it.equals(slot.name, ignoreCase = true) }
                                    }
                                    if (firstUnselectedIdx >= 0) {
                                        suggestedArtists[firstUnselectedIdx] = artist
                                    } else {
                                        suggestedArtists.add(artist)
                                    }
                                }
                                coroutineScope.launch(Dispatchers.IO) {
                                    runCatching {
                                        // Cache photo for selected artist if missing
                                        if (!artist.avatarUri.isNullOrBlank()) {
                                            val cachedSelf = artistMetadataDao?.getArtistMetadataSync(artist.name)
                                            if (cachedSelf == null || cachedSelf.imageUrl.isNullOrBlank()) {
                                                artistMetadataDao?.insertArtistMetadata(
                                                    ArtistMetadataEntity(
                                                        artistName = artist.name,
                                                        canonicalName = artist.name,
                                                        imageUrl = ImageSizing.forPx(artist.avatarUri, ImageSizing.PIXELS_ARTIST_PHOTO),
                                                        bannerUrl = null,
                                                        about = null,
                                                        aboutAttribution = null,
                                                        topSongsJson = "[]",
                                                        albumsJson = "[]",
                                                        singlesJson = "[]",
                                                        similarArtistsJson = cachedSelf?.similarArtistsJson ?: "[]"
                                                    )
                                                )
                                            }
                                        }

                                        // Collect similar artists from existing Room metadata and existing searchArtists call
                                        val simFromMeta = mutableListOf<OnlineArtist>()
                                        val simJson = artistMetadataDao?.getArtistMetadataSync(artist.name)?.similarArtistsJson
                                        if (!simJson.isNullOrBlank() && simJson != "[]") {
                                            runCatching {
                                                val arr = org.json.JSONArray(simJson)
                                                for (i in 0 until arr.length()) {
                                                    val simName = arr.optString(i).trim()
                                                    if (simName.isNotBlank()) {
                                                        val simPhoto = artistMetadataDao?.getArtistMetadataSync(simName)?.imageUrl
                                                        simFromMeta.add(
                                                            OnlineArtist(
                                                                id = simName.lowercase().replace(" ", "_"),
                                                                name = simName,
                                                                avatarUri = simPhoto
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        val fromSearch = musicSource.searchArtists(artist.name).getOrDefault(emptyList())
                                        val candidates = (simFromMeta + fromSearch).filter { cand ->
                                            com.sargam.player.domain.util.MusicQualityFilter.isCleanArtistChannel(cand.name, artist.name) &&
                                                selectedArtists.none { it.equals(cand.name, ignoreCase = true) }
                                        }.distinctBy { it.name.lowercase() }

                                        if (candidates.isNotEmpty()) {
                                            withContext(Dispatchers.Main) {
                                                val currentNames = suggestedArtists.map { it.name.lowercase() }.toMutableSet()
                                                val freshCandidates = candidates.filter { it.name.lowercase() !in currentNames }
                                                val unselectedIndices = suggestedArtists.indices.filter { idx ->
                                                    selectedArtists.none { it.equals(suggestedArtists[idx].name, ignoreCase = true) }
                                                }
                                                var candIdx = 0
                                                for (slotIdx in unselectedIndices) {
                                                    if (candIdx >= freshCandidates.size) break
                                                    suggestedArtists[slotIdx] = freshCandidates[candIdx++]
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        onBack = {
                            setStep(OnboardingFlow.previousStep(OnboardingStep.PREFERENCES))
                        },
                        onComplete = {
                            val finalLangs = if (selectedLanguages.isEmpty()) {
                                setOf("Hindi", "English")
                            } else {
                                selectedLanguages.toSet()
                            }
                            onComplete(userName.trim(), finalLangs, selectedArtists.toSet())
                        }
                    )
                }
            }
        }
    }
}
