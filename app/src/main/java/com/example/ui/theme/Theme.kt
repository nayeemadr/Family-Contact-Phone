package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LiquidDarkColorScheme =
  darkColorScheme(
    primary = PrimaryCyan,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerGlass,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryIce,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerGlass,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = TertiaryEmerald,
    onTertiary = OnTertiaryDark,
    error = ErrorCrimson,
    onError = OnErrorLight,
    background = DeepMidnightTop,
    onBackground = TextPrimary,
    surface = DeepMidnightCenter,
    onSurface = TextPrimary,
    surfaceVariant = PrimaryContainerGlass,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorderBright,
    outlineVariant = GlassBorderSoft,
  )

private val LiquidShapes =
  Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
  )

@Composable
fun SipDialerTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = LiquidDarkColorScheme,
    typography = SipDialerTypography,
    shapes = LiquidShapes,
    content = content,
  )
}
