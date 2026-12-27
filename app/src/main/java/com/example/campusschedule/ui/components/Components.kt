package com.example.campusschedule.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campusschedule.ui.theme.GlassTokens
import com.example.campusschedule.ui.theme.Origin
import com.example.campusschedule.ui.theme.SkinState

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
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = if (glass) Color.White.copy(alpha = 0.72f) else Color.White,
                shadowElevation = if (glass) 0.dp else 1.dp,
                border = BorderStroke(
                    1.dp,
                    if (glass) GlassTokens.Highlight else Origin.Line.copy(alpha = 0.6f)
                ),
                modifier = if (glass) {
                    Modifier
                        .size(40.dp)
                        .shadow(10.dp, CircleShape, ambientColor = GlassTokens.ShadowSoft, spotColor = GlassTokens.ShadowSoft)
                } else {
                    Modifier.size(40.dp)
                }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = Origin.Ink,
                        modifier = Modifier.size(20.dp)
                    )
                }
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

/**
 * 课表页右上角的扁圆形 UI 切换按钮：左右两段「原版 / 新版」，白色胶囊滑块随当前皮肤滑动。
 * 点击后全局切换为毛玻璃新版 UI，再次点击切回原版；仅切换视觉皮肤，不改动功能、交互与数据。
 */
@Composable
fun UiSkinToggle(modifier: Modifier = Modifier) {
    val glass = SkinState.isGlass
    val shape = RoundedCornerShape(50)
    val thumbOffset by animateDpAsState(
        targetValue = if (glass) 44.dp else 0.dp,
        animationSpec = tween(durationMillis = 240),
        label = "skinToggleThumb"
    )
    Box(
        modifier = modifier
            .width(94.dp)
            .height(32.dp)
            .clip(shape)
            .background(if (glass) Color.White.copy(alpha = 0.58f) else Color(0xFFEDF2FA))
            .border(1.dp, if (glass) GlassTokens.Highlight else Color(0xFFE2E8F3), shape)
            .toggleable(value = glass, role = Role.Switch, onValueChange = { SkinState.toggle() })
            .padding(3.dp)
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(44.dp)
                .height(26.dp)
                .then(
                    if (glass) {
                        Modifier.shadow(8.dp, shape, ambientColor = GlassTokens.ShadowStrong, spotColor = GlassTokens.ShadowStrong)
                    } else {
                        Modifier.shadow(2.dp, shape)
                    }
                )
                .clip(shape)
                .background(
                    if (glass) GlassTokens.diagonal(GlassTokens.PrimaryGradient)
                    else SolidColor(Color.White)
                )
        )
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "原版",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                fontSize = 11.sp,
                fontWeight = if (!glass) FontWeight.SemiBold else FontWeight.Medium,
                color = if (!glass) Origin.Blue else Origin.Sub,
                maxLines = 1
            )
            Text(
                text = "新版",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                fontSize = 11.sp,
                fontWeight = if (glass) FontWeight.SemiBold else FontWeight.Medium,
                color = if (glass) Color.White else Origin.Sub,
                maxLines = 1
            )
        }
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
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (enabled) Origin.BlueSoft else Origin.Track,
        modifier = Modifier.size(36.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) Origin.Blue else Origin.Faint
            )
        }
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

/** 胶囊筛选标签 */
@Composable
fun OriginChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = SkinState.isGlass
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) Origin.Blue else if (glass) Color.White.copy(alpha = 0.66f) else Origin.Track,
        contentColor = if (selected) Color.White else Origin.Sub,
        border = if (glass && !selected) BorderStroke(1.dp, GlassTokens.Highlight) else null,
        modifier = modifier.height(36.dp)
    ) {
        Box(
            modifier = Modifier.height(36.dp).padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

/** 胶囊分段选择器（灰底白块） */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = SkinState.isGlass
    val segShape = RoundedCornerShape(22.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(segShape)
            .background(if (glass) Color.White.copy(alpha = 0.58f) else Origin.Track)
            .then(if (glass) Modifier.border(1.dp, GlassTokens.Highlight, segShape) else Modifier)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { index, text ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .then(
                        if (selected) {
                            Modifier.shadow(2.dp, RoundedCornerShape(18.dp), clip = false)
                        } else {
                            Modifier
                        }
                    )
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (selected) Color.White else Color.Transparent)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) Origin.Blue else Origin.Sub
                )
            }
        }
    }
}

/** 颜色圆点（选中时蓝圈 + 对勾） */
@Composable
fun ColorDot(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) Origin.Blue else Origin.Line,
                shape = CircleShape
            )
            .padding(4.dp)
            .clip(CircleShape)
            .background(color)
            .clickable(onClick = onClick),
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

/** 主操作按钮（蓝底白字胶囊） */
@Composable
fun OriginPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val glass = SkinState.isGlass
    val shape = RoundedCornerShape(26.dp)
    val fill: Brush = when {
        !enabled -> SolidColor(Origin.BlueSoft2)
        glass -> GlassTokens.diagonal(GlassTokens.PrimaryGradient)
        else -> SolidColor(Origin.Blue)
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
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

/** 底部悬浮胶囊导航栏（课表 / 事项 / 成绩 / 设置）；badgeCount 为事项待完成数，显示在「事项」旁 */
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
        color = if (glass) Color(0xE6FFFFFF) else Color.White,
        shadowElevation = if (glass) 0.dp else 12.dp,
        border = BorderStroke(1.dp, if (glass) GlassTokens.Highlight else Color(0xFFEFF2F8))
    ) {
        Row(modifier = Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            items.forEach { (icon, label, index) ->
                val isSelected = selected == index
                val pillBrush: Brush = when {
                    isSelected && glass -> GlassTokens.diagonal(GlassTokens.DockPillGradient)
                    isSelected -> SolidColor(Origin.BlueSoft)
                    else -> SolidColor(Color.Transparent)
                }
                val activeTint = if (glass) Color.White else Origin.Blue
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(23.dp))
                        .background(pillBrush)
                        .clickable { onSelect(index) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = if (isSelected) activeTint else Origin.Faint,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) activeTint else Origin.Sub
                    )
                    if (index == 1 && badgeCount > 0) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Box(
                            modifier = Modifier
                                .height(16.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    when {
                                        isSelected && glass -> Color.White
                                        isSelected -> Origin.Blue
                                        else -> Origin.BlueSoft
                                    }
                                )
                                .padding(horizontal = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (badgeCount > 99) "99+" else "$badgeCount",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) {
                                    if (glass) Origin.Blue else Color.White
                                } else {
                                    Origin.Blue
                                },
                                lineHeight = 12.sp
                            )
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
    FloatingActionButton(
        onClick = onClick,
        shape = CircleShape,
        containerColor = if (glass) Color.Transparent else Origin.Blue,
        contentColor = Color.White,
        elevation = FloatingActionButtonDefaults.elevation(
            defaultElevation = if (glass) 0.dp else 6.dp,
            pressedElevation = if (glass) 0.dp else 8.dp
        ),
        modifier = if (glass) {
            Modifier
                .shadow(16.dp, CircleShape, ambientColor = GlassTokens.ShadowStrong, spotColor = GlassTokens.ShadowStrong)
                .background(GlassTokens.diagonal(GlassTokens.PrimaryGradient), CircleShape)
        } else {
            Modifier
        }
    ) {
        Icon(Icons.Default.Add, contentDescription = "添加", modifier = Modifier.size(26.dp))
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
