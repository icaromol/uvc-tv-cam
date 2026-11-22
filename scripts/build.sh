#!/usr/bin/env bash
# Build inside Docker (no JDK/SDK on the host). Usage: scripts/build.sh [gradle args]; default task: assembleDebug.
# Building the image downloads the Android command-line tools and accepts the Android SDK License Agreement
# (https://developer.android.com/studio/terms).
# Release signing is optional: put release.jks in $UVC_KEYSTORE_DIR (default ~/.config/uvc-tv-cam) and set
# UVC_KEYSTORE_PASSWORD and UVC_KEY_ALIAS (environment or .env). Without a keystore, assembleRelease
# produces app-release-unsigned.apk.
set -euo pipefail
cd "$(dirname "$0")/.."

IMAGE=uvc-tv-cam-build
docker build -q -t "$IMAGE" docker >/dev/null

if [ -f .env ]; then set -a; . ./.env; set +a; fi

KEYSTORE_DIR="${UVC_KEYSTORE_DIR:-${XDG_CONFIG_HOME:-$HOME/.config}/uvc-tv-cam}"

if [ "$#" -eq 0 ]; then set -- assembleDebug; fi

args=(--rm --user "$(id -u):$(id -g)"
  -v "$PWD":/workspace -w /workspace
  -v uvc-tv-cam-gradle:/gradle-cache)
if [ -f "$KEYSTORE_DIR/release.jks" ]; then
  args+=(-v "$KEYSTORE_DIR":/keystore:ro -e UVC_KEYSTORE_PASSWORD -e UVC_KEY_ALIAS)
fi

docker run "${args[@]}" "$IMAGE" ./gradlew --no-daemon "$@"
