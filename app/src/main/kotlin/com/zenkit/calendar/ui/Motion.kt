package com.zenkit.calendar.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState

/** 全 App 统一的动效节奏：页面切换轻快、按压回弹紧致、大场景不过冲。 */
internal object CalendarMotion {
    const val PageMillis = 300
    const val ViewMillis = 260
    const val ScreenMillis = 320
    val enterEasing: Easing = FastOutSlowInEasing
    val exitEasing: Easing = FastOutLinearInEasing
    val fadeIn: FiniteAnimationSpec<Float> = tween(durationMillis = 210, easing = LinearOutSlowInEasing)
    val fadeOut: FiniteAnimationSpec<Float> = tween(durationMillis = 150, easing = FastOutLinearInEasing)
    val pressSpring = spring<Float>(dampingRatio = 0.62f, stiffness = 1100f, visibilityThreshold = 0.001f)
    val settleSpring = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 420f)
}

/**
 * 统一的可点击容器：外圈按压缩放 + 圆角裁剪 + 背景 + 水波纹 + 触感反馈 + 无障碍语义。
 * 调用方在末尾追加 `.padding(...)` 即可让点击热区覆盖整块。
 * [role] 默认按普通按钮朗读；可选单选/页签类控件传 [Role.RadioButton]/[Role.Tab]，
 * 并通过 [selected]（选中态）或 [toggle]（开关态）让读屏播报当前状态。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.tappable(
    onClick: () -> Unit,
    shape: Shape = RectangleShape,
    backgroundColor: Color = Color.Transparent,
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    haptic: HapticFeedbackType? = HapticFeedbackType.TextHandleMove,
    onClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    border: BorderStroke? = null,
    role: Role? = Role.Button,
    selected: Boolean? = null,
    toggle: ToggleableState? = null,
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = CalendarMotion.pressSpring,
        label = "pressScale",
    )
    val haptics = LocalHapticFeedback.current
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(if (border != null) Modifier.border(border, shape) else Modifier)
        .clip(shape)
        .background(backgroundColor)
        .then(
            if (selected != null || toggle != null) {
                Modifier.semantics {
                    if (selected != null) this.selected = selected
                    if (toggle != null) toggleableState = toggle
                }
            } else {
                Modifier
            },
        )
        .then(
            if (onLongClick != null) {
                Modifier.combinedClickable(
                    interactionSource = interaction,
                    indication = ripple(),
                    enabled = enabled,
                    onClickLabel = onClickLabel,
                    role = role,
                    onLongClickLabel = onLongClickLabel,
                    onLongClick = {
                        if (haptic != null) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        onLongClick()
                    },
                    onClick = {
                        if (haptic != null) haptics.performHapticFeedback(haptic)
                        onClick()
                    },
                )
            } else {
                Modifier.clickable(
                    interactionSource = interaction,
                    indication = ripple(),
                    enabled = enabled,
                    onClickLabel = onClickLabel,
                    role = role,
                ) {
                    if (haptic != null) haptics.performHapticFeedback(haptic)
                    onClick()
                }
            },
        )
}

/** 视图模式切换：淡入 + 轻微放大，避免硬切。 */
internal fun viewSwitchTransition(): ContentTransform =
    (fadeIn(CalendarMotion.fadeIn) + scaleIn(initialScale = 0.985f, animationSpec = tween(CalendarMotion.ViewMillis, easing = CalendarMotion.enterEasing))) togetherWith
        fadeOut(CalendarMotion.fadeOut)

/** 翻页：按方向水平滑入滑出，配合淡入淡出。 */
internal fun pageTurnTransition(forward: Boolean): ContentTransform {
    val dir = if (forward) 1 else -1
    val enter = slideInHorizontally(
        animationSpec = tween(CalendarMotion.PageMillis, easing = CalendarMotion.enterEasing),
    ) { width -> dir * width / 4 } + fadeIn(CalendarMotion.fadeIn)
    val exit = slideOutHorizontally(
        animationSpec = tween(CalendarMotion.PageMillis - 40, easing = CalendarMotion.exitEasing),
    ) { width -> -dir * width / 5 } + fadeOut(tween(140, easing = CalendarMotion.exitEasing))
    return enter togetherWith exit
}

/** 屏幕级浮层转场：编辑器像底部弹层一样整块从底部升起/降下，搜索从上方轻落。 */
internal fun editorEnter(): EnterTransition =
    slideInVertically(animationSpec = tween(CalendarMotion.ScreenMillis, easing = CalendarMotion.enterEasing)) { height -> height } +
        fadeIn(tween(200, easing = LinearOutSlowInEasing))

internal fun editorExit(): ExitTransition =
    slideOutVertically(animationSpec = tween(CalendarMotion.ScreenMillis - 40, easing = CalendarMotion.enterEasing)) { height -> height } +
        fadeOut(tween(180))

internal fun searchEnter(): EnterTransition =
    slideInVertically(animationSpec = tween(CalendarMotion.ScreenMillis, easing = CalendarMotion.enterEasing)) { height -> -height / 5 } +
        fadeIn(tween(220))

internal fun searchExit(): ExitTransition =
    slideOutVertically(animationSpec = tween(220, easing = CalendarMotion.enterEasing)) { height -> -height / 5 } +
        fadeOut(tween(180))
