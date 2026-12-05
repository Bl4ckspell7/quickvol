# QuickVol

A volume slider for your Android Quick Settings.

Stock Android puts a brightness slider in Quick Settings but no volume slider. QuickVol adds a **Volume** tile: tap it and a brightness-style slider pops up, with Ring / Vibrate / Silent buttons underneath.

<!-- TODO: screenshot / GIF of the tile and popup -->

## Features

- **One-tap volume slider** from Quick Settings, styled with your Material You colours
- **Ring / Vibrate / Silent** buttons
- **More** expands sliders for ring, notifications, alarm and call volume
- The tile **shows the ringer mode** as its icon and the **current volume** as its subtitle
- **Live updates**: press the hardware buttons while the popup is open and the slider follows
- Choose the main slider (Media, Ring or Alarm) in settings. Long-press the tile to get there.
- **System panel option** (Pixel and other phones with AOSP SystemUI): make the tile open Android's own volume panel instead of the popup (no Do Not Disturb access needed)
- No internet permission, no tracking, no ads

## Install

### From CI (easiest)

1. Open the latest run under **Actions → Build** and download the `quickvol-<version>` artifact.
2. Unzip it and install the APK on your phone:
   ```bash
   adb install -r quickvol-0.3.0.apk
   ```
   Or copy the APK to the phone and open it (you'll need to allow installs from that app).

> CI builds are signed with a throwaway debug key that changes per run. If an update refuses to install, uninstall the old version first. Signed releases are on the roadmap.

### Build it yourself

Requirements: Android Studio (or JDK 17 + the Android SDK).

```bash
git clone git@github.com:bradaz90/quickvol.git
cd quickvol
./gradlew installDebug   # with your phone connected via USB debugging
```

## Setup on the phone

1. Open **QuickVol** and tap **Add Volume tile** (Android 13+), or edit Quick Settings and drag the tile in.
2. Optional: tap **Grant Do Not Disturb access**. Android requires this before any app can switch to Silent. Volume sliders work without it.

## Reporting bugs

Debug logging is on by default during early testing. If something goes wrong:

1. Reproduce the problem.
2. Open **QuickVol → Debug → Share logs** and send the file (email, Drive, Discord, etc.). It's named `quickvol_debug_log_<version>_<date>_<time>.txt`.

The export includes the app version, device and Android version, the current volume and ringer state, and the recent event log. Logs stay on the phone (max ~1 MB) and are only shared when you tap **Share logs**. Turn logging off or clear it in the same section.

Developers can also watch live with `adb logcat -s QuickVol`.

## How it works

| Piece | File |
|---|---|
| Quick Settings tile | `QuickVolTileService.kt` |
| Transparent popup activity | `VolumePopupActivity.kt` + `ui/VolumePopup.kt` |
| Slider and ringer UI | `ui/VolumeComponents.kt` |
| Volume / ringer logic (`AudioManager`) | `VolumeController.kt` |
| System volume panel option | `SystemVolumePanel.kt` |
| Settings screen | `MainActivity.kt` + `ui/SettingsScreen.kt` |
| Debug log and export | `Logging.kt`, `QuickVolApp.kt` |

Third-party apps can't add sliders *inside* the system Quick Settings panel, only tiles, so QuickVol opens a popup from its tile instead.

The popup has to be a real (transparent) activity: [from Android 17](https://developer.android.com/about/versions/17/changes/bg-audio), volume changes from apps without a visible activity or foreground service are silently ignored, so a dialog over the shade can't change the volume.

On Android 15+ the tile registers the popup with `Tile.setActivityLaunchForClick`, so SystemUI opens it directly when tapped. Launching from `onClick()` races SystemUI when the tile is tapped while asleep (e.g. straight after the app process was killed), and the launch gets dropped.

The system panel option sends a broadcast to SystemUI's `VolumePanelDialogReceiver` (AOSP), which opens the system volume panel. It's internal, not a public API: the setting only appears when the receiver exists, and the tile falls back to the popup if the receiver is missing or refuses the broadcast. SystemUI doesn't confirm the panel opened, so a receiver that silently ignores the broadcast can't be detected.

## Roadmap

- [ ] Screenshots and demo GIF
- [ ] Signed release builds
- [ ] Haptic ticks while sliding
- [ ] Optional "attached to shade" mode (experimental)
- [ ] F-Droid / IzzyOnDroid listing

## Licence

MIT
