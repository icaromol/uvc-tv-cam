# Architecture

This page is for contributors. It describes how the pieces fit together and why.

## Components

```mermaid
flowchart TD
    MainActivity -->|startForegroundService| CameraService
    CameraService --> CameraSource
    CameraService --> CameraHttpServer
    ConfigStore["ConfigStore (StateFlow<Config>)"] --> CameraSource
    ConfigStore --> CameraHttpServer
    ConfigReceiver -->|update| ConfigStore
    BootReceiver -->|startActivity| MainActivity
```

- `MainActivity` is the launcher. When the camera permission is granted it starts
  `CameraService` with `startForegroundService`.
- `CameraService` is a camera-type foreground service. It owns one `CameraSource`
  and one `CameraHttpServer`, and restarts the source when the config changes.
- `ConfigStore` holds the current `Config` in a `StateFlow`. Every component
  reads it.
- `ConfigReceiver` writes config updates into `ConfigStore` (ADB only, guarded by
  `DUMP`).
- `BootReceiver` starts `MainActivity` after boot.

## The boot trampoline

Android 11 blocks a camera foreground service that was started from the
background. The app works around this with a small chain:

1. `BOOT_COMPLETED` reaches `BootReceiver`.
2. `BootReceiver` starts `MainActivity` with the `from_boot` extra. This
   background activity start is allowed by the `SYSTEM_ALERT_WINDOW` appop.
3. While `MainActivity` is visible, it starts the foreground service.
4. Because it came from boot, `MainActivity` then calls `finish()`.

## Camera lifecycle

- Reference counting: `acquire()` and `release()`. The camera opens on the first
  client and closes 10 s (`CLOSE_DELAY_MS`) after the last one.
- A generation counter increments on every open and close, so late callbacks from
  an old session are dropped.
- A stall watchdog (`watchStalls`) reports `stalled: no frames for 6s` when no
  frame arrives for 6 s (`STALL_MS`) while clients are connected.
- After a loss the source retries 2 s later (`RETRY_DELAY_MS`) while clients
  remain and the camera is enabled.

## Frames

`CameraSource` uses an `ImageReader` in JPEG format with 2 buffers. Only the
latest frame is kept in a `StateFlow<Frame?>`, so a slow client never builds a
queue. On the generic external-camera HAL, Android's camera service produces the
JPEGs itself, so the encoding cost sits in the camera service, not in this app.

## Configuration changes and the port

- `CameraService` watches the enabled/size/fps part of the config and restarts
  the camera on a change (`CameraService.kt`).
- A port change cannot rebind the running server, so it needs an app restart.
- Before binding, the service checks that the port is free (`portIsFree`). Ktor
  CIO reports a bind failure from a worker coroutine and would kill the process,
  so the check happens first and a failure is retried every 5 s.

## Design limits

- No settings UI on purpose: configuration is over ADB, which the audience
  already needs.
- A single Gradle module.
