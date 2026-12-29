package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val KitsuneDarkColorScheme = darkColorScheme(
    primary = NeonRed,
    onPrimary = TextPrimary,
    primaryContainer = NeonRedDeep,
    onPrimaryContainer = TextPrimary,
    secondary = TechOrange,
    onSecondary = VoidBlack,
    secondaryContainer = TechOrangeSoft,
    onSecondaryContainer = TextPrimary,
    tertiary = ElectricBlue,
    onTertiary = VoidBlack,
    tertiaryContainer = ElectricBlueSoft,
    onTertiaryContainer = TextPrimary,
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = CarbonPanel,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    outlineVariant = HairlineSubtle,
    error = NeonRed,
    onError = TextPrimary
)

val KitsuneShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun KitsuneXRTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = KitsuneDarkColorScheme,
        typography = Typography,
        shapes = KitsuneShapes,
        content = content
    )
}
