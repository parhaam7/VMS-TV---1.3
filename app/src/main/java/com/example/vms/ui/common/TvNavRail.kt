package com.example.vms.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SansFontFamily
import com.example.ui.theme.VmsColors
import com.example.vms.VmsScreen

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TvNavRail(
    activeScreen: VmsScreen,
    onSelectScreen: (VmsScreen) -> Unit,
    onExportHtml: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val liveRequester = remember { FocusRequester() }
    val playbackRequester = remember { FocusRequester() }
    val reportsRequester = remember { FocusRequester() }

    Column(
        modifier = modifier
            .width(84.dp)
            .fillMaxHeight()
            .focusProperties {
                enter = {
                    when (activeScreen) {
                        VmsScreen.Live -> liveRequester
                        VmsScreen.Playback -> playbackRequester
                        VmsScreen.Reports -> reportsRequester
                    }
                }
            }
            .focusGroup()
            .background(VmsColors.SurfaceLow)
            .border(width = 1.dp, color = VmsColors.OutlineVariant.copy(alpha = 0.7f))
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        VmsShieldBadge(size = 48.dp, cornerRadius = 15.dp, iconSize = 25.dp)

        Spacer(modifier = Modifier.height(22.dp))
        HorizontalDivider(
            modifier = Modifier.width(40.dp),
            color = VmsColors.OutlineVariant.copy(alpha = 0.7f),
        )
        Spacer(modifier = Modifier.height(18.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RailNavButton(
                icon = Icons.Rounded.Sensors,
                label = "Live",
                contentDesc = stringResource(R.string.cd_nav_live),
                selected = activeScreen == VmsScreen.Live,
                tag = "nav_rail_live",
                focusRequester = liveRequester,
                onClick = { onSelectScreen(VmsScreen.Live) },
            )
            RailNavButton(
                icon = Icons.Rounded.History,
                label = "Playback",
                contentDesc = stringResource(R.string.cd_nav_playback),
                selected = activeScreen == VmsScreen.Playback,
                tag = "nav_rail_playback",
                focusRequester = playbackRequester,
                onClick = { onSelectScreen(VmsScreen.Playback) },
            )
            RailNavButton(
                icon = Icons.Rounded.AutoAwesome,
                label = "Reports",
                contentDesc = stringResource(R.string.cd_nav_reports),
                selected = activeScreen == VmsScreen.Reports,
                tag = "nav_rail_reports",
                focusRequester = reportsRequester,
                onClick = { onSelectScreen(VmsScreen.Reports) },
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .tvFocusable(
                        cornerRadius = 14.dp,
                        style = TvFocusStyle.Standard,
                        tag = "nav_rail_export_html",
                        onClick = onExportHtml,
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .background(VmsColors.SurfaceContainer)
                    .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = stringResource(R.string.cd_nav_export_html),
                        tint = VmsColors.OnSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "HTML",
                        color = VmsColors.OnSurfaceVariant,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(52.dp)
                    .tvFocusable(
                        cornerRadius = 14.dp,
                        style = TvFocusStyle.Standard,
                        tag = "nav_rail_sign_out",
                        onClick = onSignOut,
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .background(VmsColors.SurfaceContainer)
                    .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = stringResource(R.string.cd_nav_sign_out),
                    tint = VmsColors.OnSurfaceVariant,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

@Composable
private fun RailNavButton(
    icon: ImageVector,
    label: String,
    contentDesc: String,
    selected: Boolean,
    tag: String,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
) {
    val bg = if (selected) VmsColors.Primary else VmsColors.SurfaceContainer
    val tint = if (selected) Color.White else VmsColors.OnSurfaceVariant
    val border = if (selected) VmsColors.PrimaryBright.copy(alpha = 0.45f) else VmsColors.OutlineVariant

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .focusRequester(focusRequester)
                .tvFocusable(
                    cornerRadius = 16.dp,
                    style = TvFocusStyle.Standard,
                    tag = tag,
                    onClick = onClick,
                )
                .clip(RoundedCornerShape(16.dp))
                .background(bg)
                .border(1.dp, border, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = tint,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(
            text = label,
            color = if (selected) VmsColors.OnSurface else VmsColors.OnSurfaceVariant,
            fontFamily = SansFontFamily,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 10.sp,
        )
    }
}
