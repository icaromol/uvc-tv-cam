# uvc-tv-cam

Tiny Kotlin app that turns the Sala TV's USB webcam into a LAN camera for Home Assistant: MJPEG over HTTP (Camera2 hands out JPEG frames, so the app never encodes video). Target device: TCL 55C725, Android 11, 2 GB RAM. Plan: [`docs/PLAN.md`](docs/PLAN.md). Device notes: [`docs/DEVICE.md`](docs/DEVICE.md).

Plain HTTP is enough: the camera lives only on your local network, so there is no certificate to set up or renew.

## Status

Done and live in Home Assistant (`camera.tv_sala_camera`, `switch.tv_sala_camera_enabled`). Layers 0-3 and the regression on the TV (Home, Spotify, YouTube, QuickBars banner and button, before and after a reboot) passed.

## Build

Docker only, no JDK/SDK on the host.

1. Keystore at `~/.config/uvc-tv-cam/release.jks` (PKCS12, alias `uvc`) and a gitignored `.env` with `UVC_KEYSTORE_PASSWORD` and `UVC_KEY_ALIAS`.
2. `scripts/build.sh` builds `app/build/outputs/apk/release/app-release.apk` (any Gradle args are passed through).

## Install

`scripts/install.sh [adb-serial]` (default `192.168.18.151:5555`): installs the APK, grants `CAMERA`, sets the `APP_AUTO_START` and `SYSTEM_ALERT_WINDOW` appops, adds the app to the deviceidle whitelist and opens it.

## Endpoints

All need basic auth (user/password from `.env`, pushed by `scripts/install.sh`). With no password configured every request gets 401.

| Path | What |
|---|---|
| `GET /snapshot.jpg` | One JPEG; opens the camera if idle (waits 12 frames so exposure settles) |
| `GET /stream.mjpg` | `multipart/x-mixed-replace` MJPEG, capped at the configured fps per client |
| `GET /status` | JSON: `enabled`, `camera_open`, `clients`, `size`, `configured_size`, `fps`, `uptime_s`, `private_dirty_mb`, `last_error` |
| `POST /enabled` | `{"enabled": true\|false}`; off closes the camera and makes video endpoints answer 503 |
| `POST /settings` | `{"size": "1280x720", "fps": 10}` (fps 1-30; the closest supported JPEG size is used), applied immediately |

The camera opens on the first client and closes 10 s after the last one (LED off). Several clients share one open camera.

## Config over ADB

Stored in SharedPreferences. `scripts/install.sh` sends user/password; to change more (the receiver requires the `DUMP` permission, so only the ADB shell can call it):

```
adb shell am broadcast -n io.github.icaromol.uvctvcam/.ConfigReceiver -a io.github.icaromol.uvctvcam.CONFIG \
  --es user U --es pass P --es size 1280x720 --ei fps 10 --ei port 8080 --ez enabled true
```

A port change needs a restart of the app (`am force-stop`, then open it).

## Home Assistant

- MJPEG IP Camera integration: MJPEG URL `http://<tv>:8080/stream.mjpg`, still image URL `http://<tv>:8080/snapshot.jpg`, the same username/password.
- On/off: a REST command posting to `/enabled` plus a REST binary_sensor on `/status` and a template switch (see `docs/home-assistant/packages/tv_camera.yaml` in the home-server repo).
- HA's MJPEG camera does not check the HTTP status of the still image: while disabled, `camera_proxy` returns 200 with the body `disabled`.

## How it stays alive on this TV

- The camera foreground service must be started while the activity is visible (Android 11 while-in-use rule). `BootReceiver` launches `MainActivity` after boot, which starts the service.
- TCL's `tguard` still kills the process under memory pressure. The service is `START_STICKY` and the `APP_AUTO_START` appop is `allow`, so the system restarts it about 4 s later and the camera keeps working.
