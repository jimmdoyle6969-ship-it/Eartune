# EarTune — Hearing Amplifier & Sound Enhancer

**Live Assist hearing amplification for Android, built for one person first: Dottie.**

EarTune turns an Android phone and a pair of earbuds into a personal sound
amplifier with per-ear audiogram compensation, a 10-band manual EQ, automatic
recovery after phone calls, and one-tap control from a home-screen widget or
Quick Settings tile — no account, no ads, no subscription.

> EarTune is a hearing amplifier / sound enhancer. It is not a medical device
> and is not intended to diagnose, treat, or compensate for hearing loss in
> place of a professionally fitted hearing aid. If you have hearing loss,
> see an audiologist.

---

## Why it exists

EarTune was built for Dottie, who has severe hearing loss and was paying for
subscription hearing apps that did less. The design rules come from real use:

- **Big, readable controls.** If it can't be read and tapped easily, it doesn't ship.
- **Settings stick.** Profile, volume, and toggles are remembered, so starting
  the app never means flipping switches or getting blasted by a default profile.
- **Gentle start.** Output fades in over ~1.5 seconds. No sudden blast, ever.
- **Stop means stop.** Every control — in-app button, widget, tile, notification —
  obeys immediately, even mid-start.
- **Battery honesty.** The pretty UI freezes its animations while listening,
  and the visualizer sleeps when the app is backgrounded behind a game.

## Features

### Live Assist
- Real-time microphone amplification with a full DSP chain:
  high-pass → low-pass → anti-squeal notch → clarity boost → 10-band manual EQ
  → per-ear profile EQ → wide dynamic range compression → brickwall limiter
  → soft-start output trim
- **Conversation Volume** and **Media Volume** on independent sliders — turn up
  the room, the music, or both, without one silencing the other
- Anti-Squeal Guard (feedback notch) on by default
- Foreground service + MediaSession keep-alive so listening survives
  screen-off and app-switching

### Hearing profiles
- Built-in profiles, including a clinical audiogram profile
- **Hearing test** with calibrated tone levels; the app sets full media volume
  for the test (the fixed reference) and restores your volume afterward
- Import an audiologist's report to build a profile
- Per-ear compensation is deliberately gentle: smoothed across neighboring
  frequencies, capped, and shaped so the volume slider still behaves normally
- Profile EQ can be toggled; the active profile and every sound setting are
  persisted across restarts

### EQ
- 10-band manual EQ (31 Hz – 16 kHz, ±12 dB) on its own tab
- Live EQ curve display that redraws as you drag
- Presets: Flat, Speech Clarity, Warm, Bright, TV Dialogue, Softer / Less Harsh
- 3 custom slots to save comfortable settings

### Phone-call recovery
- If a call interrupts listening, EarTune pauses and **automatically resumes**
  when the call ends — no touching the app
- A deliberate stop is always respected; the watchdog never resurrects an
  engine the user turned off

### One-tap control
- **Home-screen widget** and **Quick Settings tile** toggle Live Assist in
  place, without opening the app
- Tile and widget always show the engine's real state, reported by the app
  itself — they never guess
- If Android has fully killed the app, the first tap opens it and starts
  listening; after that, toggling happens in place

### Microphone handling
- Microphone selector with friendly labels (built-in, speakerphone, Bluetooth)
- "Listening through:" readout shows the actual active mic
- Selection is remembered

## Tech stack

- [Capacitor](https://capacitorjs.com/) (Android) wrapping a single-file web app
  (`www/index.html`) — Web Audio API does the DSP
- Native Java layer for the pieces the web can't reach:
  - `MainActivity.java` — media-volume bridge, engine-state reporting,
    background toggle handling
  - `EarTuneState.java` — single source of truth for listening state
  - `EarTuneTileService.java` — Quick Settings tile
  - `EarTuneWidgetProvider.java` — home-screen widget
  - `EarTuneToggleReceiver.java` — widget tap receiver
- `@capawesome-team/capacitor-android-foreground-service` for the
  foreground service / notification

## Building

Builds run on GitHub Actions — no local Android toolchain needed.

- Workflow: `.github/workflows/build-apk.yml` ("Build EarTune debug APK")
- Every push to `main` produces a debug APK artifact (`eartune-debug-apk`)
- The workflow regenerates the Capacitor Android project from scratch on each
  run (`cap add android`), then restores the custom native files from the
  repo: `AndroidManifest.xml`, all custom Java sources, widget layout/info,
  drawable, and strings. **Any new native file must be added to the
  workflow's save/restore steps or the rebuild will delete it.**

To install: download the artifact from the latest successful run, unzip, and
install the APK over the previous version (settings and profiles are kept).

First-run setup on the phone:

1. Grant **Microphone** permission when asked (and **Notifications** on
   Android 13+).
2. **Settings → Apps → EarTune → Battery → Unrestricted**, so Android does
   not kill it in the background.
3. Add the widget (long-press home screen → Widgets → EarTune) and/or the
   Quick Settings tile (edit the shade → add EarTune).

## Project status

- Actively developed and tested on real hardware by its first user
- Current focus: reliability of start/stop from every control surface,
  battery behavior during long background listening sessions
- Roadmap: signed release build, Play Store listing (one-time price,
  no subscription — the person it was built for gets it free forever)

## License

All rights reserved for now. Capacitor and other dependencies are MIT-licensed
by their respective authors.
