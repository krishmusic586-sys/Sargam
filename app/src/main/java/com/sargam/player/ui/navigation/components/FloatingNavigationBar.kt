package com.sargam.player.ui.navigation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ripple
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sargam.player.core.designsystem.GlassPillBackground
import com.sargam.player.core.designsystem.GlassSelectedCapsule
import com.sargam.player.core.designsystem.LocalSargamAccent
import com.sargam.player.core.designsystem.LocalSargamColors
import com.sargam.player.core.designsystem.SargamCircleShape
import com.sargam.player.core.designsystem.SargamPillShape
import com.sargam.player.core.designsystem.SargamSmallPillShape
import com.sargam.player.core.designsystem.SargamTextSecondary
import com.sargam.player.core.designsystem.glass.GlassSurface
import com.sargam.player.ui.navigation.Screen
import dev.chrisbanes.haze.HazeState

/**
 * FloatingNavigationBar renders Sargam's iconic liquid-glass bottom bar:
 * 1. A 3-tab pill for [Home, Explore, Library] with soft glowing active capsule
 * 2. A separated circular Search button docked on the right
 */
@Composable
fun FloatingNavigationBar(
    currentRoute: String,
    onNavigateToRoute: (String) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    reduceDynamicBlur: Boolean = false
) {
    val accentColor = LocalSargamAccent.current
    val sargamColors = LocalSargamColors.current
    val selectedTint = if (sargamColors.isDark) Color.White else sargamColors.accent

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Main 3-Tab Pill (Home, Explore, Library)
        GlassSurface(
            shape = SargamPillShape,
            backgroundColor = sargamColors.glassBackground,
            hazeState = hazeState,
            reduceDynamicBlur = reduceDynamicBlur,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Screen.bottomNavItems.forEach { screen ->
                    val isSelected = currentRoute == screen.route
                    val animatedIconTint by animateColorAsState(
                        targetValue = if (isSelected) selectedTint else sargamColors.textSecondary,
                        animationSpec = spring(),
                        label = "tab_icon_tint"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(SargamSmallPillShape)
                            .background(
                                color = if (isSelected) sargamColors.glassSelectedPill else Color.Transparent,
                                shape = SargamSmallPillShape
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true, color = sargamColors.textPrimary),
                                onClick = { onNavigateToRoute(screen.route) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            screen.icon?.let { icon ->
                                Icon(
                                    imageVector = icon,
                                    contentDescription = screen.title,
                                    tint = animatedIconTint,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = screen.title,
                                color = if (isSelected) selectedTint else sargamColors.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Circular Search Button (R3-2: plain translucent fill, no blur)
        val isSearchSelected = currentRoute == Screen.Search.route || currentRoute?.startsWith("search") == true

        GlassSurface(
            shape = SargamCircleShape,
            backgroundColor = sargamColors.glassBackground,
            hazeState = null, // plain translucent fill (no blur) so max 2 live blur layers on screen
            reduceDynamicBlur = reduceDynamicBlur,
            modifier = Modifier
                .size(68.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = sargamColors.textPrimary),
                    onClick = { onNavigateToRoute(Screen.Search.createRoute()) }
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(if (isSearchSelected) sargamColors.glassSelectedPill else Color.Transparent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = if (isSearchSelected) selectedTint else sargamColors.textSecondary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
