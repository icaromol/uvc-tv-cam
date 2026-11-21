# Device notes — Sala TV

| Item | Value |
|---|---|
| TV | TCL "Smart TV Pro" (SEMP TCL 55C725), Google TV, Android 11 (SDK 30), `armeabi-v7a` |
| Fingerprint | `TCL/G03_4K_GB/BeyondTV4:11/RP1A.200622.001/AR09` |
| RAM | 2 GB total, ~440 MB available |
| ADB | `adb connect 192.168.18.151:5555` (network debugging on; the TV asks to authorize each new adb key) |
| Camera | Camera2 sees one external camera, id `100`, hardware level `EXTERNAL` (USB "FHD Camera"; its mic is unused) |
| Formats | JPEG (format 33) at 320x240, 640x480, 1024x576, 1280x720, 1600x896, 1920x1080, about 30 fps |
| Camera node | `/dev/video0` is `system:camera 0660`; the ADB shell is not in group `camera`, no root |

## TCL process killers

- `com.tcl.guard` (log tag `TGuardMemoryManagerKillHandler`) was set to `disabled-user` on 2026-11-21 but its process (pid ~1021) was still alive.
  - Undo: `adb shell pm enable com.tcl.guard`
- `TclAppBoot` refuses service restarts (`default_borbid`).
  - The `APP_AUTO_START` appop must be `allow`: `adb shell appops set <pkg> APP_AUTO_START allow`
- `callee_does't_have_OP_AUTO_START_permission` in logcat means the appop above is not `allow`.

## Must survive

QuickBars (`dev.trooped.tvquickbars`) delivers every silent TV notice from Home Assistant. Rule: the TV never talks over a video, so this app produces no audio.
