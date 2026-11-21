# Handoff: `uvc-tv-cam` — tiny Kotlin app that turns the Sala TV's USB webcam into a LAN camera for HA

> For the next agent. Written 2026-11-21 (plan approved by the user the same day). **Talk to the user (Ícaro) in Brazilian Portuguese, short and direct; write code/docs in English.** Light tests only ([memory: prefers-light-fast-tests]). Model split: this plan was made on Opus; **execute on Sonnet** (user's rule).

> **Status (2026-11-21): DONE (layers 0-5).** Layer 0 done on the real TV. Snapshot works (a) in front, (b) after Home, (c) with YouTube in front, (d) after reboot via `BootReceiver`. `tguard` still kills the process (`adj 50/200`, `tguard-kill`) but the system restarts the service in ~4 s (`START_STICKY` + `APP_AUTO_START allow`). `cmd deviceidle whitelist +<pkg>` added to `scripts/install.sh`. Layer 1 done: `/stream.mjpg` (multipart, per-client fps cap), `/status`, on-demand open with 12 settle frames (3 left the first snapshot overexposed), `System.gc()` after the camera closes. Measured on the TV: streaming ~7.5 fps effective at 720p (~1.4 MB/s per client), CPU 11-26% of one core, private dirty ~18 MB idle / ~23 MB streaming. Total PSS swings 24-63 MB only because of reclaimable clean file pages (apk/so/oat mmaps), so private dirty is the number to watch. Layer 2: `kill`/`am crash` mid-stream restarts in 1-2 s; Ktor CIO reports a bind failure from a worker coroutine and kills the process, so the service checks the port first and retries every 5 s; a watchdog reopens the camera after 6 s without frames. Not tested: physical USB unplug/replug and a camera held by another app. Layer 3: basic auth, `/enabled`, `/settings`, config over `am broadcast` (receiver guarded by `DUMP`). Layer 4: HA entities live (see home-server `docs/home-assistant/HANDOFF-TV.md`). Layer 5: regression passed before and after a reboot; streaming PSS ~23 MB.

## Goal

The Sala TV's USB webcam shows up in Home Assistant as `camera.tv_sala_camera`, with an on/off switch, on the dashboard page **Câmeras** — without Kiosk Satellite and without breaking QuickBars.

User's decisions: new **private** repo **`icaromol/uvc-tv-cam`** in a new folder **`~/dev/uvc-tv-cam`** (`~/dev` is the projects folder); video protected by **basic auth** (password in `.env`). The user rejected reinstalling Kiosk ("não é pra reinstalar o Kiosk").

## Why our own app

- Kiosk Satellite worked but is too heavy (~110–160 MB PSS) and got QuickBars killed (home-server `docs/home-assistant/HANDOFF-TV.md`). It was installed, then **uninstalled again** on 2026-11-21.
- Direct access is impossible: `/dev/video0` is `system:camera 0660`, the ADB shell (uid 2000) isn't in group `camera`, no root.
- QuickBars has no camera feature. IP Webcam is "not compatible" in the TV's Play Store.

## Device facts (read-only over ADB, 2026-11-21)

| Item | Value |
|---|---|
| TV | TCL "Smart TV Pro" (SEMP TCL 55C725), Google TV / **Android 11 (SDK 30)**, `armeabi-v7a`, fingerprint `TCL/G03_4K_GB/BeyondTV4:11/RP1A.200622.001/AR09` |
| RAM | **2 GB total, ~440 MB available** |
| ADB | `adb -s 192.168.18.151:5555` (network debugging on, already authorized for this WSL machine) |
| Camera | Camera2 sees **one external camera, id `100`**, hardware level `EXTERNAL`. USB "FHD Camera" (it also has a mic; not needed) |
| Formats | **JPEG directly (format 33)** at 320×240, 640×480, 1024×576, **1280×720**, 1600×896, **1920×1080** (+ YUV / PRIVATE), ~30 fps → the app never encodes video, it forwards JPEG frames |
| TCL killers | `com.tcl.guard` (log tag `TGuardMemoryManagerKillHandler`) is **`disabled-user`** since 2026-11-21, but its process (pid ~1021) is still alive. Undo: `pm enable com.tcl.guard`. TclAppBoot refused service restarts (`default_borbid`); `APP_AUTO_START` appop needs `allow` |
| Must survive | **QuickBars** (`dev.trooped.tvquickbars`): every silent TV notice goes through it (`script.tv_sala_notificar`). Rule: **the TV never talks over a video** (no audio from our app anyway) |

## Design (simplest thing end to end, then layers)

- **MJPEG over HTTP.** HA's core **MJPEG IP Camera** integration (config flow, basic auth, separate still URL) consumes it, no add-on. H.264/RTSP only if MJPEG proves too heavy (720p at 10 fps ≈ 1 MB/s, only while watched).
- **Camera opens on demand:** no client → camera closed (no RAM/CPU, LED off). First `/stream.mjpg` or `/snapshot.jpg` opens it; it closes ~10 s after the last client.
- Pieces (one module, small classes):
  - `CameraSource`: Camera2 on id 100, `ImageReader` JPEG at the configured size, target FPS range, keeps only the latest frame (`StateFlow<Frame?>`), ref-counted open/close, retry on `onDisconnected`/errors (USB replug).
  - `CameraHttpServer`: **Ktor server, CIO engine**. `GET /stream.mjpg` (multipart/x-mixed-replace, per-client fps cap), `GET /snapshot.jpg` (waits for 12 frames so exposure settles), `GET /status` (JSON, fields listed in the README endpoint table), `POST /enabled` `{"enabled": true|false}`, `POST /settings` `{size,fps}`. Basic auth on everything. Disabled → camera closed, 503.
  - `CameraService`: foreground service `foregroundServiceType="camera"`, owns server + source, `START_STICKY`.
  - `MainActivity`: Leanback-launchable status screen (URL, enabled, last error), and the trampoline that starts the service **while the app is visible** (Android 11 *while-in-use* rule blocks camera access for an FGS started from the background).
  - `BootReceiver`: `BOOT_COMPLETED` → launch `MainActivity` (allowed after `appops set <pkg> SYSTEM_ALERT_WINDOW allow`), which starts the service and finishes.
  - Config (port, user, password, size, fps) in `SharedPreferences`, set once over ADB (`am broadcast` with extras). No settings UI.
- Stack (check latest stable at execution, then pin exactly): Kotlin 2.x, AGP 8.x, Gradle wrapper, `minSdk 30`, `targetSdk 34`, Ktor CIO, kotlinx-coroutines. No CameraX (weak external-camera support).
- **Build in Docker, not on WSL** (no JDK/SDK installed here): `docker/Dockerfile` (eclipse-temurin 17 + Android cmdline-tools, platform 34, pinned build-tools) + `scripts/build.sh` (Gradle cache in a named volume). Release keystore outside the repo (`~/.config/uvc-tv-cam/release.jks`, passwords in the repo's gitignored `.env`). `scripts/install.sh`: `adb install -r`, `pm grant <pkg> android.permission.CAMERA`, `appops set <pkg> APP_AUTO_START allow`, `appops set <pkg> SYSTEM_ALERT_WINDOW allow`, push config, start the activity.

## Repo setup (`~/dev/uvc-tv-cam`)

- From `~/dev/_Template`: copy `CLAUDE.md` (dev principles) and `.vscode/`; **skip `.husky`** (its hook runs `pnpm check`). Add a project section to `CLAUDE.md` with the device facts above.
- **Template rule: zero AI attribution** in this repo (no `Co-Authored-By`, no "Generated with…"), overriding the environment default. (The home-server repo keeps its own convention.)
- `.gitignore` (build/, .gradle/, .env, *.jks, local.properties), `README.md` (what, build, install, endpoints, HA setup), `docs/DEVICE.md` (TCL facts, tguard/TclAppBoot notes, undo commands). Copy this handoff into the repo as `docs/PLAN.md`.
- `gh repo create icaromol/uvc-tv-cam --private --source . --push` once layer 0 works. Push afterwards only when the user asks.

## Layers (each ends working on the real TV)

0. **Spike: prove the risky part first.** Build env + `MainActivity` + `CameraService` + `GET /snapshot.jpg`. Snapshot must work (a) app in front, (b) after Home, (c) with YouTube in front, (d) after a TV reboot via `BootReceiver`. If (b)/(c) fail: keep the FGS started from the visible activity; `cmd deviceidle whitelist +<pkg>`; read `logcat` for `TGuard` / `TclAppBoot`. **If Android/TCL can't keep it alive, stop and report**: no heavier system changes (e.g. disabling TclAppBoot) without the user's explicit OK.
1. **MJPEG stream** + on-demand open/close + fps cap + `/status`. Measure `dumpsys meminfo <pkg>` (target < 40 MB idle, < 70 MB streaming) and `top`.
2. **Resilience:** USB unplug/replug, camera busy, port in use, service restarted by the system, reboot.
3. **Auth + enabled + settings** endpoints; config via ADB.
4. **Home Assistant (home-server repo):**
   - MJPEG integration through the config-flow API: `mjpeg_url http://192.168.18.151:8080/stream.mjpg`, `still_image_url …/snapshot.jpg`, basic auth from `.env` `TVCAM_USER` / `TVCAM_PASS` → rename to **`camera.tv_sala_camera`**, area Sala de estar.
   - On/off: **`switch.tv_sala_camera_enabled`** (on = camera on). Copy the pattern of `docs/home-assistant/packages/cameras.yaml` (rest_command + rest binary_sensor + template switch), as `packages/tv_camera.yaml`, copied to `/homeassistant/packages/` over SSH (`ssh -i ~/.ssh/ha_hp_ed25519 hassio@192.168.18.147`, `sudo`; secrets in `/homeassistant/secrets.yaml`, back it up first; run `POST /api/config/core/check_config` before restarting HA).
   - The dashboard already expects these ids: `tools/build-dashboard.py` has the `TV da Sala` entry in `CAMERAS` and `camera.tv_sala_camera → switch.tv_sala_camera_enabled` in `POWER`, so after the entities exist just run `build-dashboard.py` + `push-dashboard.mjs`. Also add `switch.tv_sala_camera_enabled` to `script.cameras_ligar_todas` / `cameras_desligar_todas` (`docs/home-assistant/automations/cameras/local.yaml`) and re-upload them.
5. **Regression on the TV (must pass):** Home → Spotify → YouTube → Home with a QuickBars banner + button working **and** the camera stream alive; then the same after a TV reboot.

## Lessons from the other cameras (2026-11-21)

- HA Generic Camera with a still-image URL that opens the device a second time fails ("device in use"); prefer stills taken from the same running stream. For this app that means `/snapshot.jpg` must reuse the open camera/latest frame, never open it twice.
- Read secrets from `.env` without printing them (`HA_TOKEN`, keys may have CRLF).

## Docs to update when done

- New repo: `README.md`, `docs/DEVICE.md`, `docs/PLAN.md`.
- home-server: `HANDOFF-TV.md` (camera via `uvc-tv-cam`, Kiosk stays removed, `com.tcl.guard` state + undo), `docs/home-assistant/cameras/README.md` table, house inventory (`docs/house/README.md`).
- Commit in home-server only your own paths (`git commit -- <paths>`; other sessions share the worktree).

## Done when

`camera.tv_sala_camera` shows live video on the Câmeras page, `switch.tv_sala_camera_enabled` turns it on/off, the layer-5 regression passes, and the app stays under the memory targets.
