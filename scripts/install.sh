#!/usr/bin/env bash
# Install the release APK on the TV and grant what TCL/Android need. Usage: scripts/install.sh <adb-serial>  (or TV=<adb-serial>; APK=<path> overrides the default release APK)
set -euo pipefail
cd "$(dirname "$0")/.."

TV="${1:-${TV:-}}"
if [ -z "$TV" ]; then echo "usage: scripts/install.sh <adb-serial>  (e.g. <tv-ip>:5555)" >&2; exit 2; fi

if ! grep -qs '^TVCAM_PASS=' .env; then
  printf 'TVCAM_USER=tvcam\nTVCAM_PASS=%s\n' "$(head -c 24 /dev/urandom | base64 | tr -d '/+=' | head -c 24)" >> .env
fi
set -a
. ./.env
set +a

PKG=io.github.icaromol.uvctvcam
APK="${APK:-app/build/outputs/apk/release/app-release.apk}"
[ -f "$APK" ] || { echo "APK not found: $APK" >&2; exit 1; }
ADB=(adb -s "$TV")

case "$TV" in *:*) adb connect "$TV" >/dev/null ;; esac
state=$("${ADB[@]}" get-state 2>&1 || true)
if [ "$state" != "device" ]; then
  echo "TV not ready ($state). Accept the USB debugging prompt on the TV, then retry." >&2
  exit 1
fi

"${ADB[@]}" install -r "$APK"
"${ADB[@]}" shell pm grant "$PKG" android.permission.CAMERA
"${ADB[@]}" shell appops set "$PKG" SYSTEM_ALERT_WINDOW allow
"${ADB[@]}" shell cmd deviceidle whitelist +"$PKG"
"${ADB[@]}" shell am broadcast -n "$PKG/.ConfigReceiver" -a "$PKG.CONFIG" \
  --es user "$TVCAM_USER" --es pass "$TVCAM_PASS" >/dev/null
"${ADB[@]}" shell am start -n "$PKG/.MainActivity"

VENDOR="${VENDOR:-$("${ADB[@]}" shell getprop ro.product.manufacturer | tr -d '\r' | tr 'A-Z' 'a-z' | cut -d' ' -f1 | tr -cd 'a-z0-9')}"
if [ "$VENDOR" != none ] && [ -f "scripts/vendor/$VENDOR.sh" ]; then echo "applying scripts/vendor/$VENDOR.sh"; . "scripts/vendor/$VENDOR.sh"; fi

echo "installed; the TV screen shows the snapshot URL (basic auth, credentials in .env)"
