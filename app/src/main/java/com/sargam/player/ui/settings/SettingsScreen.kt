package com.sargam.player.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.sargam.player.R
import com.sargam.player.BuildConfig
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.core.designsystem.SargamCardShape
import com.sargam.player.core.designsystem.SargamSpacing
import com.sargam.player.core.designsystem.glass.GlassSurface
import com.sargam.player.core.designsystem.sargamBackground
import com.sargam.player.core.designsystem.sargamCardSurface
import com.sargam.player.core.logging.AppLog
import com.sargam.player.ui.onboarding.ONBOARDING_LANGUAGES
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SettingsCategory(
    val title: String,
    val summary: String,
    val icon: ImageVector
) {
    PROFILE("Profile", "Your name", Icons.Rounded.Person),
    ACCOUNT("Account & integrations", "YouTube Music sign-in", Icons.Rounded.AccountCircle),
    LANGUAGE("Language", "App language, music languages", Icons.Rounded.Translate),
    CONTENT_PREFERENCES("Content preferences", "World music on Home, hidden artists", Icons.Rounded.Tune),
    PLAYBACK("Playback", "Crossfade, gapless, normalize, skip silence", Icons.Rounded.PlayCircle),
    AUDIO_QUALITY("Audio quality", "Wi-Fi and mobile streaming quality", Icons.Rounded.GraphicEq),
    APPEARANCE("Appearance", "Theme, glass blur, decorations", Icons.Rounded.Palette),
    STORAGE("Storage", "Cache limits and clear cache", Icons.Rounded.Storage),
    YOUR_DATA("Your data", "Backup, export, and import", Icons.Rounded.Backup)
}

@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSignIn: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    var activeCategory by remember { mutableStateOf<SettingsCategory?>(null) }

    // Intercept back button when inside a category sub-screen
    BackHandler(enabled = activeCategory != null) {
        activeCategory = null
    }

    AnimatedContent(
        targetState = activeCategory,
        transitionSpec = {
            fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(200))
        },
        label = "settings_category_transition"
    ) { category ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .sargamBackground()
        ) {
            if (category == null) {
                SettingsCategoryList(
                    onBackClick = onBackClick,
                    onSelectCategory = { activeCategory = it }
                )
            } else {
                when (category) {
                    SettingsCategory.PROFILE -> ProfileSubScreen(
                        viewModel = viewModel,
                        onBack = { activeCategory = null }
                    )
                    SettingsCategory.ACCOUNT -> AccountSubScreen(
                        viewModel = viewModel,
                        onBack = { activeCategory = null },
                        onOpenSignIn = onOpenSignIn
                    )
                    SettingsCategory.LANGUAGE -> LanguageSubScreen(
                        viewModel = viewModel,
                        onBack = { activeCategory = null }
                    )
                    SettingsCategory.CONTENT_PREFERENCES -> ContentPreferencesSubScreen(
                        viewModel = viewModel,
                        onBack = { activeCategory = null }
                    )
                    SettingsCategory.PLAYBACK -> PlaybackSubScreen(
                        viewModel = viewModel,
                        onBack = { activeCategory = null }
                    )
                    SettingsCategory.AUDIO_QUALITY -> AudioQualitySubScreen(
                        viewModel = viewModel,
                        onBack = { activeCategory = null }
                    )
                    SettingsCategory.APPEARANCE -> AppearanceSubScreen(
                        viewModel = viewModel,
                        onBack = { activeCategory = null }
                    )
                    SettingsCategory.STORAGE -> StorageSubScreen(
                        viewModel = viewModel,
                        onBack = { activeCategory = null }
                    )
                    SettingsCategory.YOUR_DATA -> YourDataSubScreen(
                        viewModel = viewModel,
                        onBack = { activeCategory = null }
                    )
                }
            }
        }
    }
}

// ================= MAIN CATEGORY MENU =================

@Composable
private fun SettingsCategoryList(
    onBackClick: () -> Unit,
    onSelectCategory: (SettingsCategory) -> Unit
) {
    val colors = LocalSargamColors.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SargamSpacing.screenContentPadding()
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassSurface(
                    shape = CircleShape,
                    modifier = Modifier
                        .size(42.dp)
                        .clickable(onClick = onBackClick)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.glassContent
                        )
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = "Settings",
                    fontFamily = FontFamily.Serif,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsCategory.values().forEach { cat ->
                    CategoryMenuCard(
                        category = cat,
                        onClick = { onSelectCategory(cat) }
                    )
                }
            }
        }

        item {
            val context = LocalContext.current
            Spacer(modifier = Modifier.height(28.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Sargam ${BuildConfig.VERSION_NAME} · Developed by Krish Gupta · ",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "GitHub",
                        color = if (colors.isDark) colors.textPrimary else colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/krishmusic586-sys"))
                            context.startActivity(intent)
                        }
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "YouTube Music metadata via NewPipeExtractor",
                    color = colors.textTertiary,
                    fontSize = 11.sp
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CategoryMenuCard(
    category: SettingsCategory,
    onClick: () -> Unit
) {
    val colors = LocalSargamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sargamCardSurface(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (colors.isDark) Color(0x1AFFFFFF) else colors.accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = category.icon,
                contentDescription = null,
                tint = if (colors.isDark) Color.White else colors.accent,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = category.title,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = category.summary,
                fontSize = 13.sp,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SubScreenHeader(
    title: String,
    onBack: () -> Unit
) {
    val colors = LocalSargamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassSurface(
            shape = CircleShape,
            modifier = Modifier
                .size(42.dp)
                .clickable(onClick = onBack)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.glassContent
                )
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            fontFamily = FontFamily.Serif,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
    }
}

// ================= 1. PROFILE SUB-SCREEN =================

@Composable
private fun ProfileSubScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val colors = LocalSargamColors.current
    val profileName by viewModel.profileName.collectAsState()
    var nameInput by remember(profileName) { mutableStateOf(profileName) }
    val isGoogleSignedIn by viewModel.isGoogleSignedIn.collectAsState()
    val googleAccountName by viewModel.googleAccountName.collectAsState()
    val googleAvatarUrl by viewModel.googleAvatarUrl.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SargamSpacing.screenContentPadding()
    ) {
        item {
            SubScreenHeader(title = "Profile", onBack = onBack)
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                SettingsGroupCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "What should we call you?",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = {
                                nameInput = it
                                viewModel.setProfileName(it)
                            },
                            placeholder = { Text("Your name", color = colors.textTertiary) },
                            singleLine = true,
                            trailingIcon = {
                                if (nameInput.isNotBlank()) {
                                    IconButton(onClick = {
                                        nameInput = ""
                                        viewModel.setProfileName("")
                                    }) {
                                        Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = colors.textSecondary)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = colors.divider,
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary,
                                focusedContainerColor = colors.surfaceVariant,
                                unfocusedContainerColor = colors.surfaceVariant,
                                cursorColor = colors.accent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        if (isGoogleSignedIn) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    SettingsGroupCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!googleAvatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = googleAvatarUrl,
                                    contentDescription = "Avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(colors.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = googleAccountName ?: "Google User",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(0xFFFF0000).copy(alpha = 0.2f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "YouTube Music",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFD32F2F)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Connected account",
                                        fontSize = 13.sp,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ================= 1b. ACCOUNT & INTEGRATIONS SUB-SCREEN =================

@Composable
private fun AccountSubScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenSignIn: () -> Unit
) {
    val colors = LocalSargamColors.current
    val isGoogleSignedIn by viewModel.isGoogleSignedIn.collectAsState()
    val googleAccountName by viewModel.googleAccountName.collectAsState()
    val googleAvatarUrl by viewModel.googleAvatarUrl.collectAsState()
    var showSignOutConfirmDialog by remember { mutableStateOf(false) }

    if (showSignOutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirmDialog = false },
            title = {
                Text(
                    text = "Sign out of YouTube Music?",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Your local playlists, likes, and downloads will remain intact.",
                    color = colors.textSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.signOutYouTubeMusic()
                        showSignOutConfirmDialog = false
                    }
                ) {
                    Text("Sign out", color = Color(0xFFD32F2F), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirmDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            },
            containerColor = colors.modalContainer,
            shape = RoundedCornerShape(16.dp)
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SargamSpacing.screenContentPadding()
    ) {
        item {
            SubScreenHeader(title = "Account & integrations", onBack = onBack)
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                if (!isGoogleSignedIn) {
                    SettingsGroupCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSignIn() }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_google_g),
                                    contentDescription = null,
                                    tint = Color.Unspecified,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Not signed in · Tap to sign in with Google",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Connect YouTube Music for personal recommendations",
                                    fontSize = 13.sp,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                } else {
                    SettingsGroupCard {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!googleAvatarUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = googleAvatarUrl,
                                        contentDescription = "Avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(colors.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = colors.textPrimary,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(14.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = googleAccountName ?: "Google User",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Connected to YouTube Music",
                                        fontSize = 13.sp,
                                        color = colors.textSecondary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Button(
                                onClick = { showSignOutConfirmDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFD32F2F).copy(alpha = 0.14f),
                                    contentColor = Color(0xFFD32F2F)
                                )
                            ) {
                                Text(
                                    text = "Sign out",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ================= 2. LANGUAGE SUB-SCREEN =================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageSubScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val colors = LocalSargamColors.current
    val appLanguage by viewModel.appLanguage.collectAsState()
    val selectedLanguages by viewModel.selectedLanguages.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SargamSpacing.screenContentPadding()
    ) {
        item {
            SubScreenHeader(title = "Language", onBack = onBack)
        }

        // App Language
        item {
            SectionHeader(title = "App Language")
            SettingsGroupCard(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                listOf(
                    "System" to "System default",
                    "English" to "English",
                    "Hindi" to "हिन्दी (Hindi)"
                ).forEachIndexed { index, (key, label) ->
                    val isSelected = appLanguage == key
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.setAppLanguage(key)
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) colors.textPrimary else colors.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (colors.isDark) Color.White else colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (index < 2) SettingsDivider()
                }
            }
        }

        // Music Languages
        item {
            Spacer(modifier = Modifier.height(16.dp))
            SectionHeader(title = "Music Languages")
            Text(
                text = "Choose languages to personalize your Home recommendations",
                fontSize = 13.sp,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ONBOARDING_LANGUAGES.forEach { lang ->
                    val isSelected = selectedLanguages.contains(lang)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSelected) colors.chipSelectedBg else colors.chipUnselectedBg)
                            .border(1.dp, if (isSelected) colors.chipSelectedBg else colors.cardBorder, RoundedCornerShape(20.dp))
                            .clickable {
                                val updated = if (isSelected) {
                                    if (selectedLanguages.size > 1) selectedLanguages - lang else selectedLanguages
                                } else {
                                    selectedLanguages + lang
                                }
                                viewModel.setSelectedLanguages(updated)
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = lang,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) colors.chipSelectedText else colors.chipUnselectedText
                        )
                    }
                }
            }
        }
    }
}

// ================= 2b. CONTENT PREFERENCES SUB-SCREEN =================

@Composable
private fun ContentPreferencesSubScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val colors = LocalSargamColors.current
    val worldMusicPref by viewModel.worldMusicPreference.collectAsState()
    val hiddenArtists by viewModel.hiddenArtists.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SargamSpacing.screenContentPadding()
    ) {
        item {
            SubScreenHeader(title = "Content preferences", onBack = onBack)
        }

        // 1. World music on Home
        item {
            SectionHeader(title = "World music on Home")
            Text(
                text = "Control the ratio of Indian vs global tracks on your Home feed. Applies at the next refresh.",
                fontSize = 13.sp,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            SettingsGroupCard(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                listOf(
                    Triple("Less", "Less (70% Indian · 15% Global · 15% History)", "Focus heavily on Indian classical, Bollywood, and regional tracks"),
                    Triple("Balanced", "Balanced (50% Indian · 30% Global · 20% History)", "Default blend: Indian music first, with popular global artists"),
                    Triple("More", "More (30% Indian · 50% Global · 20% History)", "Higher proportion of global hits, US/UK/KR charts, and world pop")
                ).forEachIndexed { index, (key, label, desc) ->
                    val isSelected = worldMusicPref.equals(key, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.setWorldMusicPreference(key)
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                fontSize = 15.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) colors.textPrimary else colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = desc,
                                fontSize = 12.sp,
                                color = colors.textSecondary
                            )
                        }
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(12.dp))
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (colors.isDark) Color.White else colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (index < 2) SettingsDivider()
                }
            }
        }

        // 2. Hidden artists
        item {
            Spacer(modifier = Modifier.height(24.dp))
            SectionHeader(title = "Hidden artists")
            Text(
                text = "Artists you've asked not to recommend. They are excluded from all Home sections.",
                fontSize = 13.sp,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))

            if (hiddenArtists.isEmpty()) {
                SettingsGroupCard(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Text(
                        text = "No hidden artists. You can hide any artist from their 3-dot options menu (\"Don't recommend this artist\").",
                        fontSize = 14.sp,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                SettingsGroupCard(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                    val sortedList = hiddenArtists.toList().sorted()
                    sortedList.forEachIndexed { index, artistName ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = artistName,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    viewModel.unhideArtist(artistName)
                                }
                            ) {
                                Text(
                                    text = "Unhide",
                                    fontSize = 13.sp,
                                    color = if (colors.isDark) Color(0xFF64B5F6) else colors.accent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (index < sortedList.size - 1) SettingsDivider()
                    }
                }
            }
        }
    }
}

// ================= 3. PLAYBACK SUB-SCREEN =================

@Composable
private fun PlaybackSubScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val colors = LocalSargamColors.current
    val crossfadeSeconds by viewModel.crossfadeSeconds.collectAsState()
    val gaplessPlayback by viewModel.gaplessPlayback.collectAsState()
    val normalizeVolume by viewModel.normalizeVolume.collectAsState()
    val skipSilence by viewModel.skipSilence.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SargamSpacing.screenContentPadding()
    ) {
        item {
            SubScreenHeader(title = "Playback", onBack = onBack)
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                SettingsGroupCard {
                    // Crossfade Slider
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Crossfade",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = if (crossfadeSeconds == 0) "Off" else "${crossfadeSeconds}s",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (colors.isDark) Color.White else colors.accent
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Smoothly blend playback between consecutive songs",
                            fontSize = 13.sp,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Slider(
                            value = crossfadeSeconds.toFloat(),
                            onValueChange = { viewModel.setCrossfadeSeconds(it.toInt()) },
                            valueRange = 0f..12f,
                            steps = 11,
                            colors = SliderDefaults.colors(
                                thumbColor = if (colors.isDark) Color.White else colors.accent,
                                activeTrackColor = if (colors.isDark) Color.White else colors.accent,
                                inactiveTrackColor = colors.divider
                            )
                        )
                    }

                    SettingsDivider()

                    SettingsSwitchRow(
                        title = "Gapless playback",
                        subtitle = "Continuous transition without silent gaps between tracks",
                        checked = gaplessPlayback,
                        onCheckedChange = { viewModel.setGaplessPlayback(it) }
                    )

                    SettingsDivider()

                    SettingsSwitchRow(
                        title = "Normalize volume",
                        subtitle = "Balance loudness automatically across different audio sources",
                        checked = normalizeVolume,
                        onCheckedChange = { viewModel.setNormalizeVolume(it) }
                    )

                    SettingsDivider()

                    SettingsSwitchRow(
                        title = "Skip silence",
                        subtitle = "Automatically skip silent portions at beginning or end",
                        checked = skipSilence,
                        onCheckedChange = { viewModel.setSkipSilence(it) }
                    )
                }
            }
        }
    }
}

// ================= 4. AUDIO QUALITY SUB-SCREEN =================

@Composable
private fun AudioQualitySubScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val colors = LocalSargamColors.current
    val wifiQuality by viewModel.wifiQuality.collectAsState()
    val cellularQuality by viewModel.cellularQuality.collectAsState()

    val qualityOptions = listOf(
        "High (best available)" to "High (best available)",
        "Medium (about 128 kbps)" to "Medium (about 128 kbps)",
        "Low (about 48 kbps)" to "Low (about 48 kbps)"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SargamSpacing.screenContentPadding()
    ) {
        item {
            SubScreenHeader(title = "Audio quality", onBack = onBack)
        }

        item {
            SectionHeader(title = "On Wi-Fi quality")
            SettingsGroupCard(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                qualityOptions.forEachIndexed { index, (value, label) ->
                    val isSelected = wifiQuality == value
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setWifiQuality(value) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) colors.textPrimary else colors.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (colors.isDark) Color.White else colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (index < qualityOptions.lastIndex) SettingsDivider()
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
            SectionHeader(title = "On mobile data quality")
            SettingsGroupCard(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                qualityOptions.forEachIndexed { index, (value, label) ->
                    val isSelected = cellularQuality == value
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setCellularQuality(value) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) colors.textPrimary else colors.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (colors.isDark) Color.White else colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (index < qualityOptions.lastIndex) SettingsDivider()
                }
            }
        }
    }
}

// ================= 5. APPEARANCE SUB-SCREEN =================

@Composable
private fun AppearanceSubScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val colors = LocalSargamColors.current
    val selectedTheme by viewModel.selectedTheme.collectAsState()
    val reduceAnimation by viewModel.reduceAnimation.collectAsState()
    val reduceDynamicBlur by viewModel.reduceDynamicBlur.collectAsState()
    val liquidGlassEnabled by viewModel.liquidGlassEnabled.collectAsState()
    val fullScreenCover by viewModel.fullScreenCover.collectAsState()
    val animatedCoverArt by viewModel.animatedCoverArt.collectAsState()
    val instrumentDecorationEnabled by viewModel.instrumentDecorationEnabled.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SargamSpacing.screenContentPadding()
    ) {
        item {
            SubScreenHeader(title = "Appearance", onBack = onBack)
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                SettingsGroupCard {
                    // Theme Picker: System, Dark, Light
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(
                            text = "Theme",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("System", "Dark", "Light").forEach { themeName ->
                                val isSelected = selectedTheme == themeName
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) colors.chipSelectedBg else colors.chipUnselectedBg)
                                        .border(1.dp, if (isSelected) colors.chipSelectedBg else colors.cardBorder, RoundedCornerShape(8.dp))
                                        .clickable { viewModel.setSelectedTheme(themeName) }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = themeName,
                                        color = if (isSelected) colors.chipSelectedText else colors.chipUnselectedText,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }

                    SettingsDivider()

                    SettingsSwitchRow(
                        title = "Glass blur effects",
                        subtitle = "Enable translucent liquid glass backdrop blur across floating bars and cards",
                        checked = !reduceDynamicBlur,
                        onCheckedChange = { enabled ->
                            viewModel.setReduceDynamicBlur(!enabled)
                            viewModel.setLiquidGlassEnabled(enabled)
                        }
                    )

                    SettingsDivider()

                    SettingsSwitchRow(
                        title = "Reduce effects (better performance)",
                        subtitle = "Turn off glass blur and dynamic animations for smoother frame rate and lower memory use",
                        checked = reduceAnimation && reduceDynamicBlur,
                        onCheckedChange = { enabled ->
                            viewModel.setReduceAnimation(enabled)
                            viewModel.setReduceDynamicBlur(enabled)
                        }
                    )

                    SettingsDivider()

                    SettingsSwitchRow(
                        title = "Full cover layout",
                        subtitle = "Full-bleed edge-to-edge cover with fade (default layout)",
                        checked = fullScreenCover,
                        onCheckedChange = { viewModel.setFullScreenCover(it) }
                    )

                    SettingsDivider()

                    SettingsSwitchRow(
                        title = "Animated cover art",
                        subtitle = "Smooth scale and breathing motion during playback",
                        checked = animatedCoverArt,
                        onCheckedChange = { viewModel.setAnimatedCoverArt(it) }
                    )

                    SettingsDivider()

                    // NEW: Instrument decoration switch
                    SettingsSwitchRow(
                        title = "Instrument decoration",
                        subtitle = "Show subtle white line-art instruments above the song title in Now Playing",
                        checked = instrumentDecorationEnabled,
                        onCheckedChange = { viewModel.setInstrumentDecorationEnabled(it) }
                    )
                }
            }
        }
    }
}

// ================= 6. STORAGE SUB-SCREEN =================

@Composable
private fun StorageSubScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val colors = LocalSargamColors.current
    val songCacheLimitMb by viewModel.songCacheLimitMb.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SargamSpacing.screenContentPadding()
    ) {
        item {
            SubScreenHeader(title = "Storage", onBack = onBack)
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                SettingsGroupCard {
                    // Cache Limit Slider
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Song cache limit",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = if (songCacheLimitMb >= 1024) "${songCacheLimitMb / 1024} GB" else "$songCacheLimitMb MB",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (colors.isDark) Color.White else colors.accent
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Slider(
                            value = when (songCacheLimitMb) {
                                256 -> 0f
                                512 -> 1f
                                1024 -> 2f
                                2048 -> 3f
                                else -> 1f
                            },
                            onValueChange = { step ->
                                val mb = when (step.toInt()) {
                                    0 -> 256
                                    1 -> 512
                                    2 -> 1024
                                    3 -> 2048
                                    else -> 512
                                }
                                viewModel.setSongCacheLimitMb(mb)
                            },
                            valueRange = 0f..3f,
                            steps = 2,
                            colors = SliderDefaults.colors(
                                thumbColor = if (colors.isDark) Color.White else colors.accent,
                                activeTrackColor = if (colors.isDark) Color.White else colors.accent,
                                inactiveTrackColor = colors.divider
                            )
                        )
                    }

                    SettingsDivider()

                    SettingsActionRow(
                        title = "Clear song cache",
                        subtitle = "Delete downloaded and cached audio streams",
                        onClick = {
                            viewModel.clearSongCache()
                        }
                    )

                    SettingsDivider()

                    SettingsActionRow(
                        title = "Clear image cache",
                        subtitle = "Purge cached thumbnails and album cover art",
                        onClick = {
                            viewModel.clearImageCache()
                        }
                    )

                    SettingsDivider()

                    SettingsActionRow(
                        title = "Clear metadata cache",
                        subtitle = "Reset cached artist biographies and release dates",
                        onClick = {
                            viewModel.clearMetadataCache()
                        }
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
            SectionHeader(title = "Offline Downloads")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                SettingsGroupCard {
                    val downloadCount by viewModel.downloadedCount.collectAsState()
                    val downloadBytes by viewModel.downloadedBytes.collectAsState()
                    val downloadQuality by viewModel.downloadQuality.collectAsState()
                    val downloadWifiOnly by viewModel.downloadWifiOnly.collectAsState()
                    var showDeleteDownloadsDialog by remember { mutableStateOf(false) }

                    val sizeMb = downloadBytes.toDouble() / (1024.0 * 1024.0)
                    val sizeFormatted = if (sizeMb >= 1024.0) {
                        String.format(java.util.Locale.US, "%.1f GB", sizeMb / 1024.0)
                    } else {
                        String.format(java.util.Locale.US, "%.1f MB", sizeMb)
                    }

                    // "Downloads: X songs, Y MB"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Downloads: $downloadCount ${if (downloadCount == 1) "song" else "songs"}, $sizeFormatted",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Stored privately in app storage for offline playback",
                                fontSize = 13.sp,
                                color = colors.textSecondary
                            )
                        }
                    }

                    SettingsDivider()

                    // "Download quality" (Low/Normal/High, default Normal)
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(
                            text = "Download quality",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Select preferred audio stream quality for offline tracks",
                            fontSize = 13.sp,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Low", "Normal", "High").forEach { quality ->
                                val isSelected = downloadQuality.equals(quality, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) colors.chipSelectedBg else colors.chipUnselectedBg)
                                        .border(1.dp, if (isSelected) colors.chipSelectedBg else colors.cardBorder, RoundedCornerShape(8.dp))
                                        .clickable { viewModel.setDownloadQuality(quality) }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = quality,
                                        color = if (isSelected) colors.chipSelectedText else colors.chipUnselectedText,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }

                    SettingsDivider()

                    // "Download only on Wi-Fi" switch (default OFF)
                    SettingsSwitchRow(
                        title = "Download only on Wi-Fi",
                        subtitle = "Preserve mobile data by restricting downloads to Wi-Fi",
                        checked = downloadWifiOnly,
                        onCheckedChange = { viewModel.setDownloadWifiOnly(it) }
                    )

                    SettingsDivider()

                    // "Delete all downloads"
                    SettingsActionRow(
                        title = "Delete all downloads",
                        subtitle = "Remove all offline songs, cover art and lyrics",
                        onClick = { showDeleteDownloadsDialog = true }
                    )

                    if (showDeleteDownloadsDialog) {
                        AlertDialog(
                            onDismissRequest = { showDeleteDownloadsDialog = false },
                            title = { Text("Delete all downloads?", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
                            text = { Text("This will permanently remove all offline songs from your device.", color = colors.textSecondary) },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        showDeleteDownloadsDialog = false
                                        viewModel.deleteAllDownloads()
                                    }
                                ) {
                                    Text("Delete All", color = Color(0xFFD32F2F), fontWeight = FontWeight.Bold)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showDeleteDownloadsDialog = false }) {
                                    Text("Cancel", color = colors.textSecondary)
                                }
                            },
                            containerColor = colors.modalContainer
                        )
                    }
                }
            }
        }
    }
}

// ================= 7. YOUR DATA SUB-SCREEN =================

@Composable
private fun YourDataSubScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val json = viewModel.exportDataJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                } catch (e: Exception) {
                    // Silent
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val json = context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader().readText()
                    }
                    if (json != null) {
                        viewModel.importDataJson(json)
                    }
                } catch (e: Exception) {
                    // Silent
                }
            }
        }
    }

    val exportLibraryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val json = viewModel.exportLibraryJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                } catch (e: Exception) {
                    // Silent
                }
            }
        }
    }

    val importLibraryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val json = context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader().readText()
                    }
                    if (json != null) {
                        viewModel.importLibraryJson(json)
                    }
                } catch (e: Exception) {
                    // Silent
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SargamSpacing.screenContentPadding()
    ) {
        item {
            SubScreenHeader(title = "Your data", onBack = onBack)
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                SettingsGroupCard {
                    SettingsActionRow(
                        title = "Export data as JSON",
                        subtitle = "Backup preferences, playlists, and playback history to a file",
                        onClick = {
                            exportBackupLauncher.launch("sargam_backup_${System.currentTimeMillis()}.json")
                        }
                    )

                    SettingsDivider()

                    SettingsActionRow(
                        title = "Import data from JSON",
                        subtitle = "Restore preferences, playlists, and history from a backup file",
                        onClick = {
                            importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                        }
                    )

                    SettingsDivider()

                    SettingsActionRow(
                        title = "Export library",
                        subtitle = "Save playlists and liked songs to a JSON file",
                        onClick = {
                            exportLibraryLauncher.launch("sargam_library_${System.currentTimeMillis()}.json")
                        }
                    )

                    SettingsDivider()

                    SettingsActionRow(
                        title = "Import library",
                        subtitle = "Restore playlists and liked songs from a JSON file",
                        onClick = {
                            importLibraryLauncher.launch(arrayOf("application/json", "*/*"))
                        }
                    )
                }
            }
        }
    }
}

// ================= 8. ABOUT SUB-SCREEN =================

@Composable
private fun AboutSubScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var logSizeText by remember { mutableStateOf(AppLog.getLogSizeFormatted()) }
    val isTestingPlayback by viewModel.isTestingPlayback.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SargamSpacing.screenContentPadding()
    ) {
        item {
            SubScreenHeader(title = "About", onBack = onBack)
        }

        // Header info: No logo image; "Sargam" 34 sp Serif bold; "Version 0.1 beta"
        item {
            val colors = LocalSargamColors.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Sargam",
                    fontFamily = FontFamily.Serif,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME}",
                    fontSize = 15.sp,
                    color = colors.textSecondary
                )
            }
        }

        item {
            val colors = LocalSargamColors.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                SettingsGroupCard {
                    // Developed by Krish Gupta
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/krishmusic586-sys"))
                                context.startActivity(intent)
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Developed by Krish Gupta",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "https://github.com/krishmusic586-sys",
                                fontSize = 13.sp,
                                color = if (colors.isDark) colors.textSecondary else colors.accent
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = "Open GitHub",
                            tint = if (colors.isDark) colors.textSecondary else colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    SettingsDivider()

                    // Credits
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(
                            text = "Credits",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "NewPipeExtractor (GPL-3.0), LRCLIB, KuGou, LyricsPlus, YouTube & YouTube Music",
                            fontSize = 13.sp,
                            color = colors.textSecondary
                        )
                    }

                    SettingsDivider()

                    // License
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(
                            text = "License",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "GPL-3.0",
                            fontSize = 13.sp,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        // Developer Section
        item {
            Spacer(modifier = Modifier.height(16.dp))
            SectionHeader(title = "Developer")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                SettingsGroupCard {
                    SettingsActionRow(
                        title = "Share debug log",
                        subtitle = "Export sargam-debug.log ($logSizeText)",
                        onClick = { AppLog.shareLog(context) }
                    )

                    SettingsDivider()

                    SettingsActionRow(
                        title = "Clear log",
                        subtitle = "Purge local debug logs",
                        onClick = {
                            AppLog.clearLog()
                            logSizeText = "0 KB / 512 KB"
                        }
                    )

                    SettingsDivider()

                    SettingsActionRow(
                        title = "Test playback",
                        subtitle = if (isTestingPlayback) "Testing stream resolution..." else "Test stream playback resolution",
                        onClick = {
                            if (!isTestingPlayback) {
                                viewModel.testPlayback()
                            }
                        }
                    )
                }
            }
        }
    }
}

// ================= REUSABLE SETTINGS COMPONENTS =================

@Composable
private fun SectionHeader(title: String) {
    val colors = LocalSargamColors.current
    Text(
        text = title,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = colors.textSecondary,
        modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .sargamCardSurface(RoundedCornerShape(16.dp)),
        content = content
    )
}

@Composable
private fun SettingsDivider() {
    val colors = LocalSargamColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colors.divider)
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalSargamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = colors.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = if (colors.isDark) Color.Black else Color.White,
                checkedTrackColor = if (colors.isDark) Color.White else colors.accent,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.surfaceVariant,
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = LocalSargamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = colors.textSecondary
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(18.dp)
        )
    }
}
