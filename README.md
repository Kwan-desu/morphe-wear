# Morphe Wear

A **standalone Wear OS application** (`app.morphe.wear`) for Morphe — designed exclusively for Wear OS watches with **no phone companion app required**, and using its own package ID so it installs cleanly alongside any existing Morphe Manager installation without replacing it.

## Features

- **100% Standalone Wear OS App** (`com.google.android.wearable.standalone = true`, `minSdk = 30` / Wear OS 3+)
- **Direct Morphe Patch Source Sync**: Fetches the latest official [`MorpheApp/morphe-patches`](https://github.com/MorpheApp/morphe-patches) catalog (`patches-list.json`) directly over the watch's Wi-Fi/LTE connection
- **Watch App Status & Update Checker**: Compares installed watch apps against Morphe's recommended versions and highlights available updates (tap any installed app to launch it directly)
- **On-Watch Local APK Installer**: Discovers `.apk` files placed in `Download/` or the app's `apks/` directory and installs them directly on the watch via Android's `PackageInstaller`
- **Wear OS Native Compose UI**: Round-screen `ScalingLazyColumn`, `TimeText`, `PositionIndicator`, `Vignette`, and OLED-friendly dark theme

## Installing on Your Wear OS Watch

1. Build locally or download `app-debug.apk` from the **Actions → Build Wear OS APK** workflow artifact.
2. Enable **Developer options → ADB debugging → Wireless debugging** on your Wear OS watch.
3. Pair & install via ADB:
   ```bash
   adb connect <WATCH_IP>:<PORT>
   adb install app/build/outputs/apk/debug/app-debug.apk
   ```

### Installing Local APKs Through Morphe Wear

Push any `.apk` to your watch's Download or Morphe Wear `apks` directory, then open **Morphe Wear** and tap it to install:

```bash
adb push your-patched-wear-app.apk /sdcard/Download/
```

## Building Locally

```bash
./gradlew testDebugUnitTest assembleDebug
```
