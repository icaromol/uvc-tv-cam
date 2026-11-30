# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.1.0] - 2026-11-29

### Added

- MJPEG stream at `/stream.mjpg` and snapshots at `/snapshot.jpg`, both behind
  HTTP basic auth.
- `/status` JSON with state, sizes, fps, uptime, private dirty memory and the last
  camera error.
- `/enabled` and `/settings` to switch the camera and change size and fps at
  runtime.
- Configuration over ADB with `ConfigReceiver`.
- The camera opens on demand and closes 10 s after the last client.
- Autostart after boot through a foreground-service trampoline.
- Vendor hook: `scripts/install.sh` applies `scripts/vendor/<manufacturer>.sh`
  when one exists.

### Changed

- `/status` reports `private_dirty_mb` instead of `pss_mb`.
- Config validation is shared: one size parser and one credential check, with
  invalid values ignored and logged.

### Fixed

- `scripts/install.sh` is device-agnostic: it requires an ADB target and no
  longer hardcodes an address.

[Unreleased]: https://github.com/icaromol/uvc-tv-cam/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/icaromol/uvc-tv-cam/releases/tag/v0.1.0
