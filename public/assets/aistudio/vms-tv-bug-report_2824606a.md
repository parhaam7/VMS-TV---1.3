# VMS TV — Live Android TV QA & Bug Report

This report documents bugs observed during live on-device testing of **VMS TV** (`com.aistudio.vmstv.qkxmpz`, v1.0, Jetpack Compose) on an Android TV device using D-Pad remote events (`DPAD_UP/DOWN/LEFT/RIGHT`, `DPAD_CENTER`, `ENTER`, `BACK`), direct pointer taps for comparison, screenshots, and `logcat`.

## Test Environment
- **Device:** TCL Smart TV (`m7332_eu`, AOSP Android 9 / SDK 28, `armeabi-v7a`)
- **Display:** 1920x1080 (240 dpi, 1280x720dp, `television` / `dpad` config)
- **Hardware:** 4-core CPU, Mali-G52 GPU, 1.5 GB RAM
- **App:** `com.aistudio.vmstv.qkxmpz` (`com.example.MainActivity`, Jetpack Compose)

---

## 1. Critical — D-Pad Remote & Focus Bugs

### Bug 1: Live Sidebar Toggle Button Does Not Work with Remote (`DPAD_CENTER` / `ENTER`)
- **Where:** `Live` screen, top toolbar (sidebar collapse/expand button on the left of the stage header).
- **Steps to Reproduce:**
  1. Open the `Live` screen with the sidebar open.
  2. Focus the sidebar toggle button using the D-Pad.
  3. Press `DPAD_CENTER` (OK) or `ENTER`.
- **Actual Behavior:** Nothing happens; the sidebar stays open. Even if collapsed via pointer/touch, focusing the expand button and pressing `DPAD_CENTER` does not reopen it. By contrast, a direct pointer `tap` toggles the sidebar immediately, and the adjacent `AI 3` button responds to `DPAD_CENTER`.
- **Expected Behavior:** Pressing `DPAD_CENTER` or `ENTER` on the focused sidebar toggle button collapses/expands the sidebar cleanly.
- **Likely Root Cause & Fix:**
  - Either the button handles both `Modifier.clickable` and a manual `onKeyEvent` (causing a double-toggle on `KeyDown` + `KeyUp` that cancels itself out), or the click action is wired only to pointer input instead of standard Compose TV focus/click handling.
  - Use a single click path (e.g., `androidx.tv.material3` clickable surface/button, or `Modifier.clickable` without a duplicate `onKeyEvent` toggle, or consume `KeyEventType.KeyUp` only).

### Bug 2: In `AI Reports`, Pressing `OK` on an Engine Row or Detail Back Button Jumps to `Live`
- **Where:** `Reports` (`AI Reports` overview and engine detail screen, e.g., `Object Detection`).
- **Steps to Reproduce:**
  1. Switch to `Reports` using the left navigation rail.
  2. **Case A (Engine row):** Press `DPAD_RIGHT` to focus the first engine row (`Object Detection`, white focus ring clearly visible), then press `DPAD_CENTER` (OK).
  3. **Case B (Detail back button):** Open `Object Detection` (currently only possible via direct pointer `tap`), move D-Pad focus onto the top-left `<-` Back button, then press `DPAD_CENTER` (OK).
  4. **Case C (Broken directional traversal):** Focus the green `LIVE` pill in the `AI Reports` header and press `DPAD_DOWN`. Or focus the `Object Detection` row and press `DPAD_RIGHT`.
- **Actual Behavior:**
  - **Case A & B:** Instead of opening `Object Detection` (or returning to the overview), the entire app switches to the **`Live`** tab and focus lands on the **`Live`** icon in the left navigation rail. (Direct pointer `tap` on `Object Detection` opens the detail view properly.)
  - **Case C:** Pressing `DPAD_DOWN` from the `LIVE` pill jumps focus out of the content area onto the **`Live`** icon in the left rail (so pressing `OK` next unexpectedly jumps to `Live`). Pressing `DPAD_RIGHT` from the `Object Detection` row jumps focus all the way up to the `7D` button in the top-right corner.
- **Expected Behavior:**
  - Pressing `DPAD_CENTER` on an engine row opens that engine's detail screen.
  - Pressing `DPAD_CENTER` on the detail `<-` button returns to the `AI Reports` overview.
  - `DPAD_DOWN` from the header enters the engine/event list; `DPAD_LEFT` from the list returns to the active rail item (`Reports`), not `Live`.
- **Likely Root Cause & Fix:**
  - A `KeyEvent` (`DPAD_CENTER` `KeyDown`/`KeyUp`) leak or focus reset to the first focusable item in the left rail (`Live`) during live recompositions of `AI Reports` (e.g., `KeyDown` triggers recomposition/focus reset to rail index 0, and `KeyUp` clicks `Live`).
  - Isolate live ticker/counter recompositions from the focusable list container, preserve stable `key`s in `LazyColumn`, wrap the left rail and main content in separate `focusGroup()` / `focusRestorer()` containers, and ensure `DPAD_CENTER` is properly consumed on the focused row/button.

### Bug 3: `Set Playback Time` Modal Ignores `BACK` Key and Loses Focus (Soft-Lock)
- **Where:** `Playback` -> `Set time` modal (`Set Playback Time`).
- **Steps to Reproduce:**
  1. Open `Playback`, select a layout, and activate `Set time` to open the `Set Playback Time` modal. (Initial focus lands on `Start Playback`.)
  2. Press `BACK` on the remote.
  3. Press `DPAD_UP` or `DPAD_DOWN`.
- **Actual Behavior:** Pressing `BACK` does **not** close the modal; instead it clears focus completely. Subsequent `DPAD_UP` / `DPAD_DOWN` presses fail to restore focus anywhere inside the dialog, leaving TV remote users trapped until a mouse/touch input is used.
- **Expected Behavior:** Pressing `BACK` dismisses the `Set Playback Time` modal and restores focus to the `Set time` button. D-Pad navigation should also move cleanly across `Quick Ranges`, calendar days, `FROM`/`TO` pickers, `Cancel`, and `Start Playback`.
- **Likely Root Cause & Fix:**
  - Add a `BackHandler` (or use `Dialog` with `DialogProperties(dismissOnBackPress = true)`) that closes the modal and restores focus to the trigger.
  - Request initial focus inside the modal via a `FocusRequester` and verify focus traversal order (`focusProperties`) so focus cannot escape or become null.

### Bug 4: `Playback` Stage and Bottom Transport Bar Unreachable via D-Pad
- **Where:** `Playback` screen when a layout is loaded and playing.
- **Steps to Reproduce:**
  1. In `Playback`, load a layout (e.g., `moderator dide negar`) and start playback.
  2. Move focus to the `Clear` button in the `Playback` sidebar.
  3. Press `DPAD_RIGHT` repeatedly to reach the video tiles or the bottom playback transport bar (Play/Pause, seek bar, speed, sidebar collapse, fullscreen).
- **Actual Behavior:** Focus remains stuck on `Clear` and never crosses into the playback stage or bottom control bar.
- **Expected Behavior:** Pressing `DPAD_RIGHT` from the sidebar enters the playback stage / bottom transport controls so every playback control is usable with a TV remote.

---

## 2. Medium — State & Data Consistency Bugs

### Bug 5: Conflicting Camera Status (`OFFLINE` vs `LIVE`/`RTC`), Dynamic Bitrate on Offline Streams, and Stale `PTZ` Active State
- **Where:** `Live` screen (`Cameras` tab, camera tiles, and `PTZ` + `Fullscreen` toolbar buttons).
- **Observed Issues:**
  1. All 6 camera tiles in the `Live` grid show `OFFLINE` (`Stream offline · Auto-reconnecting`), yet their displayed bitrates keep fluctuating every few seconds (e.g., `2.4 Mbps` -> `4.5 Mbps` -> `6.3 Mbps`).
  2. In the `Live Sources` -> `Cameras` tab, the exact same offline cameras are shown with a green dot and `RTC` + `LIVE` badges.
  3. When `PTZ Control` is open and the user toggles **Fullscreen** on the top-right toolbar, the PTZ panel hides, but the `PTZ` button in the top bar remains highlighted in its active blue state.
- **Expected Behavior:**
  - Offline tiles should show `0.0 Mbps` (or hide bitrate) and match the status badges in the `Cameras` tab.
  - Entering Fullscreen should either clear the `PTZ` active state or clearly reflect the panel's visibility.

### Bug 6: Desktop Keyboard Hints and Duplicate/Placeholder Mock Data in `Playback`
- **Where:** `Playback` header and sidebar (`Layouts` and `Cameras` tabs).
- **Observed Issues:**
  - The top-right hint in `Playback Stage` reads `D-Pad Navigate · Enter Select · Space Play · Esc Back`, referencing `Space` and `Esc` keys that do not exist on Android TV remotes.
  - In `Playback` -> `Layouts`, there are three duplicate entries named `layout duplicate`.
  - In `Playback` -> `Cameras`, there are three folders named `Main directory`, a typo `Metting room 2` (should be `Meeting room 2`), and placeholder camera names `Camera nusdjfj`.
- **Expected Behavior:** Replace hints with TV remote labels (`D-Pad Navigate · OK Select · Back Return`) and clean up duplicate/placeholder seed data.

---

## 3. Minor — Layout Clipping & Overlap at 1920x1080

### Bug 7: Text Truncation and Control Overlaps on 1080p TV Layout
- **Live camera cards (sidebar open):** The resolution label `1080p` is truncated to `108...` (e.g., `19:40:20 · 3.5 Mbps · 108...`). It fits properly once the sidebar is collapsed.
- **PTZ Control panel:** The bottom `Zoom  - 1.0x +` row sits flush against the bottom edge of the screen and the area below it is clipped. Make the panel scrollable or tighten vertical spacing.
- **Playback stage:**
  - Before playback starts, the floating red `Set Playback Time for X Cameras` button overlaps the bottom camera name pill (`Cam 4` / `Cam 3`).
  - During playback, the bottom transport control bar overlaps the lower camera tiles and their name labels (`moderator dide negar · Cam 3`).
  - The top toast (`Loaded "..."`) overlaps the close (`x`) button on the top-left camera tile.

---

## 4. Performance — Continuous Background GC Pressure

### Bug 8: Excessive Object Allocations and GC Cycles While Idle
- **Observation (`logcat`):** Even when the app is idle and all `Live` streams are `OFFLINE`, the process triggers a `Background concurrent copying GC` every **2–5 seconds**, freeing **~40,000–48,000 objects (~1.4 MB)** each cycle (~100–145 ms GC time).
- **Impact:** Causes UI jank on low-RAM Android TV hardware (1.5 GB RAM, Android 9), prevents UI idle state, and increases the risk of Jetpack Compose focus loss during frequent recompositions.
- **Recommended Fix:**
  - Scope periodic timers (clock text, simulated bitrate/AI event ticks) so only the smallest leaf text/counter composables observe them, rather than triggering full-screen recomposition every second.
  - Avoid allocating new lists/lambdas/formatting objects on every frame or tick inside top-level composables; use `remember`, `derivedStateOf`, and stable keys.

---

## Quick Fix Checklist for Google AI Studio
1. Fix `Live` sidebar toggle button so `DPAD_CENTER` / `ENTER` triggers a single clean toggle (no double-toggle or touch-only handler).
2. Fix `AI Reports` D-Pad focus and `DPAD_CENTER` handling so pressing `OK` on an engine row opens its detail view, pressing `OK` on detail `<-` returns to overview, and focus never jumps unexpectedly to the `Live` rail icon.
3. Add `BackHandler` / `dismissOnBackPress` and proper `FocusRequester` handling to `Set Playback Time` modal so `BACK` closes it cleanly and focus never gets lost.
4. Connect D-Pad focus traversal (`DPAD_RIGHT`) from the `Playback` sidebar into the video stage and bottom playback transport controls.
5. Sync `OFFLINE` / `LIVE` camera state and bitrate display across `Live` tiles and `Cameras` tab, and clear/sync the `PTZ` active button state in Fullscreen.
6. Fix 1080p layout clipping/overlaps (`108...` resolution text, `PTZ` bottom zoom clipping, `Playback` bottom bar/toast overlaps) and clean up `Playback` desktop key hints and placeholder data.
7. Reduce idle recompositions/allocations so background GC does not fire every 2–5 seconds.
