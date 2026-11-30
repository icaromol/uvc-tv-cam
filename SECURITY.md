# Security policy

## Reporting a vulnerability

Report privately through GitHub: [Report a vulnerability](../../security/advisories/new).
Do not open a public issue, pull request or discussion for a security problem.

Include what you found, the steps or a proof of concept, and what an attacker
gains. This is a single-maintainer project: expect an acknowledgement within 14
days, best effort. Only the latest release is supported.

## What the app exposes

- An HTTP server on all IPv4 interfaces (`CameraHttpServer.kt`, `host = "0.0.0.0"`),
  on port 8080 by default (`Config.kt`).
- Every route is behind HTTP basic auth (`CameraHttpServer.kt`). With no password
  configured, every request gets `401` (fail closed).
- Credentials are compared in constant time.
- Endpoints: live MJPEG, snapshot, status (state, sizes, fps, uptime, memory, last
  camera error), enable/disable, and size/fps.
- Credentials and the port cannot be changed over HTTP; they can only be set over
  ADB.
- The app opens no outbound connections: there is no cloud, no telemetry, and no
  client socket.

## Threat model

- Anyone on the same network can reach the port.
- Without credentials they get `401`. There is no rate limiting, so a weak
  password can be guessed. `scripts/install.sh` generates a random 24-character
  password; use it.
- Anyone who can observe the traffic (shared Wi-Fi, ARP spoofing, a compromised
  device on the path) gets the credentials and the video. Basic auth over plain
  HTTP sends the credentials with every request, and Home Assistant polls
  `/status` every 30 s in the example.
- Holding the credentials gives live video, snapshots, on/off and size/fps. It
  does not give configuration, files, or anything else on the device.
- Opening many streams can exhaust bandwidth or memory (denial of service).
- On the device:
  - The configuration, including the password in clear text, lives in
    app-private SharedPreferences. Backup is disabled
    (`android:allowBackup="false"`). Only root, or `run-as` on debug builds, can
    read it.
  - `ConfigReceiver` is exported but guarded by `android.permission.DUMP`, which
    only the ADB shell holds.
  - `BootReceiver` is exported because it must receive the protected
    `BOOT_COMPLETED` broadcast, and it ignores every other action
    (`BootReceiver.kt`).
  - `MainActivity` is exported as the launcher; starting it only starts the
    service.
- **ADB is the bigger risk.** Network debugging gives full control of the TV to
  anyone whose key gets authorized. Turn it off after setup, and turn it back on
  only to reconfigure.

## Deployment guidance

- Use a wired connection, or a trusted or IoT VLAN shared with Home Assistant.
- Never forward the port, and never expose it to the internet.
- If remote viewing is needed, use Home Assistant's own remote access, which
  proxies the camera.
- TLS is not built in. A reverse proxy elsewhere does not protect the
  TV-to-proxy hop, so isolate the network instead.

## Known limitations, by design for now

- No TLS.
- The password is stored in clear text on the device.
- No rate limiting.
- A single user.

## Permissions

From `AndroidManifest.xml`:

| Permission | Why | Required? |
| --- | --- | --- |
| `CAMERA` | Open the USB camera through Camera2 | Yes. Granted with `pm grant` or by the prompt on first launch (`MainActivity.kt`) |
| `INTERNET` | Listen on the HTTP port | Yes |
| `FOREGROUND_SERVICE` | Keep the camera server running | Yes |
| `FOREGROUND_SERVICE_CAMERA` | Camera-type foreground service | Required from Android 14 (`targetSdk 34`) |
| `RECEIVE_BOOT_COMPLETED` | Start after boot | Optional (no autostart without it) |
| `SYSTEM_ALERT_WINDOW` (appop) | Lets `BootReceiver` start `MainActivity` from the background after boot (Android 10+ background-start exemption). The app never draws an overlay | Optional. Needed only for autostart after boot |
