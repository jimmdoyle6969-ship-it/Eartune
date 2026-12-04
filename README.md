# EarTune — Capacitor Android App

EarTune is a personal sound amplification app (PSAP) with Live Assist
(real-time microphone amplification with DSP/EQ), a pure-tone hearing
test, and an audiogram + EQ profile manager. It is **not a medical
device** or a substitute for clinical audiometry.

## What is in this project

- `www/index.html` — the full EarTune app (Live Assist, Hearing Test,
  Audiogram & EQ). Built from the code James pasted on 2026-12-04, with
  `navigator.mediaSession` handlers (`setupMediaSessionHandlers`,
  `setMediaSessionState`) and the Capacitor foreground-service bridge
  (`startForegroundServiceSafe` / `stopForegroundServiceSafe`, service
  id 101, `serviceType` 128 = microphone). Hearing profiles are stored
  in localStorage under the key `eartune_profiles`.
- `package.json` — Capacitor 8, plus
  `@capawesome-team/capacitor-android-foreground-service` 8.1.0.
- `capacitor.config.json` — appId `com.eartune.app`, appName `EarTune`,
  webDir `www`.
- `android/app/src/main/AndroidManifest.xml` — permissions: `RECORD_AUDIO`,
  `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MICROPHONE`,
  `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`, and
  `WAKE_LOCK` (recommended by the plugin docs). Foreground service
  declaration uses the plugin's real classes with
  `android:foregroundServiceType="microphone|mediaPlayback"` and
  `android:exported="false"`.
- `android/app/src/main/java/com/eartune/app/MainActivity.java` —
  requests `RECORD_AUDIO` (code 201) and, on Android 13+,
  `POST_NOTIFICATIONS` (code 202).

Two notes on how this file was assembled, so nothing is a surprise:

- The web-only "Background & Other Apps" card from Sonic Boost Pro
  was removed — the Capacitor foreground service replaces it.
- Two robustness fixes from the Sonic Boost Pro build were kept:
  localStorage access is guarded so the app still runs if storage is
  blocked, and a denied mic permission shows an in-page error banner
  instead of a JavaScript `alert()`.

## Build it (on a computer with Node.js and the Android SDK)

**This zip is project source only — it is NOT a compiled APK.**
No APK was built here, and none is included. You build the APK in
Android Studio.

```bash
cd eartune-app
npm install
npx cap init EarTune com.eartune.app --web-dir www   # only if the config is missing
npx cap add android                                  # only if the android/ folder is missing
npx cap sync
```

Then open the project in Android Studio:

```bash
npx cap open android
# or: open android/ in Android Studio
```

In Android Studio: **Build > Make Project** (fix any manifest errors),
then **Build > Build App Bundle(s) / APK(s) > Build APK(s)** for a
debug APK, or use **Run** to install it straight onto a connected phone.

## Install and test on your phone

1. Install the debug APK on your phone and open EarTune.
2. Grant **Microphone** permission when asked (and **Notifications**
   on Android 13+ — MainActivity asks for both on launch).
3. Go to **Settings > Apps > EarTune > Battery > Unrestricted** so
   Android does not kill it in the background.
4. Plug in wired headphones (lowest delay) or connect a Bluetooth
   headset, then tap **START** in Live Assist. You should see the
   "EarTune Live Assist Active" notification.
5. Press Home / switch to another app, or lock the screen — the
   notification should stay up and the amplified audio should keep
   passing through. Use the lock-screen / notification controls to
   pause or stop it.
6. Run the Hearing Test in a quiet room to build a profile, then save
   it from the Audiogram & EQ tab.

## If the foreground service does not start

- Make sure `npx cap sync` ran after `npm install` — that is what
  wires the plugin into the Android project.
- Check the notification permission was actually granted (Android 13+).
- Check Battery is set to Unrestricted for EarTune.
- In Android Studio, look at Logcat for `ForegroundService` errors
  while tapping START.
