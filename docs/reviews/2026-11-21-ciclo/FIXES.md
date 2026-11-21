# Fixes — uvc-tv-cam — 2026-11-21

Branch `review/2026-11-21`. Baseline `scripts/build.sh` on `main`: BUILD SUCCESSFUL. A9 and A10 (decision items) were not executed. Nothing was run against the TV; every "on the TV" check is pending.

Env for the TV commands: `cd ~/dev/uvc-tv-cam; set -a; . ./.env; set +a; TV=192.168.18.151` (the `scripts/install.sh` step must come first, with the APK built from this branch).

| item | status | commit |
|---|---|---|
| F1 | done | db49362 |
| F2 | done | 97d4a07 |
| F3 | done | b6a72e6 |
| F4 | done | eb9ac88 |
| F5 | done | 7b36b9e |
| F6 | done | 29e69c2 |
| F7 | done | da5d99e |

All plan line references matched the code; no deviations. F2 and F3 were applied in that order.

## F1 — MJPEG pacing (db49362)
- Verified: `scripts/build.sh` -> BUILD SUCCESSFUL.
- pendente — exige a TV (usuário): `curl -s -u "$TVCAM_USER:$TVCAM_PASS" --max-time 20 http://192.168.18.151:8080/stream.mjpg | grep -ac 'Content-Type: image/jpeg'` (expected >= 180 at fps = 10).

## F2 — server start failure retries (97d4a07)
- Verified: `scripts/build.sh` -> BUILD SUCCESSFUL.
- pendente — exige a TV (usuário), to be done on a build of commit 97d4a07 (before F3 is installed):
  ```
  adb -s 192.168.18.151:5555 shell am broadcast -n dev.icaromol.uvctvcam/.ConfigReceiver -a dev.icaromol.uvctvcam.CONFIG --ei port 70000
  adb -s 192.168.18.151:5555 shell am force-stop dev.icaromol.uvctvcam
  adb -s 192.168.18.151:5555 shell am start -n dev.icaromol.uvctvcam/.MainActivity
  adb -s 192.168.18.151:5555 shell pidof dev.icaromol.uvctvcam   # same pid for 15 s
  adb -s 192.168.18.151:5555 logcat -d -s uvc-service            # "server start failed: ... port out of range" every 5 s
  ```
  Restore: same broadcast with `--ei port 8080`, `force-stop`, `am start`, then `curl -u "$TVCAM_USER:$TVCAM_PASS" http://192.168.18.151:8080/status` must return 200. (With the final branch build, F3 already rejects the bad port, so this check only works at 97d4a07.)

## F3 — ConfigReceiver port validation (b6a72e6)
- Verified: `scripts/build.sh` -> BUILD SUCCESSFUL.
- pendente — exige a TV (usuário):
  ```
  adb -s 192.168.18.151:5555 shell am broadcast -n dev.icaromol.uvctvcam/.ConfigReceiver -a dev.icaromol.uvctvcam.CONFIG --ei port 70000
  adb -s 192.168.18.151:5555 logcat -d -s uvc-config            # "ignoring invalid port 70000"
  adb -s 192.168.18.151:5555 shell am force-stop dev.icaromol.uvctvcam
  adb -s 192.168.18.151:5555 shell am start -n dev.icaromol.uvctvcam/.MainActivity
  curl -u "$TVCAM_USER:$TVCAM_PASS" http://192.168.18.151:8080/status   # still 200 on 8080
  ```

## F4 — /enabled requires a JSON boolean (eb9ac88)
- Verified: `scripts/build.sh` -> BUILD SUCCESSFUL.
- pendente — exige a TV (usuário):
  ```
  curl -s -o /dev/null -w '%{http_code}\n' -u "$TVCAM_USER:$TVCAM_PASS" -X POST -d '{"enabled": 1}' http://192.168.18.151:8080/enabled      # 400, /status still "enabled": true
  curl -s -o /dev/null -w '%{http_code}\n' -u "$TVCAM_USER:$TVCAM_PASS" -X POST -d '{"enabled": true}' http://192.168.18.151:8080/enabled   # 200
  ```

## F5 — streamSize scoped to the session (7b36b9e)
- Verified: `scripts/build.sh` -> BUILD SUCCESSFUL.
- pendente — exige a TV (usuário): with a stream open (`curl -u "$TVCAM_USER:$TVCAM_PASS" -o /dev/null http://192.168.18.151:8080/stream.mjpg` in another terminal), `curl -s -u "$TVCAM_USER:$TVCAM_PASS" http://192.168.18.151:8080/status` shows `"size": "1280x720"`; 15 s after the last client closes it shows `"camera_open": false` and `"size": null`.

## F6 — docs (29e69c2)
- `grep -nE '\]\((HANDOFF-TV|packages/|automations/|cameras/)' docs/PLAN.md` -> no output.
- `grep -n 'on|off\|3rd frame\|ByteArray' docs/PLAN.md` -> no output.
- `ls ~/dev/home-server/docs/home-assistant/{HANDOFF-TV.md,packages/cameras.yaml,packages/tv_camera.yaml,automations/cameras/local.yaml,cameras/README.md}` -> all 5 files listed.
- No TV check.

## F7 — Dockerfile without standalone Gradle (da5d99e)
- `scripts/build.sh` -> BUILD SUCCESSFUL (image rebuilt).
- `docker run --rm uvc-tv-cam-build sh -c 'command -v gradle || echo absent'` -> `absent`.
- No TV check.

## Not executed (need a decision)
- A9 (`pss_mb` vs private dirty in `/status`) and A10 (duplicated size/fps validation, first test dependency).
