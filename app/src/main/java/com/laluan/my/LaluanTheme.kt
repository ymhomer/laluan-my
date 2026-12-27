package com.laluan.my

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val DayColors = lightColorScheme(
    primary = Color(0xFF1765C2),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7E8FF),
    onPrimaryContainer = Color(0xFF082F60),
    secondary = Color(0xFF405E86),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD7E8FF),
    onSecondaryContainer = Color(0xFF082F60),
    tertiary = Color(0xFF535E78),
    tertiaryContainer = Color(0xFFE2E8F5),
    onTertiaryContainer = Color(0xFF24314C),
    surface = Color(0xFFF9FBFD),
    surfaceContainerLow = Color(0xFFF2F6FA),
    surfaceContainer = Color(0xFFEAF0F6),
    surfaceContainerHigh = Color(0xFFE3EBF4),
    surfaceContainerHighest = Color(0xFFDAE4EF),
    background = Color(0xFFF3F6FA),
    surfaceVariant = Color(0xFFE8EEF5),
    onSurface = Color(0xFF14283C),
    onSurfaceVariant = Color(0xFF42566A),
    outline = Color(0xFF728398),
    outlineVariant = Color(0xFFC6D2DF)
)

private val NightColors = darkColorScheme(
    primary = Color(0xFF9AC8FF),
    onPrimary = Color(0xFF003260),
    primaryContainer = Color(0xFF244C74),
    onPrimaryContainer = Color(0xFFD7E8FF),
    secondary = Color(0xFFB0C9E8),
    onSecondary = Color(0xFF183754),
    secondaryContainer = Color(0xFF244C74),
    onSecondaryContainer = Color(0xFFD7E8FF),
    tertiary = Color(0xFFBAC7E2),
    tertiaryContainer = Color(0xFF344159),
    onTertiaryContainer = Color(0xFFE2E8F5),
    surface = Color(0xFF182B3B),
    surfaceContainerLow = Color(0xFF1B3041),
    surfaceContainer = Color(0xFF213748),
    surfaceContainerHigh = Color(0xFF294052),
    surfaceContainerHighest = Color(0xFF30485A),
    background = Color(0xFF102332),
    surfaceVariant = Color(0xFF344B5D),
    onSurface = Color(0xFFE6EFF7),
    onSurfaceVariant = Color(0xFFC0CFDE),
    outline = Color(0xFF8B9FB2),
    outlineVariant = Color(0xFF42596C)
)

private val LaluanShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

private val BaseTypography = Typography()
private val LaluanTypography = BaseTypography.copy(
    headlineLarge = BaseTypography.headlineLarge.copy(fontWeight = FontWeight.Bold),
    headlineMedium = BaseTypography.headlineMedium.copy(fontWeight = FontWeight.Bold),
    titleLarge = BaseTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = BaseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = BaseTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LaluanTheme(night: Boolean, content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = if (night) NightColors else DayColors,
        shapes = LaluanShapes,
        typography = LaluanTypography,
        content = content
    )
}
