package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MovieBoxDarkScheme = darkColorScheme(
    primary = CinemaRed,
    onPrimary = TitaniumText,
    primaryContainer = CinemaRedContainer,
    onPrimaryContainer = CinemaRedBright,
    secondary = CharcoalHighest,
    onSecondary = TitaniumText,
    secondaryContainer = CharcoalElevated,
    onSecondaryContainer = SilverText,
    tertiary = StatusBlue,
    onTertiary = ObsidianBlack,
    tertiaryContainer = StatusBlueContainer,
    onTertiaryContainer = StatusBlue,
    background = ObsidianBlack,
    onBackground = TitaniumText,
    surface = CharcoalSurface,
    onSurface = TitaniumText,
    surfaceVariant = CharcoalElevated,
    onSurfaceVariant = SilverText,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = CharcoalElevated,
    surfaceContainerHigh = CharcoalHighest,
    surfaceContainerHighest = Color(0xFF2B3042),
    outline = CharcoalBorder,
    outlineVariant = Color(0xFF1F2330),
    error = StatusError,
    onError = TitaniumText,
    errorContainer = StatusErrorContainer,
    onErrorContainer = StatusError
)

private fun Color(value: Long) = androidx.compose.ui.graphics.Color(value)

val MovieBoxShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MovieBoxAdminTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MovieBoxDarkScheme,
        typography = Typography,
        shapes = MovieBoxShapes,
        content = content
    )
}
