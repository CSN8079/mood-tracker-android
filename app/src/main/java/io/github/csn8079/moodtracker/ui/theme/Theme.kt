package io.github.csn8079.moodtracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.csn8079.moodtracker.domain.model.MoodLevel

// 两套色板的色值均由 Material 3 色彩系统按种子色 #5B5BD6 计算，保证各前景/背景组合的对比度达标。

private val LightColors = lightColorScheme(
    primary = Color(0xFF4E4EC9),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2DFFF),
    onPrimaryContainer = Color(0xFF0A006B),
    secondary = Color(0xFF5D5C72),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E0F9),
    onSecondaryContainer = Color(0xFF1A1A2C),
    tertiary = Color(0xFF795369),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8EB),
    onTertiaryContainer = Color(0xFF2F1124),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFFFBFE),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFBFE),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFE4E1EC),
    onSurfaceVariant = Color(0xFF47464F),
    outline = Color(0xFF777680),
    outlineVariant = Color(0xFFC8C5D0),
    inverseSurface = Color(0xFF313034),
    inverseOnSurface = Color(0xFFF3EFF4),
    inversePrimary = Color(0xFFC1C1FF),
    surfaceDim = Color(0xFFDCD9DE),
    surfaceBright = Color(0xFFFFFBFE),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F2F7),
    surfaceContainer = Color(0xFFF0EDF1),
    surfaceContainerHigh = Color(0xFFEBE7EC),
    surfaceContainerHighest = Color(0xFFE5E1E6),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFC1C1FF),
    onPrimary = Color(0xFF1B119B),
    primaryContainer = Color(0xFF3533B0),
    onPrimaryContainer = Color(0xFFE2DFFF),
    secondary = Color(0xFFC6C4DD),
    onSecondary = Color(0xFF2F2F42),
    secondaryContainer = Color(0xFF454559),
    onSecondaryContainer = Color(0xFFE2E0F9),
    tertiary = Color(0xFFE9B9D3),
    onTertiary = Color(0xFF46263A),
    tertiaryContainer = Color(0xFF5F3C51),
    onTertiaryContainer = Color(0xFFFFD8EB),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF1C1B1F),
    onBackground = Color(0xFFE5E1E6),
    surface = Color(0xFF1C1B1F),
    onSurface = Color(0xFFE5E1E6),
    surfaceVariant = Color(0xFF47464F),
    onSurfaceVariant = Color(0xFFC8C5D0),
    outline = Color(0xFF918F9A),
    outlineVariant = Color(0xFF47464F),
    inverseSurface = Color(0xFFE5E1E6),
    inverseOnSurface = Color(0xFF313034),
    inversePrimary = Color(0xFF4E4EC9),
    surfaceDim = Color(0xFF131316),
    surfaceBright = Color(0xFF3A393C),
    surfaceContainerLowest = Color(0xFF0E0E11),
    surfaceContainerLow = Color(0xFF1C1B1F),
    surfaceContainer = Color(0xFF201F23),
    surfaceContainerHigh = Color(0xFF2A292D),
    surfaceContainerHighest = Color(0xFF353438),
)

// 中文正文比拉丁字母更需要行间呼吸感，在默认字号上略微放宽行高
private val baseTypography = Typography()

val AppTypography = Typography(
    headlineMedium = baseTypography.headlineMedium.copy(fontWeight = FontWeight.Bold),
    titleLarge = baseTypography.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = baseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = baseTypography.bodyLarge.copy(lineHeight = 26.sp),
    bodyMedium = baseTypography.bodyMedium.copy(lineHeight = 22.sp),
)

/** 标题文字样式，供需要单独指定 TextStyle 的地方复用。 */
val TitleStyle: TextStyle get() = AppTypography.titleMedium

/** 五个心情等级的颜色：从暖红（很差）过渡到青绿（很好）。 */
fun MoodLevel.tint(dark: Boolean): Color = when (this) {
    MoodLevel.AWFUL -> if (dark) Color(0xFFF28B82) else Color(0xFFDD5A5F)
    MoodLevel.LOW -> if (dark) Color(0xFFF6B26B) else Color(0xFFEC9A4E)
    MoodLevel.NEUTRAL -> if (dark) Color(0xFFFDD663) else Color(0xFFE2BE3F)
    MoodLevel.GOOD -> if (dark) Color(0xFF81C995) else Color(0xFF5FB56A)
    MoodLevel.GREAT -> if (dark) Color(0xFF5BB8B0) else Color(0xFF2E9F98)
}

@Composable
fun MoodLevel.tint(): Color = tint(dark = isSystemInDarkTheme())

@Composable
fun MoodTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
