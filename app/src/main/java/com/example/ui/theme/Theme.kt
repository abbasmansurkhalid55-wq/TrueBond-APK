package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val TrueBondLightColorScheme = lightColorScheme(
    primary = TrueBondRed,
    onPrimary = PureWhite,
    primaryContainer = TrueBondRedSoft,
    onPrimaryContainer = TrueBondRedDeep,
    secondary = TrueBondRedDark,
    onSecondary = PureWhite,
    secondaryContainer = TrueBondRedTint,
    onSecondaryContainer = TrueBondRedDark,
    tertiary = TrueBondRed,
    onTertiary = PureWhite,
    background = PureWhite,
    onBackground = TextPrimary,
    surface = PureWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceGray,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = WarmWhite,
    surfaceContainer = SurfaceGray,
    surfaceContainerHigh = ColorTokens.CardHigh,
    outline = TrueBondRedBorder,
    outlineVariant = DividerSubtle,
    error = TrueBondRedDark,
    onError = PureWhite
)

private val TrueBondDarkColorScheme = darkColorScheme(
    primary = TrueBondRedLight,
    onPrimary = PureWhite,
    primaryContainer = TrueBondRedDeep,
    onPrimaryContainer = PureWhite,
    secondary = TrueBondRed,
    onSecondary = PureWhite,
    secondaryContainer = Color(0xFF2E1619),
    onSecondaryContainer = Color(0xFFFFDADE),
    background = Color(0xFF121011),
    onBackground = PureWhite,
    surface = Color(0xFF1C191A),
    onSurface = PureWhite,
    surfaceVariant = Color(0xFF282224),
    onSurfaceVariant = Color(0xFFD6CCCE),
    surfaceContainerLowest = Color(0xFF121011),
    surfaceContainerLow = Color(0xFF191516),
    surfaceContainer = Color(0xFF221D1E),
    surfaceContainerHigh = Color(0xFF2C2527),
    outline = TrueBondRedBorder,
    outlineVariant = Color(0xFF332B2E),
    error = TrueBondRedLight,
    onError = PureWhite
)

private object ColorTokens {
    val CardHigh = Color(0xFFF1EBEC)
}

val TrueBondShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TrueBondTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) TrueBondDarkColorScheme else TrueBondLightColorScheme,
        typography = TrueBondTypography,
        shapes = TrueBondShapes,
        content = content
    )
}
