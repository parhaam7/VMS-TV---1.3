package com.example.vms.ui.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.SansFontFamily
import com.example.ui.theme.VmsColors

@Composable
fun VmsShieldBadge(
    size: Dp = 48.dp,
    cornerRadius: Dp = 16.dp,
    iconSize: Dp = 26.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(VmsColors.Primary),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.VerifiedUser,
            contentDescription = stringResource(R.string.cd_brand_logo),
            tint = Color.White,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Draw-phase-only animated equalizer (zero layout passes and zero per-frame allocations).
 */
@Composable
fun VmsEqualizer(
    color: Color = VmsColors.PrimaryBright,
    height: Dp = 14.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "vms_eq")
    val bar1State = transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eq_1",
    )
    val bar2State = transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(440, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eq_2",
    )
    val bar3State = transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(620, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eq_3",
    )

    Canvas(
        modifier = modifier
            .width(12.dp)
            .height(height),
    ) {
        val barWidth = 2.5.dp.toPx()
        val gap = 2.dp.toPx()
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

        val h1 = size.height * bar1State.value
        val h2 = size.height * bar2State.value
        val h3 = size.height * bar3State.value

        drawRoundRect(
            color = color,
            topLeft = Offset(0f, size.height - h1),
            size = Size(barWidth, h1),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(barWidth + gap, size.height - h2),
            size = Size(barWidth, h2),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset((barWidth + gap) * 2f, size.height - h3),
            size = Size(barWidth, h3),
            cornerRadius = radius,
        )
    }
}

@Composable
fun VmsToastPill(
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(VmsColors.SurfaceHigh.copy(alpha = 0.96f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Text(
            text = message,
            color = VmsColors.OnSurface,
            fontFamily = SansFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
        )
    }
}

@Composable
fun VmsTvInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    tag: String? = null,
    height: Dp = 46.dp,
    cornerRadius: Dp = 12.dp,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    textStyle: TextStyle = TextStyle(
        color = VmsColors.OnSurface,
        fontFamily = SansFontFamily,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
    ),
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(cornerRadius)
    Row(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(VmsColors.SurfaceLowest)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else VmsColors.OutlineVariant,
                shape = shape,
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (leading != null) leading()
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = VmsColors.OnSurfaceVariant.copy(alpha = 0.65f),
                    style = textStyle,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = textStyle,
                cursorBrush = SolidColor(VmsColors.PrimaryBright),
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                modifier = Modifier
                    .then(if (tag != null) Modifier.testTag(tag) else Modifier)
                    .onFocusChanged { focused = it.isFocused }
                    .graphicsLayer { },
            )
        }
        if (trailing != null) trailing()
    }
}
