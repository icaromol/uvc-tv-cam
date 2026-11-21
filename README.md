# uvc-tv-cam

Tiny Kotlin app that turns the Sala TV's USB webcam into a LAN camera for Home Assistant: MJPEG over HTTP (Camera2 hands out JPEG frames, so the app never encodes video). Target device: TCL 55C725, Android 11, 2 GB RAM. Plan: [`docs/PLAN.md`](docs/PLAN.md). Device notes: [`docs/DEVICE.md`](docs/DEVICE.md).

## Status

Layer 0 (spike) done: `GET /snapshot.jpg` works with the app in front, after Home, with YouTube in front and after a TV reboot. Next: MJPEG stream (layer 1).

## Build

Docker only, no JDK/SDK on the host.

1. Keystore at `~/.config/uvc-tv-cam/release.jks` (PKCS12, alias `uvc`) and a gitignored `.env` with `UVC_KEYSTORE_PASSWORD` and `UVC_KEY_ALIAS`.
2. `scripts/build.sh` builds `app/build/outputs/apk/release/app-release.apk` (any Gradle args are passed through).

## Install

`scripts/install.sh [adb-serial]` (default `192.168.18.151:5555`): installs the APK, grants `CAMERA`, sets the `APP_AUTO_START` and `SYSTEM_ALERT_WINDOW` appops, adds the app to the deviceidle whitelist and opens it.

## Endpoints

| Path | What |
|---|---|
| `GET /snapshot.jpg` | One JPEG from the running camera (opens it if idle, closes it 10 s after the last client) |

## How it stays alive on this TV

- The camera foreground service must be started while the activity is visible (Android 11 while-in-use rule). `BootReceiver` launches `MainActivity` after boot, which starts the service.
- TCL's `tguard` still kills the process under memory pressure. The service is `START_STICKY` and the `APP_AUTO_START` appop is `allow`, so the system restarts it about 4 s later and the camera keeps working.
