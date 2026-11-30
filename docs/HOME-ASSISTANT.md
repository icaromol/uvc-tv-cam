# Home Assistant

This guide uses core integrations only: MJPEG IP Camera, `rest_command`, the REST
integration and the template integration. No HACS.

## Add the camera

1. In Home Assistant, open Settings → Devices & services → Add integration →
   MJPEG IP Camera.
2. Fill in:
   - MJPEG URL: `http://<tv-ip>:8080/stream.mjpg`
   - Still image URL: `http://<tv-ip>:8080/snapshot.jpg`
   - Username: `<user>`
   - Password: `<password>`
   - Leave "Verify SSL" off.
3. The camera entity appears. It opens the camera on demand and closes it 10 s
   after the last viewer.

## Optional on/off switch

Copy `docs/home-assistant/uvc_tv_cam.yaml` into your Home Assistant config, enable
`packages:` in `configuration.yaml`, and add `uvc_tv_cam_user` and
`uvc_tv_cam_pass` to `secrets.yaml`.

```yaml
# configuration.yaml
homeassistant:
  packages: !include_dir_named packages
```

```yaml
# secrets.yaml
uvc_tv_cam_user: "<user>"
uvc_tv_cam_pass: "<password>"
```

Replace `TV_IP` in the package with the TV address. The package posts to
`/enabled` and polls `/status` every 30 s.

## Quirk: disabled camera

While the camera is disabled, Home Assistant's camera proxy returns HTTP `200`
with the body `disabled` instead of an image. It does not check the status code
of the still image. Use the switch state in dashboards instead of relying on the
image.

## Bandwidth

About 1.4 MB/s per client at 720p, measured on the tested TV. The camera runs only
while a client is connected.
