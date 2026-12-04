package com.sargam.player.core.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sargam.player.core.designsystem.SargamCardShape

/**
 * PlaceholderArtwork renders a clean, neutral dark gray container with a centered
 * music note icon, completely filling the parent bounds.
 */
@Composable
fun PlaceholderArtwork(
    seed: String = "",
    modifier: Modifier = Modifier,
    shape: Shape = SargamCardShape,
    showInitials: Boolean = false,
    fontSize: TextUnit = 24.sp
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(shape)
            .background(Color(0xFF202024), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = Color(0xFF6E6E73),
            modifier = Modifier.size(36.dp)
        )
    }
}
