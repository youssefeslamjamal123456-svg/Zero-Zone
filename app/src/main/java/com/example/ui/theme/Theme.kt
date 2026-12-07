package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ZoneZeroColorScheme = darkColorScheme(
    primary = AmberGold,
    onPrimary = Color(0xFF14120A),
    primaryContainer = Color(0xFF3E2C08),
    onPrimaryContainer = AmberGold,
    secondary = TacticalTeal,
    onSecondary = Color(0xFF061F1C),
    secondaryContainer = Color(0xFF123632),
    onSecondaryContainer = TacticalTeal,
    tertiary = TacticalCrimson,
    onTertiary = Color.White,
    background = TacticalBg,
    onBackground = TextPrimary,
    surface = TacticalSurface,
    onSurface = TextPrimary,
    surfaceVariant = TacticalSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle,
    error = TacticalCrimson,
    onError = Color.White
)

private val ZoneZeroShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun ZoneZeroTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ZoneZeroColorScheme,
        typography = Typography,
        shapes = ZoneZeroShapes,
        content = content
    )
}
