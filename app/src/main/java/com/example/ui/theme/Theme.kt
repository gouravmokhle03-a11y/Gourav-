package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val SchoolLightColorScheme = lightColorScheme(
    primary = Navy900,
    onPrimary = PureWhite,
    primaryContainer = LightBlue100,
    onPrimaryContainer = Navy900,
    secondary = RoyalBlue,
    onSecondary = PureWhite,
    secondaryContainer = LightBlue50,
    onSecondaryContainer = Navy800,
    tertiary = SkyAccent,
    onTertiary = Navy950,
    tertiaryContainer = LightBlue200,
    onTertiaryContainer = Navy900,
    background = IceSurface,
    onBackground = InkNavy,
    surface = PureWhite,
    onSurface = InkNavy,
    surfaceVariant = LightBlue50,
    onSurfaceVariant = SlateText,
    outline = OutlineBlue,
    error = DangerRed,
    onError = PureWhite,
    errorContainer = DangerContainer,
    onErrorContainer = DangerRed
)

private val SchoolDarkColorScheme = darkColorScheme(
    primary = SkyAccent,
    onPrimary = Navy950,
    primaryContainer = Navy800,
    onPrimaryContainer = LightBlue100,
    secondary = LightBlue200,
    onSecondary = Navy950,
    secondaryContainer = Navy700,
    onSecondaryContainer = PureWhite,
    tertiary = SkyAccent,
    onTertiary = Navy950,
    background = Navy950,
    onBackground = PureWhite,
    surface = Navy900,
    onSurface = PureWhite,
    surfaceVariant = Navy800,
    onSurfaceVariant = LightBlue200,
    outline = Navy700,
    error = DangerContainer,
    onError = DangerRed,
    errorContainer = DangerRed,
    onErrorContainer = PureWhite
)

@Composable
fun SchoolCallAiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) SchoolDarkColorScheme else SchoolLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SchoolTypography,
        content = content
    )
}
