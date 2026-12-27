package com.example.campusschedule.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * 全局 UI 皮肤：
 * - ORIGIN：原版 OriginOS 风格（白色为主调、蓝色为辅助色）。
 * - GLASS：新版清新毛玻璃风格（白色为主、淡蓝为辅：柔光渐变打底 + 半透明白玻璃卡片 +
 *   1px 白色高光描边 + 淡蓝投影 + 135° 淡蓝渐变主按钮）。
 * 两套皮肤只切换视觉令牌与装饰，不改动任何功能、交互逻辑、数据状态与接口。
 */
enum class UiSkin { ORIGIN, GLASS }

/**
 * 皮肤状态：只存在于内存（进程内），不写入 DataStore / 数据库 / 备份 JSON，
 * 由课表页右上角的扁圆切换按钮切换；退出进程后回到原版。
 */
object SkinState {
    var skin by mutableStateOf(UiSkin.ORIGIN)
        private set

    val isGlass: Boolean get() = skin == UiSkin.GLASS

    fun toggle() {
        skin = if (skin == UiSkin.GLASS) UiSkin.ORIGIN else UiSkin.GLASS
    }
}

/** 新版毛玻璃皮肤的专用装饰令牌（渐变、高光描边、投影色） */
object GlassTokens {
    /** 全屏柔光渐变打底（顶部淡蓝 → 中部纯白 → 底部淡蓝） */
    val BackdropStops = listOf(
        0f to Color(0xFFE8F3FF),
        0.26f to Color(0xFFF6FAFF),
        0.54f to Color(0xFFFFFFFF),
        0.78f to Color(0xFFF1F8FF),
        1f to Color(0xFFE2EFFF)
    )

    /** 1px 白色高光描边 */
    val Highlight = Color(0xE6FFFFFF)

    /** 低透明淡蓝投影（柔和、不发灰） */
    val ShadowSoft = Color(0x2E4C8DF6)
    val ShadowStrong = Color(0x404C8DF6)

    /** 主按钮 135° 淡蓝渐变（左上 → 右下） */
    val PrimaryGradient = listOf(Color(0xFF7FB9FF), Color(0xFF4C8DF6))

    /** 底部导航选中胶囊渐变 */
    val DockPillGradient = listOf(Color(0xFF7FB9FF), Color(0xFF4C8DF6))

    /** 135° 对角渐变画刷（按绘制区域尺寸自适应） */
    fun diagonal(stops: List<Color>): Brush = Brush.linearGradient(
        colors = stops,
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )
}

/**
 * 视觉规范（OriginOS 原版风格 + 毛玻璃新皮肤共用令牌）：
 * 白色为主调，蓝色为辅助/强调色；大圆角卡片、克制的阴影、充足留白。
 * 所有界面只通过这些语义令牌取色，切皮肤时全局自动跟随刷新。
 * 统一使用浅色主题（白底蓝调），不随系统深色模式切换。
 */
object Origin {
    private val glass: Boolean get() = SkinState.isGlass

    val Blue: Color get() = if (glass) Color(0xFF4C8DF6) else Color(0xFF3B6CFF)
    val BlueDeep: Color get() = if (glass) Color(0xFF2F6AD9) else Color(0xFF2453E6)
    val BlueSoft: Color get() = if (glass) Color(0xFFE8F2FF) else Color(0xFFEAF0FF)
    val BlueSoft2: Color get() = if (glass) Color(0xFFD2E6FF) else Color(0xFFD9E5FF)
    val Sky: Color get() = if (glass) Color(0xFF8FC2FF) else Color(0xFF74A7FF)
    /** 页面底色：毛玻璃皮肤下透明，由全屏柔光渐变打底透出 */
    val Bg: Color get() = if (glass) Color.Transparent else Color(0xFFF5F7FB)
    val BgTop: Color get() = if (glass) Color(0xFFE8F3FF) else Color(0xFFEEF4FF)
    /** 卡片底色：毛玻璃皮肤下半透明白 */
    val Card: Color get() = if (glass) Color(0xCCFFFFFF) else Color(0xFFFFFFFF)
    val Ink: Color get() = if (glass) Color(0xFF15233B) else Color(0xFF11151C)
    val Sub: Color get() = if (glass) Color(0xFF5C7090) else Color(0xFF6B7480)
    val Faint: Color get() = if (glass) Color(0xFF93A6C4) else Color(0xFF98A2B3)
    val Line: Color get() = if (glass) Color(0xFFE1ECFB) else Color(0xFFE9EDF5)
    val Track: Color get() = if (glass) Color(0xFFEDF4FE) else Color(0xFFEEF2F9)
    val Field: Color get() = if (glass) Color(0xE6FFFFFF) else Color(0xFFF8FAFD)
    val Danger: Color get() = Color(0xFFFF4D4F)
    val DangerSoft: Color get() = Color(0xFFFFECEC)
    val Warm: Color get() = Color(0xFFFF9F43)
    val WarmSoft: Color get() = Color(0xFFFFF4E6)
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun CampusTheme(content: @Composable () -> Unit) {
    // 在组合内读取 Origin 令牌：切换皮肤时色板随之重建并触发全局重组
    val colors = lightColorScheme(
        primary = Origin.Blue,
        onPrimary = Color.White,
        primaryContainer = Origin.BlueSoft,
        onPrimaryContainer = if (SkinState.isGlass) Color(0xFF1E4C9A) else Color(0xFF1B3DA8),
        secondary = if (SkinState.isGlass) Color(0xFF6FA8FF) else Color(0xFF5B8DEF),
        onSecondary = Color.White,
        secondaryContainer = if (SkinState.isGlass) Color(0xFFE6F1FF) else Color(0xFFE7F0FF),
        onSecondaryContainer = if (SkinState.isGlass) Color(0xFF234B8F) else Color(0xFF173A8C),
        tertiary = Color(0xFF39B8A6),
        onTertiary = Color.White,
        background = Origin.Bg,
        onBackground = Origin.Ink,
        surface = Origin.Card,
        onSurface = Origin.Ink,
        surfaceVariant = if (SkinState.isGlass) Color(0xFFF0F6FF) else Color(0xFFF1F4FA),
        onSurfaceVariant = Origin.Sub,
        surfaceTint = Color.Transparent,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color.White,
        surfaceContainer = Color.White,
        surfaceContainerHigh = Color.White,
        surfaceContainerHighest = if (SkinState.isGlass) Color(0xFFF2F8FF) else Color(0xFFF3F6FB),
        outline = if (SkinState.isGlass) Color(0xFFD7E5F8) else Color(0xFFD9DFEA),
        outlineVariant = Origin.Line,
        error = Origin.Danger,
        onError = Color.White,
        errorContainer = Origin.DangerSoft,
        onErrorContainer = Color(0xFFB3261E),
        scrim = Color(0x66000000)
    )
    MaterialTheme(
        colorScheme = colors,
        shapes = AppShapes,
        content = content
    )
}

/**
 * 新版毛玻璃皮肤的全屏打底：纵向淡蓝 → 纯白 → 淡蓝柔光渐变，
 * 叠加数团低饱和淡蓝 / 白色光晕（径向渐变自然羽化），作为所有半透明玻璃卡片的虚化底图。
 * 原版皮肤不绘制（返回空），各页面自带的不透明底色不受影响。
 */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colorStops = GlassTokens.BackdropStops.toTypedArray()))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            fun glow(color: Color, cx: Float, cy: Float, radius: Float) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color, color.copy(alpha = 0f)),
                        center = Offset(cx, cy),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(cx, cy)
                )
            }
            // 右上淡蓝光晕、左中天蓝光晕、右下淡蓝光晕、左下雾蓝光晕、中部白色柔光
            glow(Color(0xB3B9D9FF), w * 0.95f, h * 0.05f, w * 0.95f)
            glow(Color(0x80CFE6FF), w * 0.02f, h * 0.30f, w * 0.80f)
            glow(Color(0x99D9ECFF), w * 0.98f, h * 0.62f, w * 0.85f)
            glow(Color(0x80E3F1FF), w * 0.10f, h * 0.96f, w * 0.90f)
            glow(Color(0x73FFFFFF), w * 0.50f, h * 0.42f, w * 0.75f)
        }
    }
}
