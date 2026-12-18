# Physical Android Device QA Checklist

Issue: #1 — Physical Android Device Regression Verification (Audio, Haptics, OEM FGS & Share)

> Scope: physical hardware only. Automated Room/Compose suites run on CI and local emulators
> (`./gradlew connectedDebugAndroidTest`), but speaker/Bluetooth routing, real vibrator
> intensity, OEM foreground-service limits, and vendor gallery/Sharesheet behaviour must be
> verified on real devices.

## Test matrix

Record one row per device/run. Use the release APK for the primary pass and the debug build
when logcat capture is needed.

| # | Device model | Android version | OEM / skin | Build (versionCode) | Tester | Date | Result |
|---:|---|---|---|---|---|---|---|
| 1 |  |  |  |  |  |  |  |
| 2 |  |  |  |  |  |  |  |
| 3 |  |  |  |  |  |  |  |

Minimum recommendation: one Android 13+ device and one OEM device with aggressive background
management (e.g. Xiaomi/MIUI, Huawei/EMUI, OPPO/ColorOS, vivo/OriginOS).

## Setup

- [ ] Install APK: `adb install -r INCITUS-v<version>-release.apk`
- [ ] Capture logcat during the run: `adb logcat -c && adb logcat > incitus-device.log`
- [ ] Record device build fingerprint: `adb shell getprop ro.build.fingerprint`
- [ ] Complete onboarding; choose a palette and confirm light/dark rendering

## 1. Audio cues & Bluetooth routing

- [ ] Countdown cues and action name/tip voice play through the speaker at a comfortable level
- [ ] Connect a Bluetooth headset and repeat: audio routes to the headset with no double playback
- [ ] Toggle system mute/volume while a cue is playing; app does not crash or get stuck
- [ ] Pause during a cue: playback stops immediately, no residual tail
- [ ] Resume: audio resumes in sync with the countdown
- [ ] Skip transitions: audio from the skipped segment stops before the next segment's cue
- [ ] Disable in-app voice (`设置 → 语音提示`): no audio at all, timer continues normally

## 2. Haptics

- [ ] Set each vibration level (`关闭 / 轻 / 中 / 强`) and confirm relative intensity changes
- [ ] Side-switch actions (e.g. 杠铃片光环绕头, 单腿硬拉前触): vibration fires at the 15 s mark
- [ ] Halfway alert fires once per session
- [ ] No duplicate vibration on consecutive ticks or after pause/resume

## 3. Foreground service & background survival

- [ ] Start a workout, lock the screen, wait 2–3 minutes: countdown continues, notification updates
- [ ] Open another app / return to home for 2–3 minutes: foreground notification stays alive
- [ ] Pause from the notification action: app state and timer reflect paused
- [ ] Let the workout reach `FINISHED` with the app backgrounded: notification clears and is not
      re-posted
- [ ] Force-stop from recents mid-workout: service stops, no orphaned notification
- [ ] OEM-specific: allow background activity / disable battery optimization where required by the
      vendor; record whether the default setting kills the service

## 4. Share card export & system share

- [ ] Finish a workout to open `ShareCardScreen`
- [ ] Tap save to gallery: PNG appears in the system gallery with rounded corners and opaque black
      corners outside the card (no white frame)
- [ ] Tap share: system Sharesheet opens; send to a messaging app and open the sent image; corners
      remain black
- [ ] Repeat with the device in dark mode and on a light-mode device
- [ ] Verify the cache file is readable after rotating the screen or returning from background
- [ ] Record any vendor gallery quirks (e.g. MediaStore pending row not cleared)

## 5. Exercise demonstration videos (v3.1.3)

- [ ] Run a full 17-action session: each action shows its matching `exercise_<prefix>.mp4`
- [ ] Looping is seamless and there is no black flash on action switches
- [ ] Pause freezes the clip; resume continues playback
- [ ] Send the app to background and return: playback resumes without a black screen
- [ ] Rotate the screen (if rotation enabled): playback state remains consistent
- [ ] Fallback: temporarily rename one MP4 (or push a build without it); the corresponding WebP is
      shown and the workout continues

## Notes / defects found

| Severity | Device | Step | Observed | Expected | Logcat excerpt |
|---|---|---|---|---|---|
|  |  |  |  |  |  |
