# Devices

Tested devices and how to add yours. The table is kept by hand, one row per
device file.

## Compatibility

| Device | Android | Result | Autostart | Vendor extras | Report |
| --- | --- | --- | --- | --- | --- |

No devices are listed yet. See "Add your device" below.

## Add your device in five minutes

1. Run the compatibility probe on the TV:

   ```
   adb shell pm list features | grep -E 'camera.external|usb.host'
   adb shell getprop ro.build.version.release
   adb shell getprop ro.product.manufacturer
   adb shell getprop ro.product.model
   ```

2. Copy `_template.md` to `<vendor>-<model>.md`.
3. Fill it in.
4. Add one table row above.
5. Open a pull request.

With no git, open a "Device report" issue instead; the maintainer turns it into a
file.

## ADB says "unauthorized"

If `adb connect <tv-ip>:5555` fails with `failed to authenticate` and
`adb devices` shows `unauthorized`, the adb server is probably running with a
different RSA key than yours (another `HOME` or user, WSL, another computer).
Restart it from the `HOME` that holds `~/.android/adbkey`, then reconnect:

```
adb kill-server
adb start-server
adb connect <tv-ip>:5555
```

Accept "Allow USB debugging?" on the TV, and check "Always allow from this
computer".

If the dialog does not appear, revoke the USB debugging authorizations in
Developer options and try again, or authorize once over USB (`adb tcpip 5555`).

## Your vendor needs extra commands?

Add `scripts/vendor/<manufacturer>.sh`, named after
`getprop ro.product.manufacturer` in lowercase. Each command must be reversible,
non-fatal (`|| echo ...`), and documented with its undo command in the device
file. Disabling or uninstalling system packages stays in the docs only and never
goes into a script.

## Maintainer review

About five minutes. Run these on the pull request branch:

```
git diff --name-only origin/main... | grep -vE '^(docs/devices/|scripts/vendor/)' && echo "touches other files: review normally"
for f in $(git diff --name-only origin/main... -- 'docs/devices/*.md'); do for h in Device Webcam 'Compatibility probe' Result 'What was tested' 'Extra setup' Notes 'Reported by'; do grep -q "^## $h" "$f" || echo "$f missing $h"; done; done
git diff origin/main... | grep -nE '^\+.*(([0-9]{1,3}\.){3}[0-9]{1,3}|pass(word)?[=:])' && echo "possible private data"
git diff origin/main... -- scripts/vendor | grep -E '^\+' | grep -vE '^\+\+\+|^\+\s*(#|"\$\{ADB\[@\]\}" shell (appops|cmd|settings put) )|^\+\s*$' && echo "vendor script needs a careful read"
```

No output means the pull request is a pure, well-formed device addition. Read the
file, then merge.
