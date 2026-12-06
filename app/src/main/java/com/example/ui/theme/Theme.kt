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
  val isGlass: Boolean = false,
  val glassHighlight: Color = Color.Transparent,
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
    isGlass = false,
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
    isGlass = false,
  )

private val DarkGlassExtended =
  GemiExtendedColors(
    background = Color(0xFF07090E),
    drawerBackground = Color(0xF210141D),
    composerBg = Color(0xD9171C28),
    composerBorder = Color(0x3D7297D6),
    textPrimary = DarkTextPrimary,
    iconTint = DarkIconTint,
    mutedPlaceholder = Color(0xFF8692A6),
    activeChipBg = Color(0x404B7BEC),
    activeChipBorder = Color(0x804B7BEC),
    activeChipText = Color(0xFF8AB4F8),
    inactiveChipBg = Color(0x2E252D3D),
    inactiveChipBorder = Color(0x33FFFFFF),
    inactiveChipText = Color(0xFFBAC5D6),
    userBubbleBg = Color(0xD01E273B),
    cardBg = Color(0xC4141924),
    cardBorder = Color(0x29FFFFFF),
    homeIndicator = Color(0xFF5A6678),
    brandBlue = BrandBlue,
    isGlass = true,
    glassHighlight = Color(0x2EFFFFFF),
  )

private val LightGlassExtended =
  GemiExtendedColors(
    background = Color(0xFFE1E7F1),
    drawerBackground = Color(0xF2F3F6FB),
    composerBg = Color(0xEAF6F8FC),
    composerBorder = Color(0x99FFFFFF),
    textPrimary = LightTextPrimary,
    iconTint = LightIconTint,
    mutedPlaceholder = Color(0xFF4C5563),
    activeChipBg = Color(0x334B7BEC),
    activeChipBorder = Color(0x664B7BEC),
    activeChipText = Color(0xFF1A56DB),
    inactiveChipBg = Color(0x8FDDE5F1),
    inactiveChipBorder = Color(0x99FFFFFF),
    inactiveChipText = Color(0xFF3C4553),
    userBubbleBg = Color(0xF0E8EFF9),
    cardBg = Color(0xEDF7FAFF),
    cardBorder = Color(0xA6C2CDDF),
    homeIndicator = Color(0xFF9CA3AF),
    brandBlue = BrandBlue,
    isGlass = true,
    glassHighlight = Color(0x66FFFFFF),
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
  glassEffect: Boolean = false,
  content: @Composable () -> Unit,
) {
  val extended =
    when {
      glassEffect && darkTheme -> DarkGlassExtended
      glassEffect && !darkTheme -> LightGlassExtended
      darkTheme -> DarkExtended
      else -> LightExtended
    }
  val scheme = if (darkTheme) GemiDarkScheme else GemiLightScheme
  CompositionLocalProvider(LocalGemiColors provides extended) {
    MaterialTheme(colorScheme = scheme, typography = Typography, content = content)
  }
}
