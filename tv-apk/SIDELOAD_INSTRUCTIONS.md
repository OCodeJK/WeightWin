# WeightWin TV — Build & Sideload Guide

## Prerequisites

| Tool | Version |
|------|---------|
| Android Studio | Hedgehog (2023.1) or newer |
| JDK | 17 |
| ADB (Platform Tools) | Any recent |
| Android TV device | Android 12 (API 31+) |

---

## 1 — First-time Setup

```bash
# Install Android SDK Platform Tools if not already installed
# https://developer.android.com/tools/releases/platform-tools

# Verify ADB is on PATH
adb version
```

---

## 2 — Enable Developer Options on the TV

1. Settings → Device Preferences → About
2. Scroll to Build and press OK 7 times until "You are now a developer" appears.
3. Go back to Device Preferences → Developer options.
4. Enable USB debugging (and optionally Network debugging for Wi-Fi ADB).

---

## 3 — Connect via USB or Wi-Fi

### USB cable
```bash
adb devices          # Confirm the device appears
```

### Wi-Fi (no cable)
```bash
# On the TV: Developer options → USB debugging → ADB over network
# Note the IP shown (e.g. 192.168.1.42:5555)
adb connect 192.168.1.42:5555
adb devices
```

---

## 4 — Build the APK

Open a terminal in the `tv-apk/` folder.

```bash
# Debug build (fastest, no signing needed)
./gradlew assembleDebug

# The APK is output to:
# app/build/outputs/apk/debug/app-debug.apk
```

```bash
# Release build (requires a signing keystore)
./gradlew assembleRelease
```

---

## 5 — Install on the TV

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> `-r` = reinstall (keeps data). Use `-t` if the TV complains about a test APK.

### Launch immediately after install
```bash
adb shell am start -n com.weightwin.tv.debug/.MainActivity
```

### Or for release build
```bash
adb shell am start -n com.weightwin.tv/.MainActivity
```

---

## 6 — First-run Configuration

1. The app starts in **Slideshow mode** showing a loading spinner.
2. **Tap the top-right corner of the screen 5 times** (within 4 seconds) to open **Settings**.
3. Fill in:
   - **Socket.io Server URL** — e.g. `http://192.168.1.50:3000`
   - **Supabase Anon Key** — copy from Supabase → Project Settings → API
   - Leave **Supabase URL** as pre-filled (or update if you use a different project)
   - **Screen ID** — e.g. `screen_1` (for future per-screen playlist support)
4. Tap **Save & Apply**. The app reconnects to Socket.io and fetches the ad playlist.

---

## 7 — Supabase Schema Requirements

The app expects two tables:

### `playlists`
```sql
create table playlists (
  id               serial primary key,
  image_url        text    not null,
  duration_seconds integer not null default 10,
  "order"          integer not null default 0
);
```

### `settings`
```sql
create table settings (
  key   text primary key,
  value text not null
);

-- Insert default winner display duration (seconds)
insert into settings (key, value) values ('winner_duration', '12');
```

Enable **Row Level Security** on both tables and add a public `SELECT` policy so the anon key can read them.

---

## 8 — Socket.io Win Event

Send this event from your server to trigger the celebration screen:

```js
io.emit('win', { guessed_weight: 1.234 });
```

The payload `guessed_weight` (number, in kg) is displayed on screen.

---

## 9 — USB Camera (UVC)

The app uses **Camera2 API** to detect an external/UVC camera  
(`LENS_FACING_EXTERNAL`). Most Android 12 TV firmwares expose a UVC webcam  
plugged into the USB port as a Camera2 external camera automatically.

If your TV firmware does **not** expose the USB camera through Camera2:
- Check your TV manufacturer's USB camera SDK/documentation.
- Alternatively, replace `resolveUsbCameraSelector()` in `CelebrationScreen.kt`  
  with a library like [libuvccamera](https://github.com/saki4510t/UVCCamera)  
  (requires JitPack + NDK).

> `com.github.sarxos:webcam-capture` is a **desktop-only** Java/AWT library  
> and does not run on Android. Camera2 is the correct Android approach.

---

## 10 — Useful ADB Commands

```bash
# Watch logcat filtered to WeightWin
adb logcat -s WeightWinTV

# Clear app data (resets SharedPreferences / settings)
adb shell pm clear com.weightwin.tv.debug

# Uninstall
adb uninstall com.weightwin.tv.debug

# Screenshot
adb exec-out screencap -p > screen.png

# Push a file to device
adb push myfile.txt /sdcard/myfile.txt
```

---

## 11 — Troubleshooting

| Symptom | Fix |
|---------|-----|
| "INSTALL_FAILED_USER_RESTRICTED" | Enable **Install unknown apps** in Developer options |
| Slideshow spinner never stops | Open Settings, enter valid Supabase anon key |
| Camera shows black screen | Grant `CAMERA` permission; check USB camera is plugged in |
| Socket.io not connecting | Ensure server URL is reachable from TV's network; check firewall |
| Settings tap not responding | Use the very corner of the screen; TV remotes may not work — use a mouse or touch (if available) |
