package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class TaxiColors(
    val background: Color,
    val cardSurface: Color,
    val cardTonal: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val accentYellow: Color,
    val onAccentYellow: Color,
    val accentBlue: Color,
    val inactiveBar: Color,
    val trendPositive: Color,
    val trendNegative: Color,
    val divider: Color,
    val segmentBackground: Color,
    val segmentSelected: Color,
    val isDark: Boolean
)

val LightTaxiColors = TaxiColors(
    background = LightBackground,
    cardSurface = LightCardSurface,
    cardTonal = LightCardTonal,
    primaryText = LightPrimaryText,
    secondaryText = LightSecondaryText,
    accentYellow = LightAccentYellow,
    onAccentYellow = LightOnAccentYellow,
    accentBlue = LightAccentBlue,
    inactiveBar = LightInactiveBar,
    trendPositive = LightTrendPositive,
    trendNegative = LightTrendNegative,
    divider = LightDivider,
    segmentBackground = LightSegmentBg,
    segmentSelected = LightSegmentSelected,
    isDark = false
)

val DarkTaxiColors = TaxiColors(
    background = DarkBackground,
    cardSurface = DarkCardSurface,
    cardTonal = DarkCardTonal,
    primaryText = DarkPrimaryText,
    secondaryText = DarkSecondaryText,
    accentYellow = DarkAccentYellow,
    onAccentYellow = DarkOnAccentYellow,
    accentBlue = DarkAccentBlue,
    inactiveBar = DarkInactiveBar,
    trendPositive = DarkTrendPositive,
    trendNegative = DarkTrendNegative,
    divider = DarkDivider,
    segmentBackground = DarkSegmentBg,
    segmentSelected = DarkSegmentSelected,
    isDark = true
)

val LocalTaxiColors = staticCompositionLocalOf { LightTaxiColors }

private val LightM3ColorScheme = lightColorScheme(
    primary = LightAccentBlue,
    onPrimary = Color.White,
    secondary = LightAccentYellow,
    onSecondary = LightOnAccentYellow,
    background = LightBackground,
    onBackground = LightPrimaryText,
    surface = LightCardSurface,
    onSurface = LightPrimaryText,
    surfaceVariant = LightCardTonal,
    onSurfaceVariant = LightSecondaryText,
    error = LightTrendNegative,
    onError = Color.White,
    outline = LightDivider
)

private val DarkM3ColorScheme = darkColorScheme(
    primary = DarkAccentBlue,
    onPrimary = Color(0xFF101324),
    secondary = DarkAccentYellow,
    onSecondary = DarkOnAccentYellow,
    background = DarkBackground,
    onBackground = DarkPrimaryText,
    surface = DarkCardSurface,
    onSurface = DarkPrimaryText,
    surfaceVariant = DarkCardTonal,
    onSurfaceVariant = DarkSecondaryText,
    error = DarkTrendNegative,
    onError = Color.White,
    outline = DarkDivider
)

object TaxiTheme {
    val colors: TaxiColors
        @Composable get() = LocalTaxiColors.current
}

@Composable
fun TaxiTrackerTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val taxiColors = if (darkTheme) DarkTaxiColors else LightTaxiColors
    val m3Scheme = if (darkTheme) DarkM3ColorScheme else LightM3ColorScheme

    CompositionLocalProvider(LocalTaxiColors provides taxiColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = TaxiTypography,
            content = content
        )
    }
}
