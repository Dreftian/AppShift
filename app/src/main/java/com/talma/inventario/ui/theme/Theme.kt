package com.talma.inventario.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.talma.inventario.ui.settings.AppThemeMode

data class TalmaExtendedColors(
    val isDark: Boolean,
    val topBar: Color,
    val bottomBar: Color,
    val accent: Color,
    val damageText: Color,
    val damageBg: Color,
    val goodText: Color,
    val goodBg: Color,
    val divider: Color,
    val border: Color,
)

private val LightExtended = TalmaExtendedColors(
    isDark = false,
    topBar = TalmaIndigo,
    bottomBar = TalmaIndigo,
    accent = TalmaIndigo,
    damageText = DamageRed,
    damageBg = DamageRedSoft,
    goodText = GoodGreen,
    goodBg = GoodGreenSoft,
    divider = DividerGray,
    border = BorderGray,
)

private val DarkExtended = TalmaExtendedColors(
    isDark = true,
    topBar = DarkTopBar,
    bottomBar = DarkTopBar,
    accent = Color(0xFF8C88FF),
    damageText = DamageRedDark,
    damageBg = DamageRedNightSoft,
    goodText = GoodGreenDark,
    goodBg = GoodGreenNightSoft,
    divider = DarkDivider,
    border = DarkBorder,
)

val LocalTalmaColors = staticCompositionLocalOf { LightExtended }

val TalmaColors: TalmaExtendedColors
    @Composable @ReadOnlyComposable get() = LocalTalmaColors.current

private val TalmaLightColors = lightColorScheme(
    primary = TalmaIndigo,
    onPrimary = Color.White,
    primaryContainer = TalmaIndigoSoft,
    onPrimaryContainer = TalmaIndigoDark,
    secondary = TalmaGreen,
    onSecondary = Color.White,
    secondaryContainer = TalmaGreenSoft,
    onSecondaryContainer = Color(0xFF214A0A),
    background = SurfaceWhite,
    onBackground = TextPrimary,
    surface = SurfaceWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceGray,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = SurfaceGray,
    surfaceContainerHigh = Color(0xFFF0F1F6),
    surfaceContainerHighest = Color(0xFFE7E8F0),
    surfaceContainerLow = Color(0xFFFAFAFC),
    outline = BorderGray,
    outlineVariant = DividerGray,
    error = DamageRed,
    onError = Color.White,
    errorContainer = DamageRedSoft,
    onErrorContainer = DamageRed,
)

private val TalmaDarkColors = darkColorScheme(
    primary = Color(0xFF8C88FF),
    onPrimary = Color(0xFF0E0B38),
    primaryContainer = TalmaIndigoNightContainer,
    onPrimaryContainer = Color(0xFFE2E0FF),
    secondary = Color(0xFF88D158),
    onSecondary = Color(0xFF142A06),
    secondaryContainer = GoodGreenNightSoft,
    onSecondaryContainer = Color(0xFFC8F0AC),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = Color(0xFF252B40),
    surfaceContainerHighest = Color(0xFF2D344C),
    surfaceContainerLow = Color(0xFF131622),
    outline = DarkBorder,
    outlineVariant = DarkDivider,
    error = DamageRedDark,
    onError = Color(0xFF3E0A0C),
    errorContainer = DamageRedNightSoft,
    onErrorContainer = Color(0xFFFFB4B4),
)

@Composable
fun TalmaInventarioTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val extended = if (dark) DarkExtended else LightExtended
    val scheme = if (dark) TalmaDarkColors else TalmaLightColors
    CompositionLocalProvider(LocalTalmaColors provides extended) {
        MaterialTheme(
            colorScheme = scheme,
            typography = TalmaTypography,
            content = content,
        )
    }
}
