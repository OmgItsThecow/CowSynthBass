[English](README.md) | [Español](README.es.md)

# CowSynthBass

Native Android **monophonic bass synthesizer** with a built-in drum machine, powered by **Kotlin**, **Jetpack Compose**, and a low-latency **C++17 / Oboe** audio engine.

## Features
- **C++17 / Oboe Synth Engine**: Low-latency real-time audio via `com.google.oboe:oboe` (`arm64-v8a`, `armeabi-v7a`, `x86_64`).
- **Oscillator & Sub**: Selectable main waveform (`Saw`, `Square`, `Triangle`, `Sine`), sub-oscillator (`Sine`/`Square`, `-1` or `-2` octaves) with level control, and portamento glide.
- **Filter, Drive & Modulation**: Resonant filter (`Cutoff`, `Resonance`, envelope amount), `Drive`, dual ADSR envelopes (Amp & Filter), and LFO (`Filter`, `Pitch`, or `Amp` target).
- **Playable Bass Keyboard**: Multi-touch legato glide with octave-safe held-note stack, slide/glissando, sticky immersive fullscreen, and system gesture exclusion.
- **Built-in Drum Backing**: 4 distinct drum kits (`P-Funk`, `Ghost`, `Disco`, `Break`) with `Kick`, `Snare`, `ClosedHat`, and `OpenHat` and dedicated volume control.
- **In-App Update Checker**: Checks for newer releases directly from the app.

## Downloads & Supported Platforms
- **Latest Release**: [`v2.2.0`](https://github.com/OmgItsThecow/CowSynthBass/releases/latest) (`versionCode 13`)
- **Artifact**: `CowSynthBass-v*.apk` (Android 8.0 / API 26+, target SDK 35)

## Build from Source

Requires **JDK 17**, **Gradle 8.9**, **Android SDK 35**, **NDK 26.3.11579264**, and **CMake 3.22.1** (matching `.github/workflows/release.yml`).

```bash
git clone https://github.com/OmgItsThecow/CowSynthBass.git
cd CowSynthBass
gradle :app:assembleDebug --no-daemon
```

Automated releases trigger on pushing a `v*` tag and attach the signed (if keystore secrets are configured) `CowSynthBass-<tag>.apk` to GitHub Releases.

## Part of the Cow Music Suite
Explore the rest of the suite at [omgitsthecow.github.io](https://omgitsthecow.github.io).
