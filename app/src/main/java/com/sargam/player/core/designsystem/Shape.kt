package com.sargam.player.core.designsystem

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Sargam Shape System.
 *
 * Prominent, generous 28dp-32dp rounded corners give cards and album sleeves
 * a tactile, organic "pebble/squircle" aesthetic. Navigation bars and buttons
 * use full pills or circular shapes.
 */
val SargamCardShape = RoundedCornerShape(28.dp)
val SargamLargeCardShape = RoundedCornerShape(32.dp)
val SargamPillShape = RoundedCornerShape(percent = 50)
val SargamSmallPillShape = RoundedCornerShape(16.dp)
val SargamCircleShape = CircleShape

val SargamShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = SargamCardShape,
    extraLarge = SargamLargeCardShape
)
