# uvc-tv-cam

Turn a USB webcam on an Android TV or box into a LAN MJPEG camera for Home
Assistant. The app is small and the camera is on only while someone watches.

Why this one:

- Tiny: about 20 MB of private memory while streaming, measured on the tested TV.
- The camera is on only while someone watches. The LED is off otherwise, and the
  camera closes 10 s after the last client.
- The app does no video encoding. JPEG frames come from Android's camera service.

## Screenshot

_A screenshot of the Home Assistant camera card will be added here._

## Privacy

No cloud, no telemetry, LAN only. The camera opens on demand and closes when the
last viewer leaves.

## Requirements

- Android 11 or newer (`minSdk 30`).
- The device reports `android.hardware.camera.external` and lists the webcam as
  an EXTERNAL Camera2 camera.
- ADB access for setup.

## Compatibility

Tested on: TCL 55C725 (Google TV, Android 11).

Should work on: Android 11+ devices that report
`android.hardware.camera.external`. Untested on Android 12+.

Tried it on another device? Add it in five minutes:
[`docs/devices/README.md`](docs/devices/README.md).

## Quickstart

1. Download the APK from Releases.
2. Install it over ADB and send the credentials (see
   [`docs/REFERENCE.md`](docs/REFERENCE.md)).
3. Add the MJPEG IP Camera integration in Home Assistant with the stream and
   snapshot URLs from [`docs/HOME-ASSISTANT.md`](docs/HOME-ASSISTANT.md).

## Limitations

- Only one device was tested.
- HTTP with basic auth only; see [`SECURITY.md`](SECURITY.md).
- Configuration is over ADB only; there is no settings UI.
- Android 12+ is untested.

## Documentation

- [`docs/REFERENCE.md`](docs/REFERENCE.md): configuration over ADB and the HTTP
  API.
- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md): how the pieces fit together.
- [`docs/HOME-ASSISTANT.md`](docs/HOME-ASSISTANT.md): Home Assistant setup.
- [`docs/devices/README.md`](docs/devices/README.md): tested devices and how to
  report one.

## Build from source

Docker only; no JDK or SDK on the host.

```
scripts/build.sh
```

This builds `app/build/outputs/apk/debug/app-debug.apk`. Release signing is
optional: put `release.jks` in `$UVC_KEYSTORE_DIR` and set
`UVC_KEYSTORE_PASSWORD` and `UVC_KEY_ALIAS`. Without a keystore,
`assembleRelease` produces an unsigned APK.

## Release signing

Official releases are signed with a project key. Verify the signer certificate
SHA-256 fingerprint:

- `keytool -list -v`: `58:7F:3E:0A:83:1E:45:18:AB:49:1F:1B:6D:C5:92:CF:7E:DC:E9:B3:6F:73:A4:77:2E:18:61:D1:A3:AA:C5:39`
- `apksigner verify --print-certs`: `587f3e0a831e4518ab491f1b6dc592cf7edce9b36f73a4772e1861d1a3aac539`

## Alternatives

Other ways to get a camera into Home Assistant include a dedicated IP camera, a
general-purpose camera app that serves MJPEG, or a heavier kiosk app. Each has its
own trade-offs in size, features and setup.

## License

MIT, see [`LICENSE`](LICENSE).

Third-party components keep their own licenses; see
[`THIRD-PARTY-NOTICES.md`](THIRD-PARTY-NOTICES.md).

## Trademark

Not affiliated with or endorsed by Google, TCL or the Home Assistant project.
Product names are used only to describe compatibility.
