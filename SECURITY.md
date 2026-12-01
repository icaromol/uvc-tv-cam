# Security Policy

## 1. Reporting a vulnerability

Use GitHub private vulnerability reporting: open the **Security** tab and choose **Report a vulnerability**. Do not open a public issue for a vulnerability.

Expect an acknowledgement within 14 days. This is a best-effort process run by one maintainer. Only the latest release is supported.

## 2. What the app exposes

- An HTTP server on all IPv4 interfaces (`host = "0.0.0.0"`, `CameraHttpServer.kt:39`), port 8080 by default (`Config.kt:10`).
- Every route is behind HTTP basic auth (`CameraHttpServer.kt:40-50`). When no user or password is configured, every request gets `401` (fail closed).
- Credentials are compared with `MessageDigest.isEqual`, a constant-time comparison (`Config.kt:28-30`).
- Routes: live MJPEG (`/stream.mjpg`), snapshot (`/snapshot.jpg`), status (`/status`: enabled state, size, fps, uptime, private memory, last camera error), enable/disable (`POST /enabled`) and size/fps (`POST /settings`).
- Credentials and the port cannot be changed over HTTP. They are set only over ADB through `ConfigReceiver`, which requires `android.permission.DUMP` (only the ADB shell holds it).
- No outbound connections, no cloud, no telemetry: the app opens no client sockets.

## 3. Threat model

- Anyone on the same network can reach the port.
- Without credentials, every request gets `401`. There is no rate limiting, so a weak password can be guessed. `scripts/install.sh` generates a random 24-character password; use it.
- Anyone who can observe the traffic (shared Wi-Fi, ARP spoofing, a compromised device on the path) gets both the credentials and the video. Basic auth over plain HTTP sends the credentials with every request, and Home Assistant polls `/status` every 30 s in the example setup.
- Holding the credentials gives live video, snapshots, on/off and size/fps changes. It does not give configuration, files, or anything else on the device.
- Opening many streams can exhaust bandwidth or memory (denial of service).
- On the device:
  - The configuration, including the password in clear text, lives in app-private SharedPreferences. Backup is disabled (`android:allowBackup="false"`). Only root, or `run-as` on debug builds, can read it.
  - `ConfigReceiver` is exported but guarded by `android.permission.DUMP`.
  - `BootReceiver` is exported because it must receive the protected `BOOT_COMPLETED` broadcast, and it ignores every other action (`BootReceiver.kt:9`).
  - `MainActivity` is exported as the launcher; starting it only starts the service.
- **ADB is the bigger risk.** Network debugging gives full control of the TV to anyone whose key gets authorized. Turn it off after setup, and turn it back on only to reconfigure.

## 4. Deployment guidance

- Use a wired network, or a trusted or IoT VLAN shared with Home Assistant.
- Never forward the port and never expose it to the internet.
- If remote viewing is needed, use Home Assistant's own remote access, which proxies the camera.
- TLS is not built in. A reverse proxy elsewhere does not protect the TV-to-proxy hop, so isolate the network instead. See [HTTPS and payload encryption: analysis](#https-and-payload-encryption-analysis).

## 5. Known limitations by design

- No TLS (see [HTTPS and payload encryption: analysis](#https-and-payload-encryption-analysis)).
- Password stored in clear text on the device.
- No rate limiting.
- A single user.

## 6. Permissions

From `app/src/main/AndroidManifest.xml`:

| Permission | Why | Required? |
|---|---|---|
| `CAMERA` | Open the USB camera through Camera2 | Yes. Granted with `pm grant` or by the prompt on first launch (`MainActivity.kt:34-38`) |
| `INTERNET` | Listen on the HTTP port | Yes |
| `FOREGROUND_SERVICE` | Keep the camera server running | Yes |
| `FOREGROUND_SERVICE_CAMERA` | Camera-type foreground service | Yes on Android 14+ (`targetSdk 34`) |
| `RECEIVE_BOOT_COMPLETED` | Start after boot | Optional. Without it there is no autostart after boot |
| `SYSTEM_ALERT_WINDOW` (appop) | Lets `BootReceiver` start `MainActivity` from the background after boot (Android 10+ background-start exemption). The app never draws an overlay | Optional. Needed only for autostart after boot |

## HTTPS and payload encryption: analysis

**Short answer:** HTTPS *is* the packet encryption. Adding homemade encryption on top of the MJPEG payload is not a serious option: it breaks Home Assistant, adds new risk, and gains nothing. The app keeps HTTP with basic auth.

| Approach | Difficulty | Viable? | Pros | Cons |
|---|---|---|---|---|
| A. Keep HTTP + basic auth | Low | Yes, today | Simple; no certificates to set up or renew; works with the Home Assistant MJPEG IP Camera integration | Credentials and video are in clear text on the LAN |
| B. TLS with a self-signed certificate inside the app (Ktor `sslConnector` + PKCS12 keystore) | Medium | Possible, not now | Encrypts the TV-to-client hop; no external component | Certificate trust must be managed on the TV and in Home Assistant; `verify_ssl: false` disables the check and does not stop a man in the middle; more CPU and RAM on the 2 GB SoC; needs a migration from MJPEG IP Camera to Generic Camera in Home Assistant; key storage on the device |
| C. TLS reverse proxy in front of the app | Low–medium | Partly | No app change | Does not protect the TV-to-proxy hop; adds another component to run and secure; does not help a direct Home Assistant connection |
| D. A real CA certificate on the device | High | Not practical | Clients trust the certificate without extra setup | Public CAs do not issue certificates for private LAN addresses or names; renewal and key management on a TV are heavy |
| E. Encrypt the payload over HTTP | Medium | No | None that basic auth does not already give | Homemade crypto; breaks Home Assistant; new bugs and key handling; still no server authentication |
| F. mTLS | High | No | Strong mutual authentication | Client certificates must be distributed to every client and renewed; breaks the simple setup; heavy for one maintainer |

### Why TLS on the device does not pay off today

- The camera lives on a trusted LAN or IoT VLAN.
- A self-signed certificate with `verify_ssl: false` does not stop a man in the middle, so it does not remove the main threat.
- Home Assistant's MJPEG IP Camera integration would need a migration to Generic Camera.
- TLS costs CPU and RAM on the 2 GB SoC.
- The gain is limited while the traffic stays inside the trusted network.

### When to reconsider

- Shared Wi-Fi or guest network: TLS with a self-signed certificate and Home Assistant Generic Camera.
- Access from outside the LAN: use Home Assistant's own remote access, not TLS in the app.

### Recommendation

Keep HTTP with basic auth. Isolate the network, use the generated password, and turn ADB off after setup.
