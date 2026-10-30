# TailRemote

Android app that controls your Fire Stick / Android TV sticks over Tailscale using ADB (no PC needed for the TV), plus your Windows PC through the small hub in `pc-hub/`.

- Remote: power on/sleep, D-pad, back/home/menu, media, volume, type text
- Apps: list, open, stop, clear data, uninstall
- Install: APK from the phone or a download link; send any file to the stick's Download folder
- Shell: run any adb shell command
- Screen: screenshot / live view, tap the picture to tap on the TV
- PC: trackpad, keyboard, live screen (tap to click), media/volume, lock/sleep/restart/shutdown, PowerShell commands, PC files. Needs the hub: run `pc-hub/install.ps1` on the PC, then enter the address + token it prints in the PC tab. The same hub works from an iPhone in Safari (see `pc-hub/README.md`).

## Stick setup (once)
1. Settings → Developer options → turn on ADB / USB debugging (and Network debugging if listed).
2. Tailscale running on the stick and the phone.
3. In TailRemote add the stick's Tailscale IP (100.x.y.z), port 5555.
4. Accept "Allow debugging?" on the TV the first time (tick Always allow).

Built by GitHub Actions (`.github/workflows/build.yml`) — grab the APK from the run's artifacts.
