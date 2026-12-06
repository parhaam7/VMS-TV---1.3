package com.example.vms.ui.common

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ui.theme.VmsColors

enum class TvFocusStyle(
    val scale: Float,
    val innerStrokeDp: Dp,
    val haloStrokeDp: Dp,
    val innerColor: Color,
    val haloColor: Color,
) {
    Standard(
        scale = 1.055f,
        innerStrokeDp = 3.dp,
        haloStrokeDp = 6.dp,
        innerColor = Color.White,
        haloColor = VmsColors.Primary.copy(alpha = 0.44f),
    ),
    Subtle(
        scale = 1.045f,
        innerStrokeDp = 2.5.dp,
        haloStrokeDp = 5.dp,
        innerColor = Color.White,
        haloColor = VmsColors.Primary.copy(alpha = 0.38f),
    ),
    Tile(
        scale = 1.02f,
        innerStrokeDp = 3.dp,
        haloStrokeDp = 6.dp,
        innerColor = Color.White,
        haloColor = VmsColors.Primary.copy(alpha = 0.44f),
    ),
    ReportRow(
        scale = 1.007f,
        innerStrokeDp = 2.dp,
        haloStrokeDp = 5.dp,
        innerColor = VmsColors.OnSurface,
        haloColor = VmsColors.Primary.copy(alpha = 0.36f),
    ),
}

private val TvEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

private fun KeyEvent.isTvConfirmKey(): Boolean {
    return key == Key.DirectionCenter || key == Key.Enter || key == Key.NumPadEnter
}

fun Modifier.tvFocusable(
    cornerRadius: Dp = 14.dp,
    style: TvFocusStyle = TvFocusStyle.Standard,
    enabled: Boolean = true,
    tag: String? = null,
    onFocusedChange: ((Boolean) -> Unit)? = null,
    onKeyEvent: ((KeyEvent) -> Boolean)? = null,
    onClick: (() -> Unit)? = null,
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    var pendingKeyClick by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val scale by animateFloatAsState(
        targetValue = if (isFocused && enabled) style.scale else 1f,
        animationSpec = tween(durationMillis = 175, easing = TvEase),
        label = "tv_focus_scale",
    )

    val base = if (tag != null) this.testTag(tag) else this

    base
        .zIndex(if (isFocused) 25f else 0f)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .drawWithContent {
            drawContent()
            if (isFocused && enabled) {
                val rPx = cornerRadius.toPx()
                val haloPx = style.haloStrokeDp.toPx()
                val innerPx = style.innerStrokeDp.toPx()
                // Outer soft crimson halo
                drawRoundRect(
                    color = style.haloColor,
                    topLeft = Offset(-haloPx / 2f, -haloPx / 2f),
                    size = Size(size.width + haloPx, size.height + haloPx),
                    cornerRadius = CornerRadius(rPx + haloPx / 2f, rPx + haloPx / 2f),
                    style = Stroke(width = haloPx),
                )
                // Inner crisp white TV ring
                drawRoundRect(
                    color = style.innerColor,
                    topLeft = Offset(-innerPx / 2f, -innerPx / 2f),
                    size = Size(size.width + innerPx, size.height + innerPx),
                    cornerRadius = CornerRadius(rPx + innerPx / 2f, rPx + innerPx / 2f),
                    style = Stroke(width = innerPx),
                )
            }
        }
        .onFocusChanged { state ->
            val nowFocused = state.isFocused
            if (!nowFocused) {
                pendingKeyClick = false
            }
            if (isFocused != nowFocused) {
                isFocused = nowFocused
                onFocusedChange?.invoke(nowFocused)
            }
        }
        .onPreviewKeyEvent { event ->
            if (onKeyEvent != null && onKeyEvent(event)) {
                return@onPreviewKeyEvent true
            }
            if (enabled && onClick != null && event.isTvConfirmKey()) {
                return@onPreviewKeyEvent when (event.type) {
                    KeyEventType.KeyDown -> {
                        if (event.nativeKeyEvent.repeatCount == 0) {
                            pendingKeyClick = true
                        }
                        true
                    }

                    KeyEventType.KeyUp -> {
                        // Fire click ONLY if KeyDown originated on this same focused element.
                        // Always consume stray KeyUp events so a screen/focus transition never
                        // triggers an accidental click on the newly focused element (e.g. nav rail).
                        val shouldClick = pendingKeyClick
                        pendingKeyClick = false
                        if (shouldClick) {
                            onClick()
                        }
                        true
                    }

                    else -> false
                }
            }
            false
        }
        .then(
            if (onClick != null) {
                // Modifier.clickable already provides a single FocusTargetNode + pointer/semantics click.
                // Do NOT chain a duplicate .focusable() after it.
                Modifier.clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
            } else {
                Modifier.focusable(enabled = enabled, interactionSource = interactionSource)
            },
        )
}
