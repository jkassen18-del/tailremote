# TailRemote

Android app that controls a Fire Stick / Android TV stick over Tailscale using ADB (no PC needed).

- Remote: power on/sleep, D-pad, back/home/menu, media, volume, type text
- Apps: list, open, stop, clear data, uninstall
- Install: APK from the phone or a download link; send any file to the stick's Download folder
- Shell: run any adb shell command
- Screen: screenshot / live view, tap the picture to tap on the TV

## Stick setup (once)
1. Settings → Developer options → turn on ADB / USB debugging (and Network debugging if listed).
2. Tailscale running on the stick and the phone.
3. In TailRemote add the stick's Tailscale IP (100.x.y.z), port 5555.
4. Accept "Allow debugging?" on the TV the first time (tick Always allow).

Built by GitHub Actions (`.github/workflows/build.yml`) — grab the APK from the run's artifacts.
