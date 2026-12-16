package com.ak.sparrow.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val SparrowShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),   // rounded-sm
    small = RoundedCornerShape(12.dp),       // rounded DEFAULT
    medium = RoundedCornerShape(16.dp),      // rounded-md
    large = RoundedCornerShape(20.dp),       // rounded-lg
    extraLarge = RoundedCornerShape(24.dp),  // rounded-xl
)

object SparrowSpacing {
    val gutterXs = 4.dp
    val gutterSm = 8.dp
    val gutterMd = 12.dp
    val gutterLg = 16.dp
    val gutterXl = 20.dp
    val section = 24.dp
    val pageMargin = 20.dp
}

object SparrowMotion {
    const val STATE_CHANGE_MS = 150
    const val SURFACE_ENTER_MS = 250
    const val SURFACE_EXIT_MS = 150
}
