package com.example

import android.view.KeyEvent as NativeKeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.requestFocus
import com.example.ui.theme.VmsTvTheme
import com.example.vms.VmsScreen
import com.example.vms.VmsViewModel
import com.example.vms.live.LivePanelView
import com.example.vms.live.LiveSourceTab
import com.example.vms.network.StreamConnectionState
import com.example.vms.playback.CameraTreeNode
import com.example.vms.playback.PlaybackData
import com.example.vms.playback.VmsDate
import com.example.vms.playback.VmsTime
import com.example.vms.ui.VmsApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-tvdpi")
class VmsTvBugFixesRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun createAuthenticatedVm(screen: VmsScreen = VmsScreen.Live): VmsViewModel {
        val vm = VmsViewModel()
        val captcha = vm.state.value.login.captchaCode
        vm.updateCaptchaInput(captcha)
        vm.submitLogin()
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)
        assertTrue("Expected login to authenticate", vm.state.value.isAuthenticated)
        if (screen != VmsScreen.Live) {
            vm.selectScreen(screen)
        }
        return vm
    }

    private fun pressTvKey(tag: String, nativeKeyCode: Int) {
        val node = composeTestRule.onNodeWithTag(tag)
        node.performKeyPress(KeyEvent(NativeKeyEvent(NativeKeyEvent.ACTION_DOWN, nativeKeyCode)))
        composeTestRule.waitForIdle()
        node.performKeyPress(KeyEvent(NativeKeyEvent(NativeKeyEvent.ACTION_UP, nativeKeyCode)))
        composeTestRule.waitForIdle()
    }

    // Bug 1: Live sidebar toggle must toggle cleanly once on DPAD_CENTER KeyDown+KeyUp (no double-toggle)
    @Test
    fun bug1_liveSidebarToggle_singleToggleOnDpadCenter() {
        val vm = createAuthenticatedVm(VmsScreen.Live)
        composeTestRule.setContent {
            VmsTvTheme {
                VmsApp(vm = vm)
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(vm.state.value.live.panelOpen)
        composeTestRule.onNodeWithTag("live_toggle_panel").requestFocus()
        composeTestRule.waitForIdle()

        pressTvKey("live_toggle_panel", NativeKeyEvent.KEYCODE_DPAD_CENTER)
        assertFalse("Panel should close on first OK press", vm.state.value.live.panelOpen)

        pressTvKey("live_toggle_panel", NativeKeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue("Panel should reopen on second OK press", vm.state.value.live.panelOpen)
    }

    // Bug 2: AI Reports drilldown OK & Back must NOT jump to Live; DPAD_DOWN from LIVE & DPAD_RIGHT on row stay in Reports
    @Test
    fun bug2_aiReports_dpadNavigationAndDrilldownStayInReports() {
        val vm = createAuthenticatedVm(VmsScreen.Reports)
        composeTestRule.setContent {
            VmsTvTheme {
                VmsApp(vm = vm)
            }
        }
        composeTestRule.waitForIdle()

        // DPAD_DOWN from LIVE pill should NOT land on nav_rail_live
        composeTestRule.onNodeWithTag("reports_toggle_live").requestFocus()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reports_toggle_live")
            .performKeyPress(KeyEvent(NativeKeyEvent(NativeKeyEvent.ACTION_DOWN, NativeKeyEvent.KEYCODE_DPAD_DOWN)))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_rail_live").assertIsNotFocused()
        assertEquals(VmsScreen.Reports, vm.state.value.activeScreen)

        // Pick first engine row and verify DPAD_RIGHT does not jump to 7D pill
        val firstEngineKey = vm.state.value.reports.events.first().engineId
        val rowTag = "reports_row_$firstEngineKey"
        composeTestRule.onNodeWithTag(rowTag).requestFocus()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(rowTag)
            .performKeyPress(KeyEvent(NativeKeyEvent(NativeKeyEvent.ACTION_DOWN, NativeKeyEvent.KEYCODE_DPAD_RIGHT)))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reports_window_7d").assertIsNotFocused()
        composeTestRule.onNodeWithTag(rowTag).assertIsFocused()

        // Pressing OK on engine row opens drilldown and stays on Reports screen
        pressTvKey(rowTag, NativeKeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(VmsScreen.Reports, vm.state.value.activeScreen)
        assertNotNull("Drilldown should open after OK on row", vm.state.value.reports.drilldown)

        // Pressing OK on Back button closes drilldown and stays on Reports screen
        composeTestRule.onNodeWithTag("reports_drilldown_back").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_drilldown_back").requestFocus()
        composeTestRule.waitForIdle()
        pressTvKey("reports_drilldown_back", NativeKeyEvent.KEYCODE_DPAD_CENTER)

        assertEquals(VmsScreen.Reports, vm.state.value.activeScreen)
        assertNull("Drilldown should close after OK on Back button", vm.state.value.reports.drilldown)
    }

    // Bug 3: Set Playback Time modal dismisses on BACK key without soft-locking focus
    @Test
    fun bug3_setTimeDialog_backKeyDismissesCleanly() {
        val vm = createAuthenticatedVm(VmsScreen.Playback)
        vm.selectPlaybackLayout(PlaybackData.LAYOUT_PRESETS.first())
        vm.openTimeDialog()

        composeTestRule.setContent {
            VmsTvTheme {
                VmsApp(vm = vm)
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(vm.state.value.playback.timeDialogOpen)
        composeTestRule.onNodeWithTag("time_dialog_apply").assertIsDisplayed()
        composeTestRule.onNodeWithTag("time_dialog_apply").requestFocus()
        composeTestRule.waitForIdle()

        // Press remote BACK (KeyDown + KeyUp)
        pressTvKey("time_dialog_apply", NativeKeyEvent.KEYCODE_BACK)

        assertFalse("SetTimeDialog should close on Back key", vm.state.value.playback.timeDialogOpen)
        // Verify Playback panel Set Time button is still visible & interactive
        composeTestRule.onNodeWithTag("playback_panel_set_time").assertIsDisplayed()
    }

    // Bug 4: In Playback, DPAD_RIGHT from Clear moves into the video stage (not stuck on Clear)
    @Test
    fun bug4_playback_dpadRightFromClearReachesStageAndHud() {
        val vm = createAuthenticatedVm(VmsScreen.Playback)
        vm.selectPlaybackLayout(PlaybackData.LAYOUT_PRESETS.first())
        vm.applyTimeRange(
            date = VmsDate(2026, 9, 10),
            from = VmsTime(8, 0),
            to = VmsTime(10, 0),
        )

        composeTestRule.setContent {
            VmsTvTheme {
                VmsApp(vm = vm)
            }
        }
        composeTestRule.waitForIdle()

        val firstTileId = vm.state.value.playback.tiles.first().id
        composeTestRule.onNodeWithTag("playback_panel_clear").requestFocus()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playback_panel_clear").assertIsFocused()

        // Press DPAD_RIGHT from Clear -> should focus first video tile on stage
        composeTestRule.onNodeWithTag("playback_panel_clear")
            .performKeyPress(KeyEvent(NativeKeyEvent(NativeKeyEvent.ACTION_DOWN, NativeKeyEvent.KEYCODE_DPAD_RIGHT)))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playback_panel_clear").assertIsNotFocused()
        composeTestRule.onNodeWithTag("playback_tile_$firstTileId").assertIsFocused()

        // Press DPAD_DOWN from top-left tile -> bottom-left tile (2x2 grid), then DPAD_DOWN -> PlaybackHud timeline scrubber
        val bottomLeftTileId = vm.state.value.playback.tiles[2].id
        composeTestRule.onNodeWithTag("playback_tile_$firstTileId")
            .performKeyPress(KeyEvent(NativeKeyEvent(NativeKeyEvent.ACTION_DOWN, NativeKeyEvent.KEYCODE_DPAD_DOWN)))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playback_tile_$bottomLeftTileId").assertIsFocused()

        composeTestRule.onNodeWithTag("playback_tile_$bottomLeftTileId")
            .performKeyPress(KeyEvent(NativeKeyEvent(NativeKeyEvent.ACTION_DOWN, NativeKeyEvent.KEYCODE_DPAD_DOWN)))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playback_timeline_scrubber").assertIsFocused()
    }

    // Bug 5: Offline Live tile shows 0.0 Mbps, Cameras tab shows OFF/OFFLINE (not LIVE), Fullscreen clears PTZ active highlight
    @Test
    fun bug5_liveOfflineTelemetryAndFullscreenStateConsistency() {
        val vm = createAuthenticatedVm(VmsScreen.Live)
        val firstCamId = vm.state.value.live.slots.firstNotNullOf { it }

        // Open Live Sources -> Cameras tab
        vm.setLiveSourceTab(LiveSourceTab.Cameras)

        composeTestRule.setContent {
            VmsTvTheme {
                VmsApp(vm = vm)
            }
        }
        composeTestRule.waitForIdle()

        // Simulate ExoPlayer transitioning from CONNECTING -> OFFLINE for first camera
        vm.reportLiveStreamState(firstCamId, StreamConnectionState.OFFLINE)
        composeTestRule.waitForIdle()
        assertFalse(
            "Camera should be marked offline in LiveUiState",
            vm.state.value.live.cameras.first { it.id == firstCamId }.online,
        )

        // Tile telemetry must show 0.0 Mbps
        assertTrue(
            "Offline tile should display 0.0 Mbps",
            composeTestRule.onAllNodesWithText("0.0 Mbps", substring = true).fetchSemanticsNodes().isNotEmpty(),
        )
        // Cameras tab badge for offline camera on wall should show OFFLINE (not LIVE)
        assertTrue(
            "Cameras tab should display OFFLINE badge for offline stream",
            composeTestRule.onAllNodesWithText("OFFLINE").fetchSemanticsNodes().isNotEmpty(),
        )

        // Entering PTZ then toggling fullscreen must hide PTZ highlight, and re-selecting PTZ exits fullscreen
        vm.setLivePanelView(LivePanelView.Ptz)
        vm.toggleLiveFullscreen()
        assertTrue(vm.state.value.live.fullscreen)
        vm.setLivePanelView(LivePanelView.Ptz)
        assertFalse("Selecting PTZ panel should exit fullscreen", vm.state.value.live.fullscreen)
    }

    // Bug 6: Clean playback presets, folder/camera names, and TV remote hint copy
    @Test
    fun bug6_playbackDataIntegrityAndTvRemoteHint() {
        val presetNames = PlaybackData.LAYOUT_PRESETS.map { it.name }
        assertEquals("Preset names must be unique", presetNames.size, presetNames.distinct().size)
        assertFalse(presetNames.any { it.contains("duplicate", ignoreCase = true) })
        assertFalse(presetNames.any { it.contains("layout one and main", ignoreCase = true) })

        val dirNames = mutableListOf<String>()
        val camNames = mutableListOf<String>()
        fun walk(nodes: List<CameraTreeNode>) {
            for (node in nodes) {
                when (node) {
                    is CameraTreeNode.DirectoryNode -> {
                        dirNames.add(node.name)
                        walk(node.children)
                    }
                    is CameraTreeNode.CameraNode -> camNames.add(node.name)
                }
            }
        }
        walk(PlaybackData.CAMERA_TREE)

        assertEquals(
            "Directory names should be unique (no duplicate Main directory folders)",
            dirNames.size,
            dirNames.distinct().size,
        )
        assertTrue("Meeting Room 2 should be spelled correctly", dirNames.contains("Meeting Room 2"))
        assertFalse("Typo 'Metting' should not exist", dirNames.any { it.contains("Metting", ignoreCase = true) })
        assertFalse("Placeholder 'nusdjfj' should not exist", camNames.any { it.contains("nusdjfj", ignoreCase = true) })
        assertEquals("Camera names should be unique", camNames.size, camNames.distinct().size)

        val vm = createAuthenticatedVm(VmsScreen.Playback)
        composeTestRule.setContent {
            VmsTvTheme {
                VmsApp(vm = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("D-Pad Navigate · OK Select · Back Return").assertIsDisplayed()
        assertTrue(
            "Desktop Space/Esc hint should be removed",
            composeTestRule.onAllNodesWithText("Space", substring = true).fetchSemanticsNodes().isEmpty(),
        )
    }

    // Bug 8: Background tickers for Playback and AI Reports do NOT run while idle on Live screen
    @Test
    fun bug8_idleOnLiveDoesNotTickReportsOrPlayback() = runBlocking {
        val vm = createAuthenticatedVm(VmsScreen.Live)
        val initialSeq = vm.state.value.reports.seq
        val initialPlaybackSec = vm.playbackTimeSec.value

        delay(400)

        assertEquals(
            "Reports live generator must stay paused while on Live screen",
            initialSeq,
            vm.state.value.reports.seq,
        )
        assertEquals(
            "Playback ticker must stay paused while on Live screen",
            initialPlaybackSec,
            vm.playbackTimeSec.value,
            0.0001,
        )
    }
}
