#!/usr/bin/env bash
# Install the release APK on the TV and grant what TCL/Android need. Usage: scripts/install.sh [adb-serial]
set -euo pipefail
cd "$(dirname "$0")/.."

TV="${1:-${TV:-192.168.18.151:5555}}"
PKG=dev.icaromol.uvctvcam
APK=app/build/outputs/apk/release/app-release.apk
ADB=(adb -s "$TV")

adb connect "$TV" >/dev/null
state=$("${ADB[@]}" get-state 2>&1 || true)
if [ "$state" != "device" ]; then
  echo "TV not ready ($state). Accept the USB debugging prompt on the TV, then retry." >&2
  exit 1
fi

"${ADB[@]}" install -r "$APK"
"${ADB[@]}" shell pm grant "$PKG" android.permission.CAMERA
"${ADB[@]}" shell appops set "$PKG" APP_AUTO_START allow
"${ADB[@]}" shell appops set "$PKG" SYSTEM_ALERT_WINDOW allow
"${ADB[@]}" shell cmd deviceidle whitelist +"$PKG"
"${ADB[@]}" shell am start -n "$PKG/.MainActivity"
echo "installed; snapshot: http://${TV%%:*}:8080/snapshot.jpg"
