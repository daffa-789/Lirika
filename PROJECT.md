# Project: Lirika (desktop)

## Overview

Lirika is a desktop music player for YouTube Music on Windows and Linux. It combines multi-source synchronized lyrics, a Velvet Indigo Compose UI, and native integrations (Windows Fluent window frame, SMTC media keys, Linux MPRIS, and a Dynamic Island overlay).

## Architecture

Three modules are configured:

- **`:shared`** — pure-Kotlin models, networking, lyrics aggregation, playback logic, DSP, and queue management.
  - `commonMain`: models, equalizer, peak limiter, `TransitionPlanner`, and platform-free logic.
  - `jvmSharedMain`: InnerTubeX / NewPipe resolution, HTTP stack, lyrics providers, and transcript refinement.
  - JVM target: Java 25.
- **`:desktopUi`** — Compose Multiplatform UI: theme, player, lyrics engine, queue, Home, Explore, Library, and Search.
- **`:desktopApp`** — application entry point, tray/Dynamic Island windows, native integrations, and packaging (Windows EXE installer, Linux DEB/RPM/AppImage).

## Verification

- `./gradlew :desktopApp:test :desktopUi:jvmTest :shared:jvmTest`
- `./gradlew :desktopApp:packageExe -Pbitchord.version=1.0.0 -Pbitchord.build=0`
- CI: `check.yml` compiles and tests on Windows; `release.yml` builds and publishes the Windows EXE installer and Linux packages on a `v*` tag.
