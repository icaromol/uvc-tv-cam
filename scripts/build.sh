#!/usr/bin/env bash
# Build inside Docker (no JDK/SDK on the host). Usage: scripts/build.sh [gradle args]; default task: assembleRelease.
# Needs .env (UVC_KEYSTORE_PASSWORD, UVC_KEY_ALIAS) and ~/.config/uvc-tv-cam/release.jks.
set -euo pipefail
cd "$(dirname "$0")/.."

IMAGE=uvc-tv-cam-build
docker build -q -t "$IMAGE" docker >/dev/null

set -a
. ./.env
set +a

if [ "$#" -eq 0 ]; then set -- assembleRelease; fi

docker run --rm --user "$(id -u):$(id -g)" \
  -v "$PWD":/workspace -w /workspace \
  -v uvc-tv-cam-gradle:/gradle-cache \
  -v "$HOME/.config/uvc-tv-cam":/keystore:ro \
  -e UVC_KEYSTORE_PASSWORD -e UVC_KEY_ALIAS \
  "$IMAGE" ./gradlew --no-daemon "$@"
