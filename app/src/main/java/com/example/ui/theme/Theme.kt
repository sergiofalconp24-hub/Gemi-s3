package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class GemiExtendedColors(
  val background: Color,
  val drawerBackground: Color,
  val composerBg: Color,
  val composerBorder: Color,
  val textPrimary: Color,
  val iconTint: Color,
  val mutedPlaceholder: Color,
  val activeChipBg: Color,
  val activeChipBorder: Color,
  val activeChipText: Color,
  val inactiveChipBg: Color,
  val inactiveChipBorder: Color,
  val inactiveChipText: Color,
  val userBubbleBg: Color,
  val cardBg: Color,
  val cardBorder: Color,
  val homeIndicator: Color,
  val brandBlue: Color,
)

private val DarkExtended =
  GemiExtendedColors(
    background = DarkBackground,
    drawerBackground = Color(0xFF111111),
    composerBg = DarkComposerBg,
    composerBorder = DarkComposerBorder,
    textPrimary = DarkTextPrimary,
    iconTint = DarkIconTint,
    mutedPlaceholder = DarkMutedPlaceholder,
    activeChipBg = DarkActiveChipBg,
    activeChipBorder = DarkActiveChipBorder,
    activeChipText = DarkActiveChipText,
    inactiveChipBg = Color(0xFF141414),
    inactiveChipBorder = Color(0xFF2A2A2A),
    inactiveChipText = Color(0xFFA0A0A0),
    userBubbleBg = Color(0xFF1E1E1E),
    cardBg = Color(0xFF14161A),
    cardBorder = Color(0xFF262A33),
    homeIndicator = DarkHomeIndicator,
    brandBlue = BrandBlue,
  )

private val LightExtended =
  GemiExtendedColors(
    background = LightBackground,
    drawerBackground = LightSurface,
    composerBg = LightComposerBg,
    composerBorder = LightComposerBorder,
    textPrimary = LightTextPrimary,
    iconTint = LightIconTint,
    mutedPlaceholder = LightMutedPlaceholder,
    activeChipBg = LightActiveChipBg,
    activeChipBorder = LightActiveChipBorder,
    activeChipText = LightActiveChipText,
    inactiveChipBg = Color(0xFFEBECEF),
    inactiveChipBorder = Color(0xFFD4D8DF),
    inactiveChipText = Color(0xFF5A606D),
    userBubbleBg = Color(0xFFE7ECF5),
    cardBg = LightSurface,
    cardBorder = Color(0xFFDCDFE5),
    homeIndicator = LightHomeIndicator,
    brandBlue = BrandBlue,
  )

val LocalGemiColors = staticCompositionLocalOf { DarkExtended }

private val GemiDarkScheme =
  darkColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkComposerBg,
    onSurfaceVariant = DarkMutedPlaceholder,
    outline = DarkComposerBorder,
  )

private val GemiLightScheme =
  lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightComposerBg,
    onSurfaceVariant = LightMutedPlaceholder,
    outline = LightComposerBorder,
  )

@Composable
fun GemiS3Theme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val extended = if (darkTheme) DarkExtended else LightExtended
  val scheme = if (darkTheme) GemiDarkScheme else GemiLightScheme
  CompositionLocalProvider(LocalGemiColors provides extended) {
    MaterialTheme(colorScheme = scheme, typography = Typography, content = content)
  }
}
