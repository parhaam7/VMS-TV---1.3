package com.example.vms.ui.login

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SansFontFamily
import com.example.ui.theme.VmsColors
import com.example.vms.LoginUiState
import com.example.vms.auth.AuthEngine
import com.example.vms.ui.common.TvFocusStyle
import com.example.vms.ui.common.VmsShieldBadge
import com.example.vms.ui.common.VmsTvInputBox
import com.example.vms.ui.common.tvFocusable
import kotlin.random.Random

@Composable
fun LoginScreen(
    state: LoginUiState,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onToggleShowPassword: () -> Unit,
    onCaptchaChange: (String) -> Unit,
    onRefreshCaptcha: () -> Unit,
    onSubmit: () -> Unit,
) {
    val captchaRequired = AuthEngine.isCaptchaRequired(state.failCount)
    val submitFocusRequester = remember { FocusRequester() }
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        runCatching { submitFocusRequester.requestFocus() }
    }

    LaunchedEffect(state.shakeCounter) {
        if (state.shakeCounter > 0) {
            listOf(-14f, 12f, -8f, 6f, 0f).forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(70))
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VmsColors.SurfaceDim)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1600.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(VmsColors.SurfaceLow)
                .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(28.dp)),
        ) {
            // Left Login Form Card (420..510dp)
            Column(
                modifier = Modifier
                    .widthIn(min = 420.dp, max = 510.dp)
                    .fillMaxHeight()
                    .background(VmsColors.SurfaceLow)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 40.dp, vertical = 36.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                // Brand Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    VmsShieldBadge(size = 52.dp, cornerRadius = 16.dp, iconSize = 28.dp)
                    Column {
                        Text(
                            text = stringResource(R.string.brand_title),
                            color = VmsColors.OnSurface,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            letterSpacing = 0.6.sp,
                        )
                        Text(
                            text = stringResource(R.string.brand_subtitle),
                            color = VmsColors.OnSurfaceVariant,
                            fontFamily = SansFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(34.dp))

                Text(
                    text = "Welcome Back!",
                    color = VmsColors.OnSurface,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    letterSpacing = (-0.5).sp,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (captchaRequired) {
                        "You can login here or create an account."
                    } else {
                        "You can login here."
                    },
                    color = VmsColors.OnSurfaceVariant,
                    fontFamily = SansFontFamily,
                    fontSize = 14.sp,
                )

                Spacer(modifier = Modifier.height(26.dp))

                // Error alert with shake
                if (state.error != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { translationX = shakeOffset.value }
                            .clip(RoundedCornerShape(14.dp))
                            .background(VmsColors.PrimaryContainer.copy(alpha = 0.72f))
                            .border(1.dp, VmsColors.Primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Login error",
                            tint = VmsColors.PrimaryBright,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = state.error,
                            color = VmsColors.OnPrimaryContainer,
                            fontFamily = SansFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                }

                // Username Field
                FieldLabel("Username")
                Spacer(modifier = Modifier.height(6.dp))
                VmsTvInputBox(
                    value = state.username,
                    onValueChange = onUsernameChange,
                    placeholder = "Enter username",
                    tag = "login_username_input",
                    height = 50.dp,
                    cornerRadius = 14.dp,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    leading = {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = VmsColors.OnSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Password Field
                FieldLabel("Password")
                Spacer(modifier = Modifier.height(6.dp))
                VmsTvInputBox(
                    value = state.password,
                    onValueChange = onPasswordChange,
                    placeholder = "Enter password",
                    tag = "login_password_input",
                    height = 50.dp,
                    cornerRadius = 14.dp,
                    visualTransformation = if (state.showPassword) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = if (captchaRequired) ImeAction.Next else ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                    leading = {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = VmsColors.OnSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    trailing = {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .tvFocusable(
                                    cornerRadius = 10.dp,
                                    style = TvFocusStyle.Subtle,
                                    tag = "login_toggle_password",
                                    onClick = onToggleShowPassword,
                                )
                                .clip(RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (state.showPassword) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (state.showPassword) "Hide password" else "Show password",
                                tint = VmsColors.OnSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                // CAPTCHA section after 3 failed attempts
                if (captchaRequired) {
                    Spacer(modifier = Modifier.height(18.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(VmsColors.SurfaceContainer)
                            .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = VmsColors.Warning,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Security Verification",
                                    color = VmsColors.OnSurface,
                                    fontFamily = SansFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .tvFocusable(
                                        cornerRadius = 99.dp,
                                        style = TvFocusStyle.Subtle,
                                        tag = "login_refresh_captcha",
                                        onClick = onRefreshCaptcha,
                                    )
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(VmsColors.SurfaceHigh)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "New code",
                                    tint = VmsColors.OnSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "New code",
                                    color = VmsColors.OnSurface,
                                    fontFamily = SansFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp,
                                )
                            }
                        }

                        CaptchaCanvas(
                            code = state.captchaCode,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp),
                        )

                        VmsTvInputBox(
                            value = state.captchaInput,
                            onValueChange = onCaptchaChange,
                            placeholder = "Enter the 8-character code",
                            tag = "login_captcha_input",
                            height = 46.dp,
                            cornerRadius = 12.dp,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = VmsColors.OnSurface,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                letterSpacing = 2.sp,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(26.dp))

                // Primary Submit Pill Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .focusRequester(submitFocusRequester)
                        .tvFocusable(
                            cornerRadius = 999.dp,
                            style = TvFocusStyle.Standard,
                            enabled = !state.submitting,
                            tag = "login_submit_button",
                            onClick = onSubmit,
                        )
                        .clip(RoundedCornerShape(999.dp))
                        .background(VmsColors.Primary),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.submitting) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Signing in…",
                                color = Color.White,
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                            )
                        }
                    } else {
                        Text(
                            text = "Login to account",
                            color = Color.White,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Operator demo credentials pre-filled · Press OK to enter",
                    color = VmsColors.OnSurfaceVariant.copy(alpha = 0.7f),
                    fontFamily = SansFontFamily,
                    fontSize = 12.sp,
                )
            }

            // Right Showcase Image Column
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(VmsColors.SurfaceLowest),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.login_showcase),
                    contentDescription = stringResource(R.string.cd_login_showcase),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    VmsColors.SurfaceLow.copy(alpha = 0.55f),
                                    Color.Transparent,
                                    VmsColors.SurfaceDim.copy(alpha = 0.35f),
                                ),
                            ),
                        ),
                )
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        color = VmsColors.OnSurfaceVariant,
        fontFamily = SansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
    )
}

@Composable
private fun CaptchaCanvas(
    code: String,
    modifier: Modifier = Modifier,
) {
    val seed = remember(code) { code.hashCode() }
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(VmsColors.SurfaceLowest)
            .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(12.dp)),
    ) {
        val rnd = Random(seed)
        val w = size.width
        val h = size.height

        // Interference Bezier curves
        repeat(4) { i ->
            val path = Path().apply {
                moveTo(0f, rnd.nextFloat() * h)
                cubicTo(
                    w * 0.33f,
                    rnd.nextFloat() * h,
                    w * 0.66f,
                    rnd.nextFloat() * h,
                    w,
                    rnd.nextFloat() * h,
                )
            }
            drawPath(
                path = path,
                color = if (i % 2 == 0) VmsColors.Primary.copy(alpha = 0.32f) else Color.White.copy(alpha = 0.15f),
                style = Stroke(width = 1.6f),
            )
        }

        // Noise dots
        repeat(48) {
            drawCircle(
                color = Color.White.copy(alpha = 0.14f + rnd.nextFloat() * 0.16f),
                radius = 1.2f + rnd.nextFloat() * 1.4f,
                center = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h),
            )
        }

        // Rotated JetBrains Mono characters
        drawIntoCanvas { canvas ->
            val paint = Paint().apply {
                isAntiAlias = true
                textSize = h * 0.48f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val stepX = w / (code.length + 1)
            code.forEachIndexed { index, ch ->
                val cx = stepX * (index + 1)
                val cy = h * 0.65f + (rnd.nextFloat() - 0.5f) * h * 0.18f
                val angle = (rnd.nextFloat() - 0.5f) * 32f
                paint.color = if (index % 2 == 0) {
                    VmsColors.PrimaryBright.toArgb()
                } else {
                    VmsColors.OnSurface.toArgb()
                }
                canvas.nativeCanvas.save()
                canvas.nativeCanvas.rotate(angle, cx, cy)
                canvas.nativeCanvas.drawText(ch.toString(), cx, cy, paint)
                canvas.nativeCanvas.restore()
            }
        }
    }
}
