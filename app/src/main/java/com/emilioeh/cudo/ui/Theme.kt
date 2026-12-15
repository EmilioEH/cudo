@file:OptIn(ExperimentalTextApi::class)

package com.emilioeh.cudo.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.emilioeh.cudo.R
import com.emilioeh.cudo.model.BoardColors

object Brand {
    val Ink = Color(0xFF1C1B29)
    val Paper = Color(0xFFF4F3EF)
    val White = Color(0xFFFFFFFF)
    val Violet = Color(0xFF5B4BFF)
    val VioletSoft = Color(0xFFE6E3FF)
    val Night = Color(0xFF17161F)
    val NightCard = Color(0xFF24232F)
    val NightRaised = Color(0xFF2E2D3B)
    val VioletNight = Color(0xFF9D93FF)

    val Yellow = Color(0xFFFFE45C)
    val Coral = Color(0xFFFF5A4E)
    val Mint = Color(0xFF2ED3A0)
    val Sky = Color(0xFF3AA8FF)
    val Pink = Color(0xFFFF6FB5)

    private val boardColors = listOf(Yellow, Coral, Violet, Mint, Sky, Pink)
    fun boardColor(index: Int) = boardColors[Math.floorMod(index, BoardColors.COUNT)]
}

/** Colors for the board canvas, which aren't part of the Material color scheme. */
@Immutable
data class CanvasColors(
    val background: Color,
    val dot: Color,
    val chrome: Color,
    val chromeContent: Color,
    val chromeBorder: Color,
)

private val LightCanvas = CanvasColors(
    background = Brand.Paper,
    dot = Color(0xFFC4C1B8),
    chrome = Brand.White,
    chromeContent = Brand.Ink,
    chromeBorder = Color(0x141C1B29),
)

private val DarkCanvas = CanvasColors(
    background = Brand.Night,
    dot = Color(0xFF3D3C4C),
    chrome = Brand.NightCard,
    chromeContent = Brand.Paper,
    chromeBorder = Color(0x22FFFFFF),
)

val LocalCanvasColors = staticCompositionLocalOf { LightCanvas }

private fun fredoka(weight: Int) = Font(
    R.font.fredoka,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Fredoka = FontFamily(fredoka(400), fredoka(500), fredoka(600), fredoka(700))

private fun TextStyle.f(weight: FontWeight) = copy(fontFamily = Fredoka, fontWeight = weight)

private val base = Typography()
private val AppTypography = base.copy(
    displaySmall = base.displaySmall.f(FontWeight.Bold),
    headlineLarge = base.headlineLarge.f(FontWeight.Bold),
    headlineMedium = base.headlineMedium.f(FontWeight.Bold),
    headlineSmall = base.headlineSmall.f(FontWeight.SemiBold),
    titleLarge = base.titleLarge.f(FontWeight.SemiBold),
    titleMedium = base.titleMedium.f(FontWeight.SemiBold),
    titleSmall = base.titleSmall.f(FontWeight.SemiBold),
    labelLarge = base.labelLarge.f(FontWeight.SemiBold),
)

private val Light = lightColorScheme(
    primary = Brand.Violet,
    onPrimary = Brand.White,
    primaryContainer = Brand.VioletSoft,
    onPrimaryContainer = Brand.Ink,
    secondary = Brand.Coral,
    onSecondary = Brand.White,
    background = Brand.Paper,
    onBackground = Brand.Ink,
    surface = Brand.White,
    onSurface = Brand.Ink,
    surfaceVariant = Color(0xFFECEAE4),
    onSurfaceVariant = Color(0xFF5C5A6B),
    surfaceContainerLowest = Brand.White,
    surfaceContainerLow = Brand.White,
    surfaceContainer = Brand.White,
    surfaceContainerHigh = Brand.White,
    surfaceContainerHighest = Color(0xFFECEAE4),
    outline = Color(0x591C1B29),
    outlineVariant = Color(0x1F1C1B29),
    inverseSurface = Brand.Ink,
    inverseOnSurface = Brand.Paper,
    inversePrimary = Brand.VioletNight,
)

private val Dark = darkColorScheme(
    primary = Brand.VioletNight,
    onPrimary = Brand.Ink,
    primaryContainer = Color(0xFF3A3170),
    onPrimaryContainer = Brand.Paper,
    secondary = Brand.Coral,
    onSecondary = Brand.Ink,
    background = Brand.Night,
    onBackground = Brand.Paper,
    surface = Brand.NightCard,
    onSurface = Brand.Paper,
    surfaceVariant = Brand.NightRaised,
    onSurfaceVariant = Color(0xFFB9B7C6),
    surfaceContainerLowest = Brand.NightCard,
    surfaceContainerLow = Brand.NightCard,
    surfaceContainer = Brand.NightCard,
    surfaceContainerHigh = Brand.NightRaised,
    surfaceContainerHighest = Brand.NightRaised,
    outline = Color(0x59FFFFFF),
    outlineVariant = Color(0x22FFFFFF),
    inverseSurface = Brand.Paper,
    inverseOnSurface = Brand.Ink,
    inversePrimary = Brand.Violet,
)

@Composable
fun CudoTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalCanvasColors provides if (dark) DarkCanvas else LightCanvas) {
        MaterialTheme(
            colorScheme = if (dark) Dark else Light,
            typography = AppTypography,
            content = content,
        )
    }
}
