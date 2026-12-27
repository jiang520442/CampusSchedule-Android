package com.example.campusschedule.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Indication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.ripple.rememberRipple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer

/** 统一的按压缩放规格：按下的瞬间缩一点，松手用弹簧弹回，形成清晰的按键反馈 */
object PressSpec {
    const val BUTTON = 0.96f
    const val CHIP = 0.92f
    const val ICON = 0.88f
    const val FAB = 0.92f
    const val CARD = 0.975f
}

/**
 * 按压缩放反馈：按下时以弹簧动画缩到 [pressedScale]，松手 / 取消时弹回 1。
 * 只作用在绘制层，不改变布局尺寸、点击热区与任何业务状态。
 */
@Composable
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = PressSpec.BUTTON,
    enabled: Boolean = true
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 900f),
        label = "pressScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** 按压水波纹：颜色跟随组件强调色，让点击落点有即时的视觉反馈 */
@Composable
fun skinRipple(color: Color, bounded: Boolean = true, radius: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Unspecified): Indication =
    rememberRipple(bounded = bounded, radius = radius, color = color)

/** 新增一个按压交互源（配合 [pressScale] 与 clickable 的 interactionSource 参数使用） */
@Composable
fun rememberInteraction(): MutableInteractionSource = remember { MutableInteractionSource() }
