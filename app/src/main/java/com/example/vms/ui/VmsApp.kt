package com.example.vms.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.VmsColors
import com.example.vms.VmsScreen
import com.example.vms.VmsViewModel
import com.example.vms.ui.common.TvNavRail
import com.example.vms.ui.common.VmsToastPill
import com.example.vms.ui.live.LiveView
import com.example.vms.ui.login.LoginScreen
import com.example.vms.ui.playback.PlaybackView
import com.example.vms.ui.reports.AiReportsView

@Composable
fun VmsApp(
    vm: VmsViewModel = viewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Handle Android TV Remote Back button according to exact VMS hierarchy
    BackHandler(enabled = state.isAuthenticated) {
        if (!vm.handleBack()) {
            // If already at root of Playback or Reports, return to Live View
            if (state.activeScreen != VmsScreen.Live) {
                vm.selectScreen(VmsScreen.Live)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VmsColors.SurfaceDim)
            .safeDrawingPadding()
            .onPreviewKeyEvent { event ->
                if (!state.isAuthenticated || event.type != KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }
                val playbackModalOpen = state.activeScreen == VmsScreen.Playback &&
                    (state.playback.timeDialogOpen || state.playback.speedMenuOpen)
                when (event.key) {
                    Key.MediaPlayPause -> {
                        if (state.activeScreen == VmsScreen.Playback && !playbackModalOpen) {
                            vm.togglePlaybackPlayPause()
                            true
                        } else false
                    }
                    Key.MediaRewind -> {
                        if (state.activeScreen == VmsScreen.Playback && !playbackModalOpen) {
                            vm.seekPlaybackBy(-10.0)
                            true
                        } else false
                    }
                    Key.MediaFastForward -> {
                        if (state.activeScreen == VmsScreen.Playback && !playbackModalOpen) {
                            vm.seekPlaybackBy(30.0)
                            true
                        } else false
                    }
                    Key.Escape -> vm.handleBack()
                    else -> {
                        if (state.activeScreen == VmsScreen.Playback && !playbackModalOpen) {
                            vm.pokePlaybackHud()
                        }
                        false
                    }
                }
            },
    ) {
        if (!state.isAuthenticated) {
            LoginScreen(
                state = state.login,
                onUsernameChange = vm::updateUsername,
                onPasswordChange = vm::updatePassword,
                onToggleShowPassword = vm::toggleShowPassword,
                onCaptchaChange = vm::updateCaptchaInput,
                onRefreshCaptcha = vm::refreshCaptcha,
                onSubmit = vm::submitLogin,
            )
        } else {
            val isFullscreen = (state.activeScreen == VmsScreen.Live && (state.live.fullscreen || state.live.soloSlotIdx != null)) ||
                (state.activeScreen == VmsScreen.Playback && state.playback.fullscreen)

            Row(modifier = Modifier.fillMaxSize()) {
                if (!isFullscreen) {
                    TvNavRail(
                        activeScreen = state.activeScreen,
                        onSelectScreen = vm::selectScreen,
                        onExportHtml = { vm.exportStandaloneHtmlSnapshot(context) },
                        onSignOut = vm::signOut,
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (state.activeScreen) {
                        VmsScreen.Live -> LiveView(state = state.live, vm = vm)
                        VmsScreen.Playback -> PlaybackView(state = state.playback, vm = vm)
                        VmsScreen.Reports -> AiReportsView(state = state.reports, vm = vm)
                    }
                }
            }
        }

        if (state.globalToast != null) {
            VmsToastPill(
                message = state.globalToast!!,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
                    .zIndex(60f),
            )
        }
    }
}
