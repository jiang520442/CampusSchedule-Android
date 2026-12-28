package com.example.campusschedule.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campusschedule.ui.theme.GlassTokens
import com.example.campusschedule.ui.theme.Origin
import com.example.campusschedule.ui.theme.SkinState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 解析 #RRGGBB，解析失败回退给定颜色 */
fun parseCourseColor(hex: String, fallback: Color): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (e: Exception) {
        fallback
    }
}

/** 页面顶部标题栏：大标题 + 可选副标题 + 可选圆形返回键 */
@Composable
fun OriginHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = if (compact) 6.dp else 12.dp,
                bottom = if (compact) 4.dp else 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            val glass = SkinState.isGlass
            val interaction = rememberInteraction()
            val bg by animateColorAsState(
                targetValue = if (glass) Color.White.copy(alpha = 0.72f) else Color.White,
                animationSpec = tween(260),
                label = "backBg"
            )
            val borderColor by animateColorAsState(
                targetValue = if (glass) GlassTokens.Highlight else Origin.Line.copy(alpha = 0.6f),
                animationSpec = tween(260),
                label = "backBorder"
            )
            Box(
                modifier = Modifier
                    .pressScale(interaction, PressSpec.ICON)
                    .size(40.dp)
                    .then(
                        if (glass) {
                            Modifier.shadow(10.dp, CircleShape, ambientColor = GlassTokens.ShadowSoft, spotColor = GlassTokens.ShadowSoft)
                        } else {
                            Modifier.shadow(1.dp, CircleShape)
                        }
                    )
                    .clip(CircleShape)
                    .background(bg)
                    .border(1.dp, borderColor, CircleShape)
                    .clickable(
                        interactionSource = interaction,
                        indication = skinRipple(Origin.Blue, radius = 20.dp),
                        role = Role.Button,
                        onClick = onBack
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = Origin.Ink,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = if (compact) 24.sp else 26.sp,
                fontWeight = FontWeight.Bold,
                color = Origin.Ink,
                lineHeight = if (compact) 28.sp else 32.sp
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = Origin.Sub,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp)
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/** 读取当前安装包的 versionName（来源于 build.gradle.kts，界面不再写死版本号） */
@Composable
fun rememberAppVersionName(): String {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }
}

/**
 * 课表页右上角的扁圆形「UI」切换按钮：
 * 单击 / 按压即切换全局皮肤（毛玻璃新版 ↔ 原版），不再使用左右滑动；
 * 按下有弹簧缩小 + 水波纹反馈，开启毛玻璃时按钮渐变为淡蓝渐变底白字，原版时为浅蓝底蓝字，
 * 底色、描边、文字颜色与阴影都带过渡动画。仅切换视觉皮肤，不改动功能、交互与数据。
 */
@Composable
fun UiSkinToggle(modifier: Modifier = Modifier) {
    val glass = SkinState.isGlass
    val interaction = rememberInteraction()
    val shape = RoundedCornerShape(50)
    val bgColor by animateColorAsState(
        targetValue = if (glass) Color(0xFF4C8DF6) else Color(0xFFEDF2FA),
        animationSpec = tween(280),
        label = "uiToggleBg"
    )
    val gradientAlpha by animateFloatAsState(
        targetValue = if (glass) 1f else 0f,
        animationSpec = tween(280),
        label = "uiToggleGradient"
    )
    val borderColor by animateColorAsState(
        targetValue = if (glass) GlassTokens.Highlight else Color(0xFFE2E8F3),
        animationSpec = tween(280),
        label = "uiToggleBorder"
    )
    val textColor by animateColorAsState(
        targetValue = if (glass) Color.White else Origin.Blue,
        animationSpec = tween(280),
        label = "uiToggleText"
    )
    val fill = Brush.linearGradient(
        colors = GlassTokens.PrimaryGradient.map { it.copy(alpha = gradientAlpha) },
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )
    Box(
        modifier = modifier
            .pressScale(interaction, 0.88f)
            .width(54.dp)
            .height(32.dp)
            .then(
                if (glass) {
                    Modifier.shadow(10.dp, shape, ambientColor = GlassTokens.ShadowStrong, spotColor = GlassTokens.ShadowStrong)
                } else {
                    Modifier.shadow(2.dp, shape, ambientColor = Color(0x1A3B6CFF), spotColor = Color(0x1A3B6CFF))
                }
            )
            .clip(shape)
            .background(bgColor)
            .background(fill, shape)
            .border(1.dp, borderColor, shape)
            .clickable(
                interactionSource = interaction,
                indication = skinRipple(if (glass) Color.White else Origin.Blue, radius = 24.dp),
                role = Role.Button,
                onClick = { SkinState.toggle() }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "UI",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = textColor,
            maxLines = 1
        )
    }
}

/** 白色大圆角卡片，可选标题 / 副标题 */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val glass = SkinState.isGlass
    val shape = RoundedCornerShape(if (glass) 28.dp else 26.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (glass) {
                    Modifier.shadow(16.dp, shape, ambientColor = GlassTokens.ShadowSoft, spotColor = GlassTokens.ShadowSoft)
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = Origin.Card,
        shadowElevation = if (glass) 0.dp else 1.dp,
        border = BorderStroke(
            1.dp,
            if (glass) GlassTokens.Highlight else Origin.Line.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (title != null) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Origin.Ink
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(text = subtitle, fontSize = 12.sp, color = Origin.Sub)
                    }
                }
            }
            content()
        }
    }
}

/** 圆角输入框，统一浅灰填充 + 蓝色聚焦描边 */
@Composable
fun OriginTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    placeholder: String? = null,
    hint: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = if (placeholder != null) {
            { Text(placeholder, color = Origin.Faint) }
        } else null,
        supportingText = if (hint != null) {
            { Text(hint, fontSize = 11.sp, color = Origin.Faint) }
        } else null,
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(16.dp),
        textStyle = TextStyle(fontSize = 15.sp, color = Origin.Ink),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Origin.Blue,
            unfocusedBorderColor = Origin.Line,
            disabledBorderColor = Origin.Line,
            focusedContainerColor = Origin.Field,
            unfocusedContainerColor = Origin.Field,
            disabledContainerColor = Origin.Field,
            cursorColor = Origin.Blue,
            focusedLabelColor = Origin.Blue,
            unfocusedLabelColor = Origin.Sub,
            focusedTextColor = Origin.Ink,
            unfocusedTextColor = Origin.Ink,
            errorBorderColor = Origin.Danger,
            errorLabelColor = Origin.Danger
        )
    )
}

@Composable
private fun StepButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    val interaction = rememberInteraction()
    val bg by animateColorAsState(
        targetValue = if (enabled) Origin.BlueSoft else Origin.Track,
        animationSpec = tween(200),
        label = "stepBg"
    )
    val fg by animateColorAsState(
        targetValue = if (enabled) Origin.Blue else Origin.Faint,
        animationSpec = tween(200),
        label = "stepFg"
    )
    Box(
        modifier = Modifier
            .pressScale(interaction, PressSpec.ICON, enabled)
            .size(36.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = skinRipple(Origin.Blue, radius = 18.dp),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

/** 数值步进器：− 值 ＋，蓝色圆形按钮 */
@Composable
fun StepperRow(
    label: String,
    valueText: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    decreaseEnabled: Boolean = true,
    increaseEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().height(44.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            fontSize = 14.sp,
            color = Origin.Ink
        )
        StepButton("−", decreaseEnabled, onDecrease)
        Text(
            text = valueText,
            modifier = Modifier.width(88.dp),
            textAlign = TextAlign.Center,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Origin.Ink
        )
        StepButton("＋", increaseEnabled, onIncrease)
    }
}

/** 胶囊筛选标签：选中态底色 / 文字颜色带过渡，按下有缩放 + 水波纹反馈 */
@Composable
fun OriginChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = SkinState.isGlass
    val interaction = rememberInteraction()
    val shape = RoundedCornerShape(50)
    val bg by animateColorAsState(
        targetValue = when {
            selected -> Origin.Blue
            glass -> Color.White.copy(alpha = 0.66f)
            else -> Origin.Track
        },
        animationSpec = tween(220),
        label = "chipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Color.White else Origin.Sub,
        animationSpec = tween(220),
        label = "chipFg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            !glass -> Color.Transparent
            selected -> Color.White.copy(alpha = 0.35f)
            else -> GlassTokens.Highlight
        },
        animationSpec = tween(220),
        label = "chipBorder"
    )
    Box(
        modifier = modifier
            .pressScale(interaction, PressSpec.CHIP)
            .height(36.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .clickable(
                interactionSource = interaction,
                indication = skinRipple(if (selected) Color.White else Origin.Blue, radius = 24.dp),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = fg,
            modifier = Modifier.padding(horizontal = 14.dp)
        )
    }
}

/** 胶囊分段选择器（灰底白块）：选中白块用弹簧滑动切换位置，段内文字颜色平滑过渡 */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = SkinState.isGlass
    val segShape = RoundedCornerShape(22.dp)
    val itemShape = RoundedCornerShape(18.dp)
    val containerColor by animateColorAsState(
        targetValue = if (glass) Color.White.copy(alpha = 0.58f) else Origin.Track,
        animationSpec = tween(260),
        label = "segContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = if (glass) GlassTokens.Highlight else Color.Transparent,
        animationSpec = tween(260),
        label = "segBorder"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (glass) Color(0xF2FFFFFF) else Color.White,
        animationSpec = tween(240),
        label = "segThumb"
    )
    val activeText by animateColorAsState(Origin.Blue, tween(220), label = "segActive")
    val inactiveText by animateColorAsState(Origin.Sub, tween(220), label = "segInactive")
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(segShape)
            .background(containerColor)
            .border(1.dp, borderColor, segShape)
            .padding(4.dp)
    ) {
        val count = options.size.coerceAtLeast(1)
        val itemWidth = maxWidth / count
        val safeIndex = selectedIndex.coerceIn(0, count - 1)
        val thumbOffset by animateDpAsState(
            targetValue = itemWidth * safeIndex,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
            label = "segThumbOffset"
        )
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(itemWidth)
                .height(38.dp)
                .then(
                    if (glass) {
                        Modifier.shadow(6.dp, itemShape, ambientColor = GlassTokens.ShadowSoft, spotColor = GlassTokens.ShadowSoft)
                    } else {
                        Modifier.shadow(2.dp, itemShape)
                    }
                )
                .clip(itemShape)
                .background(thumbColor)
        )
        Row(
            modifier = Modifier.fillMaxWidth().height(38.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { index, text ->
                val selected = index == safeIndex
                val interaction = rememberInteraction()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pressScale(interaction, PressSpec.CHIP)
                        .clip(itemShape)
                        .clickable(
                            interactionSource = interaction,
                            indication = skinRipple(Origin.Blue, radius = 24.dp),
                            role = Role.Tab,
                            onClick = { onSelect(index) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = text,
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) activeText else inactiveText,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** 颜色圆点（选中时蓝圈 + 对勾，外圈描边 / 缩放 / 对勾均带过渡） */
@Composable
fun ColorDot(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val interaction = rememberInteraction()
    val ringColor by animateColorAsState(
        targetValue = if (selected) Origin.Blue else Origin.Line,
        animationSpec = tween(200),
        label = "dotRing"
    )
    val ringWidth by animateDpAsState(
        targetValue = if (selected) 2.dp else 1.dp,
        animationSpec = tween(200),
        label = "dotRingWidth"
    )
    val outerScale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
        label = "dotScale"
    )
    Box(
        modifier = Modifier
            .pressScale(interaction, PressSpec.CHIP)
            .size(38.dp)
            .graphicsLayer {
                scaleX = outerScale
                scaleY = outerScale
            }
            .border(width = ringWidth, color = ringColor, shape = CircleShape)
            .padding(4.dp)
            .clip(CircleShape)
            .background(color)
            .clickable(
                interactionSource = interaction,
                indication = skinRipple(Origin.Blue, bounded = false),
                role = Role.RadioButton,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                Icons.Default.Check,
                contentDescription = "已选中",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** 信息行：左标签右值 */
@Composable
fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            modifier = Modifier.width(64.dp),
            fontSize = 13.sp,
            color = Origin.Sub,
            lineHeight = 20.sp
        )
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            fontSize = 14.sp,
            color = Origin.Ink,
            lineHeight = 20.sp
        )
    }
}

/** 主操作按钮（蓝底白字胶囊）：按压缩放 + 水波纹，底色与渐变随皮肤平滑过渡 */
@Composable
fun OriginPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val glass = SkinState.isGlass
    val interaction = rememberInteraction()
    val shape = RoundedCornerShape(26.dp)
    val startColor by animateColorAsState(
        targetValue = when {
            !enabled -> Origin.BlueSoft2
            glass -> Color(0xFF7FB9FF)
            else -> Origin.Blue
        },
        animationSpec = tween(280),
        label = "btnStart"
    )
    val endColor by animateColorAsState(
        targetValue = when {
            !enabled -> Origin.BlueSoft2
            glass -> Color(0xFF4C8DF6)
            else -> Origin.Blue
        },
        animationSpec = tween(280),
        label = "btnEnd"
    )
    val fill = Brush.linearGradient(
        colors = listOf(startColor, endColor),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .pressScale(interaction, PressSpec.BUTTON, enabled)
            .then(
                if (glass && enabled) {
                    Modifier.shadow(14.dp, shape, ambientColor = GlassTokens.ShadowStrong, spotColor = GlassTokens.ShadowStrong)
                } else {
                    Modifier
                }
            )
            .background(fill, shape),
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = Color.White
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
    ) {
        Text(text = text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
    }
}

/** 浅色小标签 */
@Composable
fun SoftTag(text: String, container: Color, content: Color) {
    Surface(shape = RoundedCornerShape(50), color = container) {
        Text(
            text = text,
            color = content,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

/** 空态卡片 */
@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    val glass = SkinState.isGlass
    val shape = RoundedCornerShape(if (glass) 28.dp else 26.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (glass) {
                    Modifier.shadow(16.dp, shape, ambientColor = GlassTokens.ShadowSoft, spotColor = GlassTokens.ShadowSoft)
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = Origin.Card,
        shadowElevation = if (glass) 0.dp else 1.dp,
        border = BorderStroke(
            1.dp,
            if (glass) GlassTokens.Highlight else Origin.Line.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(Origin.BlueSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Origin.Blue, modifier = Modifier.size(28.dp))
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(text = title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Origin.Ink)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                fontSize = 13.sp,
                color = Origin.Sub,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center
            )
            if (actionText != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                OriginPrimaryButton(
                    text = actionText,
                    onClick = onAction,
                    modifier = Modifier.width(168.dp)
                )
            }
        }
    }
}

/** 底部导航预留高度占位：与悬浮 Dock 等高（Dock 由根布局统一绘制，跨页面保持同一实例） */
@Composable
fun DockSpacer() {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .height(74.dp)
    )
}

private val DockSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 430f)

/**
 * 底部悬浮胶囊导航栏（课表 / 事项 / 成绩 / 设置），参考酷安的滑动导航栏：
 * - 选中胶囊连续滑动：点击导航项时用弹簧动画滑到目标项；由于 Dock 挂在根布局，跨页面切换时保持同一实例，胶囊能连续滑过去而不闪断；
 * - 支持在导航栏上左右拖动：胶囊跟手位移（两端带阻尼），松手按拖动距离吸附到上一项 / 下一项，与点击共用同一个 selected 状态，页面、选中态、胶囊位置始终一致；
 * - 每项带按压缩放 + 水波纹；选中态（图标 / 文字 / 徽标颜色）随胶囊位置平滑过渡。
 */
@Composable
fun OriginDock(selected: Int, onSelect: (Int) -> Unit, badgeCount: Int = 0) {
    val items = listOf(
        Triple<ImageVector, String, Int>(Icons.Default.Home, "课表", 0),
        Triple<ImageVector, String, Int>(Icons.AutoMirrored.Filled.List, "事项", 1),
        Triple<ImageVector, String, Int>(Icons.Default.Star, "成绩", 2),
        Triple<ImageVector, String, Int>(Icons.Default.Settings, "设置", 3)
    )
    val glass = SkinState.isGlass
    val dockShape = RoundedCornerShape(30.dp)
    val pillShape = RoundedCornerShape(23.dp)
    val count = items.size
    val scope = rememberCoroutineScope()
    val currentSelected by rememberUpdatedState(selected)

    val containerColor by animateColorAsState(
        targetValue = if (glass) Color(0xE6FFFFFF) else Color.White,
        animationSpec = tween(300),
        label = "dockContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = if (glass) GlassTokens.Highlight else Color(0xFFEFF2F8),
        animationSpec = tween(300),
        label = "dockBorder"
    )
    val pillStart by animateColorAsState(
        targetValue = if (glass) Color(0xFF7FB9FF) else Origin.BlueSoft,
        animationSpec = tween(300),
        label = "dockPillStart"
    )
    val pillEnd by animateColorAsState(
        targetValue = if (glass) Color(0xFF4C8DF6) else Origin.BlueSoft,
        animationSpec = tween(300),
        label = "dockPillEnd"
    )
    val activeTint by animateColorAsState(
        targetValue = if (glass) Color.White else Origin.Blue,
        animationSpec = tween(240),
        label = "dockActiveTint"
    )

    // 胶囊当前位置（以导航项索引为单位，可为小数）：点击时由 LaunchedEffect 弹簧驱动，拖动时跟手
    val pillProgress = remember { Animatable(selected.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    var dragStartProgress by remember { mutableFloatStateOf(selected.toFloat()) }
    var dragDeltaPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(selected) {
        if (!dragging) {
            pillProgress.animateTo(selected.toFloat(), DockSpring)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 8.dp)
            .then(
                if (glass) {
                    Modifier.shadow(20.dp, dockShape, ambientColor = GlassTokens.ShadowStrong, spotColor = GlassTokens.ShadowStrong)
                } else {
                    Modifier
                }
            ),
        shape = dockShape,
        color = containerColor,
        shadowElevation = if (glass) 0.dp else 12.dp,
        border = BorderStroke(1.dp, borderColor)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(6.dp)) {
            val itemWidth = maxWidth / count
            val density = LocalDensity.current
            val itemWidthPx = with(density) { itemWidth.toPx() }.coerceAtLeast(1f)

            // 拖动时跟手位移并带边缘阻尼；非拖动时读取弹簧动画进度
            val rawProgress = if (dragging) {
                dragStartProgress - dragDeltaPx / itemWidthPx
            } else {
                pillProgress.value
            }
            val displayProgress = when {
                rawProgress < 0f -> rawProgress * 0.25f
                rawProgress > count - 1 -> count - 1 + (rawProgress - (count - 1)) * 0.25f
                else -> rawProgress
            }.coerceIn(-0.25f, count - 0.75f)
            // 选中态跟随胶囊：点击时高亮随胶囊滑过逐项过渡，拖动时跟随手指
            val activeIndex = (if (dragging) displayProgress else pillProgress.value)
                .roundToInt()
                .coerceIn(0, count - 1)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .pointerInput(itemWidthPx, count) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragStartProgress = pillProgress.value
                                dragDeltaPx = 0f
                                dragging = true
                                scope.launch { pillProgress.stop() }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                // 向左拖 → 胶囊往右（下一项）；向右拖 → 胶囊往左（上一项）
                                dragDeltaPx = (dragDeltaPx + dragAmount)
                                    .coerceIn(-itemWidthPx * 1.25f, itemWidthPx * 1.25f)
                            },
                            onDragEnd = {
                                val nextRaw = dragStartProgress - dragDeltaPx / itemWidthPx
                                val shift = nextRaw - currentSelected
                                val target = (currentSelected + when {
                                    shift >= 0.30f -> 1
                                    shift <= -0.30f -> -1
                                    else -> 0
                                }).coerceIn(0, count - 1)
                                val settle = nextRaw.coerceIn(0f, (count - 1).toFloat())
                                scope.launch {
                                    pillProgress.snapTo(settle)
                                    dragging = false
                                    if (target != currentSelected) {
                                        onSelect(target)
                                    } else {
                                        pillProgress.animateTo(currentSelected.toFloat(), DockSpring)
                                    }
                                }
                            },
                            onDragCancel = {
                                val settle = (dragStartProgress - dragDeltaPx / itemWidthPx)
                                    .coerceIn(0f, (count - 1).toFloat())
                                scope.launch {
                                    pillProgress.snapTo(settle)
                                    dragging = false
                                    pillProgress.animateTo(currentSelected.toFloat(), DockSpring)
                                }
                            }
                        )
                    }
            ) {
                // 选中胶囊
                Box(
                    modifier = Modifier
                        .offset(x = itemWidth * displayProgress)
                        .width(itemWidth)
                        .height(46.dp)
                        .then(
                            if (glass) {
                                Modifier.shadow(
                                    10.dp,
                                    pillShape,
                                    ambientColor = GlassTokens.ShadowStrong,
                                    spotColor = GlassTokens.ShadowStrong
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clip(pillShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(pillStart, pillEnd),
                                start = Offset.Zero,
                                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                            )
                        )
                )
                Row(
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, (icon, label, _) ->
                        val interaction = rememberInteraction()
                        val isActive = index == activeIndex
                        val tint by animateColorAsState(
                            targetValue = if (isActive) activeTint else Origin.Faint,
                            animationSpec = tween(180),
                            label = "dockItemTint"
                        )
                        val labelColor by animateColorAsState(
                            targetValue = if (isActive) activeTint else Origin.Sub,
                            animationSpec = tween(180),
                            label = "dockItemLabel"
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .pressScale(interaction, 0.90f)
                                .clip(pillShape)
                                .clickable(
                                    interactionSource = interaction,
                                    indication = skinRipple(activeTint, radius = 22.dp),
                                    role = Role.Tab,
                                    onClick = { if (index != selected) onSelect(index) }
                                ),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                icon,
                                contentDescription = label,
                                tint = tint,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                color = labelColor
                            )
                            if (index == 1 && badgeCount > 0) {
                                Spacer(modifier = Modifier.width(5.dp))
                                val badgeBg by animateColorAsState(
                                    targetValue = when {
                                        !isActive -> Origin.BlueSoft
                                        glass -> Color.White
                                        else -> Origin.Blue
                                    },
                                    animationSpec = tween(180),
                                    label = "dockBadgeBg"
                                )
                                val badgeFg by animateColorAsState(
                                    targetValue = if (!isActive || glass) Origin.Blue else Color.White,
                                    animationSpec = tween(180),
                                    label = "dockBadgeFg"
                                )
                                Box(
                                    modifier = Modifier
                                        .height(16.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(badgeBg)
                                        .padding(horizontal = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (badgeCount > 99) "99+" else "$badgeCount",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = badgeFg,
                                        lineHeight = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OriginFab(onClick: () -> Unit) {
    val glass = SkinState.isGlass
    val interaction = rememberInteraction()
    val pressed by interaction.collectIsPressedAsState()
    val startColor by animateColorAsState(
        targetValue = if (glass) Color(0xFF7FB9FF) else Origin.Blue,
        animationSpec = tween(280),
        label = "fabStart"
    )
    val endColor by animateColorAsState(
        targetValue = if (glass) Color(0xFF4C8DF6) else Origin.Blue,
        animationSpec = tween(280),
        label = "fabEnd"
    )
    val shadowElevation by animateDpAsState(
        targetValue = when {
            glass -> 16.dp
            pressed -> 8.dp
            else -> 6.dp
        },
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 700f),
        label = "fabElevation"
    )
    val shape = CircleShape
    // 投影必须画在不透明底色之下：这里用自绘 Box 把 shadow 放在 background 之前，
    // 不能再套透明底的 FloatingActionButton，否则其内部投影会叠画在蓝色底色上形成脏色块。
    Box(
        modifier = Modifier
            .size(56.dp)
            .pressScale(interaction, PressSpec.FAB)
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                clip = false,
                ambientColor = if (glass) GlassTokens.ShadowStrong else Color.Black,
                spotColor = if (glass) GlassTokens.ShadowStrong else Color.Black
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(startColor, endColor),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                ),
                shape
            )
            .clickable(
                interactionSource = interaction,
                indication = skinRipple(Color.White.copy(alpha = 0.45f)),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.Add,
            contentDescription = "添加",
            tint = Color.White,
            modifier = Modifier.size(26.dp)
        )
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = if (SkinState.isGlass) Color(0xF5FFFFFF) else Color.White,
        title = { Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Origin.Ink) },
        text = { Text(message, fontSize = 14.sp, color = Origin.Sub, lineHeight = 21.sp) },
        confirmButton = {
            TextButton(onClick = {
                onConfirm()
                onDismiss()
            }) {
                Text(
                    text = confirmText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (danger) Origin.Danger else Origin.Blue
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", fontSize = 15.sp, color = Origin.Sub) }
        }
    )
}
