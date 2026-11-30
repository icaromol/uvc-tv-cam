# Contributing

Thanks for helping. This project has one maintainer, so a small, focused pull
request that fits the scope below gets reviewed fastest.

## Scope

USB webcam on an Android TV or box to LAN MJPEG, snapshot, status, enable and
settings, configured over ADB.

Out of scope: a settings UI, RTSP/H.264, audio, recording, cloud, and motion
detection. A change outside this scope gets "out of scope, closing; a fork is
welcome".

## Build

Docker only; no JDK or SDK on the host, and no keystore needed.

```
scripts/build.sh assembleDebug testDebugUnitTest lintDebug
```

## Testing on a real device

Use a debug APK and point `install.sh` at it:

```
APK=app/build/outputs/apk/debug/app-debug.apk scripts/install.sh <serial>
```

A debug build has a different signature from a release build, so uninstall the
release first.

## Tests

Tests are pure Kotlin, in `app/src/test`. Every bug fix in pure logic comes with a
test.

Device reports and vendor files are the easiest way to contribute: see
[`docs/devices/README.md`](docs/devices/README.md).

## Rules

- One logical change per pull request.
- Conventional Commits (`fix(scope): ...`, `docs: ...`).
- Update the docs in the same pull request.
- Explain the root cause in the pull request body.

## Response expectation

Best effort, about every two weeks.

## Licensing

The project is [MIT](LICENSE). By submitting a contribution you agree that it is
licensed under the same terms. There is no CLA and no sign-off line to add.

## Dependencies

Dependabot keeps Gradle and GitHub Actions dependencies current. It does not bump
the `ARG` values in `docker/Dockerfile` (command-line tools, platform, build-tools)
or the wrapper checksum. Review those by hand when bumping the Android Gradle
Plugin.
