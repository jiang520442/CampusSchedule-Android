package com.example.campusschedule.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 视觉规范（OriginOS 风格）：
 * 白色为主调，蓝色为辅助/强调色；大圆角卡片、克制的阴影、充足留白。
 * 本阶段统一使用浅色主题（白底蓝调），不随系统深色模式切换。
 */
object Origin {
    val Blue = Color(0xFF3B6CFF)
    val BlueDeep = Color(0xFF2453E6)
    val BlueSoft = Color(0xFFEAF0FF)
    val BlueSoft2 = Color(0xFFD9E5FF)
    val Sky = Color(0xFF74A7FF)
    val Bg = Color(0xFFF5F7FB)
    val BgTop = Color(0xFFEEF4FF)
    val Card = Color(0xFFFFFFFF)
    val Ink = Color(0xFF11151C)
    val Sub = Color(0xFF6B7480)
    val Faint = Color(0xFF98A2B3)
    val Line = Color(0xFFE9EDF5)
    val Track = Color(0xFFEEF2F9)
    val Field = Color(0xFFF8FAFD)
    val Danger = Color(0xFFFF4D4F)
    val DangerSoft = Color(0xFFFFECEC)
    val Warm = Color(0xFFFF9F43)
    val WarmSoft = Color(0xFFFFF4E6)
}

private val LightColors = lightColorScheme(
    primary = Origin.Blue,
    onPrimary = Color.White,
    primaryContainer = Origin.BlueSoft,
    onPrimaryContainer = Color(0xFF1B3DA8),
    secondary = Color(0xFF5B8DEF),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7F0FF),
    onSecondaryContainer = Color(0xFF173A8C),
    tertiary = Color(0xFF39B8A6),
    onTertiary = Color.White,
    background = Origin.Bg,
    onBackground = Origin.Ink,
    surface = Origin.Card,
    onSurface = Origin.Ink,
    surfaceVariant = Color(0xFFF1F4FA),
    onSurfaceVariant = Origin.Sub,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFF3F6FB),
    outline = Color(0xFFD9DFEA),
    outlineVariant = Origin.Line,
    error = Origin.Danger,
    onError = Color.White,
    errorContainer = Origin.DangerSoft,
    onErrorContainer = Color(0xFFB3261E),
    scrim = Color(0x66000000)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun CampusTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        shapes = AppShapes,
        content = content
    )
}
