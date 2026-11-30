# Device report template

Copy this file to `<vendor>-<model>.md` (lowercase, dashes) and fill it in.

## Device

- Vendor:
- Model:
- Android version (`getprop ro.build.version.release`):
- `ro.product.manufacturer`:

## Webcam

- Model:
- Notes:

## Compatibility probe

Output of `adb shell pm list features | grep -E 'camera.external|usb.host'`:

```
```

## Result

One of: works, partial, does not work.

## What was tested

- [ ] Snapshot
- [ ] Stream
- [ ] Sizes tested:
- [ ] Autostart after reboot
- [ ] Survives the vendor killer
- [ ] USB unplug/replug
- [ ] Camera held by another app

## Extra setup

Vendor commands, each with its undo command.

## Notes

## Reported by

GitHub handle and date.
