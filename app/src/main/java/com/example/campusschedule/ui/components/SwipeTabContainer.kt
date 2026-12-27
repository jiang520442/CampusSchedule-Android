package com.example.campusschedule.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 顶层页面左右滑动切换容器：与底部导航栏的选中状态共用同一份路由状态（点击 / 滑动 / 拖动 Dock 三者一致）。
 * - 在页面内容上横向拖动时页面跟手位移并轻微缩小，两端带阻尼；
 * - 松手位移超过屏宽 16% 即切到相邻顶层页（左滑 → 下一项，右滑 → 上一项），否则弹簧回弹；
 * - 页面内的纵向滚动与横向滚动区域（如成绩页学期胶囊条）会优先消费手势，不会误触发切页。
 */
@Composable
fun SwipeTabContainer(
    index: Int,
    count: Int,
    onSwipeTo: (Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    var widthPx by remember { mutableIntStateOf(1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val currentIndex by rememberUpdatedState(index)
    val currentOnSwipe by rememberUpdatedState(onSwipeTo)

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(count) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val next = dragOffset + dragAmount
                        val atStartEdge = currentIndex == 0 && next > 0f
                        val atEndEdge = currentIndex == count - 1 && next < 0f
                        dragOffset = if (atStartEdge || atEndEdge) {
                            (dragOffset + dragAmount * 0.22f).coerceIn(-widthPx * 0.3f, widthPx * 0.3f)
                        } else {
                            next.coerceIn(-widthPx * 0.45f, widthPx * 0.45f)
                        }
                    },
                    onDragEnd = {
                        val threshold = widthPx * 0.16f
                        val target = when {
                            dragOffset < -threshold && currentIndex < count - 1 -> currentIndex + 1
                            dragOffset > threshold && currentIndex > 0 -> currentIndex - 1
                            else -> -1
                        }
                        val startOffset = dragOffset
                        dragOffset = 0f
                        if (target >= 0) {
                            currentOnSwipe(target)
                        } else {
                            scope.launch {
                                animate(
                                    initialValue = startOffset,
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 700f)
                                ) { value, _ -> dragOffset = value }
                            }
                        }
                    },
                    onDragCancel = {
                        val startOffset = dragOffset
                        if (abs(startOffset) > 0.5f) {
                            dragOffset = 0f
                            scope.launch {
                                animate(
                                    initialValue = startOffset,
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 700f)
                                ) { value, _ -> dragOffset = value }
                            }
                        } else {
                            dragOffset = 0f
                        }
                    }
                )
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = dragOffset
                    val fraction = (abs(dragOffset) / widthPx).coerceIn(0f, 1f)
                    val s = 1f - fraction * 0.05f
                    scaleX = s
                    scaleY = s
                }
        ) {
            content()
        }
    }
}
