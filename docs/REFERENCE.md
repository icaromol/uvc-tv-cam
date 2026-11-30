# Reference: configuration and HTTP API

This page is for integrators. It documents how to configure the app over ADB and
what the HTTP API does. Behaviour is taken from the code; file names in brackets
point at the source.

## Configuration over ADB

The package is `io.github.icaromol.uvctvcam`. The command shape is:

```
adb shell am broadcast -n <pkg>/.ConfigReceiver -a <pkg>.CONFIG ...
```

The receiver requires `android.permission.DUMP`, so only the ADB shell can send
it. The `-a` action is conventional; the code does not check it
(`ConfigReceiver.kt`).

Extras and defaults (`Config.kt`):

| Extra | Type | Default | Effect |
| --- | --- | --- | --- |
| `user` | `--es` | `""` | Login user. An empty user or password denies every request |
| `pass` | `--es` | `""` | Login password |
| `size` | `--es` | `1280x720` | Format `WxH`, 2–4 digits each. The closest JPEG size the camera supports is used (`CameraSource.kt`). Invalid values are ignored and logged |
| `fps` | `--ei` | `10` | Range 1–30. Invalid values are ignored and logged. Passing it with `--es` reads as 0 |
| `port` | `--ei` | `8080` | Range 1024–65535, otherwise ignored and logged. **Needs an app restart** (`am force-stop`, then start the app) |
| `enabled` | `--ez` | `true` | Off means the camera is closed and the video endpoints answer `503` |

## HTTP API

All routes need basic auth (realm `uvc-tv-cam`). A missing or wrong credential
gets `401`.

| Route | Behaviour |
| --- | --- |
| `GET /snapshot.jpg` | Opens the camera if it is idle and waits for frame 12 so exposure settles. Waits at most 8 s, then answers `503 camera unavailable: <last error or "no frames">`. While disabled: `503 disabled` |
| `GET /stream.mjpg` | `multipart/x-mixed-replace; boundary=frame`. Each client is paced to the configured fps. The stream ends when the camera is disabled. While disabled: `503 disabled` |
| `GET /status` | JSON with `enabled`, `camera_open`, `clients`, `size` (null while closed), `configured_size`, `fps`, `uptime_s`, `private_dirty_mb`, `last_error` |
| `POST /enabled` | `{"enabled": true}` or `{"enabled": false}`. A non-boolean value gets `400`. Answers with the status JSON |
| `POST /settings` | `{"size":"WxH","fps":N}`, both optional. A bad size or an fps outside 1–30 gets `400`. Applied immediately, by reopening the camera |

Other behaviour:

- `401` when the credentials are missing or wrong.
- The camera closes 10 s after the last client (`CameraSource.kt`).
- Several clients share one open camera.
- Camera selection: the first camera with `LENS_FACING_EXTERNAL`, otherwise the
  first camera of any kind (`CameraSource.kt`). On a device that also has a
  built-in camera and no external one, the built-in camera is used.
