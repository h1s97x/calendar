package com.zenkit.calendar.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.domain.event.EventCategory
import com.zenkit.common.designsystem.ZenKitTheme

/**
 * 日历自己的色板：以图标主色红（#F0555C）为强调色，向 ColorOS 17 的浅灰底 + 纯白大圆角卡片靠拢。
 * 仍嵌套在 [ZenKitTheme] 内，继承共享层的圆角与基础语义；只在 App 内覆盖更细的容器层级与明暗色。
 */
internal object CalendarPalette {
    // 亮色
    val LightPrimary = Color(0xFFF0555C)
    val LightOnPrimary = Color(0xFFFFFFFF)
    val LightPrimaryContainer = Color(0xFFFFE4E5)
    val LightOnPrimaryContainer = Color(0xFF7A1B21)
    val LightSecondary = Color(0xFF5E6B85)
    val LightOnSecondary = Color(0xFFFFFFFF)
    val LightSecondaryContainer = Color(0xFFE7EAF1)
    val LightOnSecondaryContainer = Color(0xFF242C3D)
    val LightTertiary = Color(0xFF2E9E8F)
    val LightOnTertiary = Color(0xFFFFFFFF)
    val LightTertiaryContainer = Color(0xFFD6F2ED)
    val LightOnTertiaryContainer = Color(0xFF0C4A43)
    val LightBackground = Color(0xFFF2F3F5)
    val LightOnBackground = Color(0xFF17181B)
    val LightSurface = Color(0xFFFFFFFF)
    val LightOnSurface = Color(0xFF17181B)
    val LightSurfaceVariant = Color(0xFFEDEEF2)
    val LightOnSurfaceVariant = Color(0xFF81848D)
    val LightOutline = Color(0xFFC5C7CE)
    val LightOutlineVariant = Color(0xFFE6E7EB)
    val LightError = Color(0xFFE5484D)
    val LightOnError = Color(0xFFFFFFFF)
    val LightErrorContainer = Color(0xFFFFE4E4)
    val LightOnErrorContainer = Color(0xFF7A1B21)

    // 暗色
    val DarkPrimary = Color(0xFFFF6B72)
    val DarkOnPrimary = Color(0xFF3B0A0E)
    val DarkPrimaryContainer = Color(0xFF562228)
    val DarkOnPrimaryContainer = Color(0xFFFFDADC)
    val DarkSecondary = Color(0xFFA9B4C8)
    val DarkOnSecondary = Color(0xFF1F2733)
    val DarkSecondaryContainer = Color(0xFF2E3542)
    val DarkOnSecondaryContainer = Color(0xFFDDE3EC)
    val DarkTertiary = Color(0xFF5FC7B8)
    val DarkOnTertiary = Color(0xFF083B34)
    val DarkTertiaryContainer = Color(0xFF154C44)
    val DarkOnTertiaryContainer = Color(0xFFC9F3EC)
    val DarkBackground = Color(0xFF101013)
    val DarkOnBackground = Color(0xFFF2F2F4)
    val DarkSurface = Color(0xFF1B1B1F)
    val DarkOnSurface = Color(0xFFF2F2F4)
    val DarkSurfaceVariant = Color(0xFF2A2B30)
    val DarkOnSurfaceVariant = Color(0xFF9FA1AA)
    val DarkOutline = Color(0xFF5A5B64)
    val DarkOutlineVariant = Color(0xFF2F3037)
    val DarkError = Color(0xFFFF6B6B)
    val DarkOnError = Color(0xFF3B0A0E)
    val DarkErrorContainer = Color(0xFF562228)
    val DarkOnErrorContainer = Color(0xFFFFDADB)
}

private val LightColorScheme = lightColorScheme(
    primary = CalendarPalette.LightPrimary,
    onPrimary = CalendarPalette.LightOnPrimary,
    primaryContainer = CalendarPalette.LightPrimaryContainer,
    onPrimaryContainer = CalendarPalette.LightOnPrimaryContainer,
    secondary = CalendarPalette.LightSecondary,
    onSecondary = CalendarPalette.LightOnSecondary,
    secondaryContainer = CalendarPalette.LightSecondaryContainer,
    onSecondaryContainer = CalendarPalette.LightOnSecondaryContainer,
    tertiary = CalendarPalette.LightTertiary,
    onTertiary = CalendarPalette.LightOnTertiary,
    tertiaryContainer = CalendarPalette.LightTertiaryContainer,
    onTertiaryContainer = CalendarPalette.LightOnTertiaryContainer,
    background = CalendarPalette.LightBackground,
    onBackground = CalendarPalette.LightOnBackground,
    surface = CalendarPalette.LightSurface,
    onSurface = CalendarPalette.LightOnSurface,
    surfaceVariant = CalendarPalette.LightSurfaceVariant,
    onSurfaceVariant = CalendarPalette.LightOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F8FA),
    surfaceContainer = Color(0xFFF4F5F7),
    surfaceContainerHigh = Color(0xFFEDEEF2),
    surfaceContainerHighest = Color(0xFFE6E7EC),
    outline = CalendarPalette.LightOutline,
    outlineVariant = CalendarPalette.LightOutlineVariant,
    error = CalendarPalette.LightError,
    onError = CalendarPalette.LightOnError,
    errorContainer = CalendarPalette.LightErrorContainer,
    onErrorContainer = CalendarPalette.LightOnErrorContainer,
    inverseSurface = Color(0xFF2B2C30),
    inverseOnSurface = Color(0xFFF4F4F6),
    inversePrimary = CalendarPalette.DarkPrimary,
    scrim = Color(0xFF000000),
)

private val DarkColorScheme = darkColorScheme(
    primary = CalendarPalette.DarkPrimary,
    onPrimary = CalendarPalette.DarkOnPrimary,
    primaryContainer = CalendarPalette.DarkPrimaryContainer,
    onPrimaryContainer = CalendarPalette.DarkOnPrimaryContainer,
    secondary = CalendarPalette.DarkSecondary,
    onSecondary = CalendarPalette.DarkOnSecondary,
    secondaryContainer = CalendarPalette.DarkSecondaryContainer,
    onSecondaryContainer = CalendarPalette.DarkOnSecondaryContainer,
    tertiary = CalendarPalette.DarkTertiary,
    onTertiary = CalendarPalette.DarkOnTertiary,
    tertiaryContainer = CalendarPalette.DarkTertiaryContainer,
    onTertiaryContainer = CalendarPalette.DarkOnTertiaryContainer,
    background = CalendarPalette.DarkBackground,
    onBackground = CalendarPalette.DarkOnBackground,
    surface = CalendarPalette.DarkSurface,
    onSurface = CalendarPalette.DarkOnSurface,
    surfaceVariant = CalendarPalette.DarkSurfaceVariant,
    onSurfaceVariant = CalendarPalette.DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF151518),
    surfaceContainerLow = Color(0xFF202024),
    surfaceContainer = Color(0xFF242429),
    surfaceContainerHigh = Color(0xFF2B2B31),
    surfaceContainerHighest = Color(0xFF34343B),
    outline = CalendarPalette.DarkOutline,
    outlineVariant = CalendarPalette.DarkOutlineVariant,
    error = CalendarPalette.DarkError,
    onError = CalendarPalette.DarkOnError,
    errorContainer = CalendarPalette.DarkErrorContainer,
    onErrorContainer = CalendarPalette.DarkOnErrorContainer,
    inverseSurface = Color(0xFFE8E8EC),
    inverseOnSurface = Color(0xFF2A2A2F),
    inversePrimary = CalendarPalette.LightPrimary,
    scrim = Color(0xFF000000),
)

/** 统一的字体层级：大标题厚重、正文克制、辅助文字走 onSurfaceVariant。 */
private val CalendarTypography = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
)

internal object CalendarShapes {
    val Card = RoundedCornerShape(24.dp)
    val CardSmall = RoundedCornerShape(20.dp)
    val Field = RoundedCornerShape(16.dp)
    val Chip = RoundedCornerShape(12.dp)
    val Sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Pill = RoundedCornerShape(999.dp)
}

@Composable
fun CalendarTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    ZenKitTheme(darkTheme = darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = CalendarTypography,
            shapes = Shapes(
                extraSmall = RoundedCornerShape(8.dp),
                small = RoundedCornerShape(12.dp),
                medium = RoundedCornerShape(18.dp),
                large = RoundedCornerShape(24.dp),
                extraLarge = RoundedCornerShape(28.dp),
            ),
            content = content,
        )
    }
}

@Composable
internal fun rememberDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/**
 * 实心强调色块上的文字是否应改用深色墨色：暗色主题下强调色已整体提亮，一律深色；
 * 亮色主题下只有亮度较高的强调色（如琥珀、绿）改用深色，其余仍用白字。
 */
internal fun preferDarkContentOnAccent(accentLuminance: Float, darkTheme: Boolean): Boolean =
    darkTheme || accentLuminance > 0.36f

/** 日程分类/事件颜色：默认分类跟随主题强调色，暗色下其余分类适当提亮保证对比度。 */
@Composable
internal fun eventAccent(colorArgb: Long): Color {
    val dark = rememberDarkTheme()
    val base = Color(colorArgb)
    return when {
        colorArgb == EventCategory.DEFAULT.colorArgb -> MaterialTheme.colorScheme.primary
        dark -> lerp(base, Color.White, 0.22f)
        else -> base
    }
}
