package org.ghumighumi.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF285B4D), onPrimary = Color.White, primaryContainer = Color(0xFFD4EADD),
    onPrimaryContainer = Color(0xFF113B30), secondary = Color(0xFFA14D31),
    secondaryContainer = Color(0xFFFFDBCC), onSecondaryContainer = Color(0xFF3C180A),
    background = Color(0xFFF8F9F3), onBackground = Color(0xFF191D19),
    surface = Color(0xFFF8F9F3), onSurface = Color(0xFF191D19), onSurfaceVariant = Color(0xFF404943),
    surfaceContainerLow = Color(0xFFFFFFFF), surfaceContainer = Color(0xFFECEFE7),
    surfaceContainerHigh = Color(0xFFE4EAE1),
    surfaceVariant = Color(0xFFE4EAE1), outlineVariant = Color(0xFFBFCBC0),
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF9BD5BB), onPrimary = Color(0xFF003828),
    primaryContainer = Color(0xFF17493B), onPrimaryContainer = Color(0xFFB7F1D5),
    secondary = Color(0xFFFFB59A), secondaryContainer = Color(0xFF78341D),
    onSecondaryContainer = Color(0xFFFFDBCC),
    background = Color(0xFF111914), onBackground = Color(0xFFE0E5DD),
    surface = Color(0xFF111914), onSurface = Color(0xFFE0E5DD), onSurfaceVariant = Color(0xFFBFCBC0),
    surfaceContainerLow = Color(0xFF19231C), surfaceContainer = Color(0xFF202B23),
    surfaceContainerHigh = Color(0xFF2A352D),
    surfaceVariant = Color(0xFF3F4941), outlineVariant = Color(0xFF3F4941),
)
private val GuideShapes = Shapes(
    small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(32.dp),
)
private val BaseTypography = Typography()
private val GuideTypography = BaseTypography.copy(
    headlineMedium = BaseTypography.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineSmall = BaseTypography.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = BaseTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = BaseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
    bodyMedium = BaseTypography.bodyMedium.copy(fontSize = 16.sp, lineHeight = 24.sp),
    bodySmall = BaseTypography.bodySmall.copy(fontSize = 16.sp, lineHeight = 24.sp),
    labelLarge = BaseTypography.labelLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = BaseTypography.labelMedium.copy(fontSize = 16.sp, lineHeight = 20.sp),
    labelSmall = BaseTypography.labelSmall.copy(fontSize = 16.sp, lineHeight = 20.sp),
)

@Composable
internal fun GuideTheme(mode: String, content: @Composable () -> Unit) {
    val dark = useDarkTheme(mode, isSystemInDarkTheme())
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors,
        typography = GuideTypography, shapes = GuideShapes, content = content)
}
