# TailRemote

Control your Windows PC and your Fire Stick / Mi TV Stick / TV box from your iPhone over Tailscale.

```
iPhone (Safari, Tailscale on) ──HTTPS──▶ PC hub (this app) ──▶ mouse, keyboard, screen, files, commands
                                                 └──adb over Tailscale──▶ Fire Stick / Mi TV Stick / TV box
```

The iPhone can't talk ADB or move a Windows mouse by itself, so a small hub runs on the PC and the phone uses it as a web app. It needs no App Store install and no developer account.

## Setup (PC, about 5 minutes)

1. Unzip anywhere, e.g. `C:\TailRemote`.
2. In the Tailscale admin console, open **DNS** and turn on **MagicDNS** and **HTTPS Certificates** (https://login.tailscale.com/admin/dns).
3. Right-click `install.ps1` and choose **Run with PowerShell**. It:
   - installs Python if needed, plus the packages
   - downloads Google's `adb` (platform-tools)
   - adds the hub to Startup so it runs hidden every time you sign in
   - publishes it on your tailnet with `tailscale serve`, so only your tailnet can reach it over HTTPS
   - prints your **URL** and **access token**

## Setup (iPhone)

1. Turn Tailscale on.
2. In Safari, open the one-tap link that the installer printed (`https://<pc>.<tailnet>.ts.net/?token=…`).
3. Tap **Share**, then **Add to Home Screen**. It now opens full-screen like an app.

## Setup (each TV stick, one time)

- **Fire Stick:** Settings → My Fire TV → About, then tap the device name 7 times. Next, Developer options → **ADB debugging ON**.
- **Mi TV Stick / Android TV:** Settings → Device Preferences → About, then tap **Build** 7 times. Next, Developer options → **USB debugging ON** (and **Network debugging** if it's listed).
  If it still refuses to connect, plug it into the PC with USB once and run `hub\platform-tools\adb tcpip 5555`.
- In the app, go to **Devices** and tap **Use as TV**. The first time, the TV shows an "Allow USB debugging?" prompt. Tick **Always allow** and press OK. You'll need someone at the TV (e.g. Logan) to do this once.

## What's in the app

| Tab | Does |
|---|---|
| Devices | Lists every device in your tailnet (online/offline). Choose the PC or pick a TV. |
| Trackpad | One finger moves the mouse, tap clicks, two-finger tap right-clicks, two fingers scroll. Hold/drag lets you drag. Live keyboard, shortcut keys, media and volume, lock/sleep/restart/shutdown. |
| Screen | A live view of the PC screen. Tap a spot to click it there; hold to right-click. |
| TV | D-pad remote, back/home/play, volume, type text, open/stop/uninstall apps, **install or update an APK** (from your phone's Files app or from a link such as a GitHub Actions release), TV screenshot, adb shell. |
| Tools | Run PowerShell/cmd commands (save your own shortcuts in `hub\config.json`), browse/download/upload PC files. |

## Notes

- **Security:** the hub listens only on `127.0.0.1`. Tailscale Serve is the only way in, and every request also needs your token. Treat the token like a password: it can run commands on your PC. To change it, delete the `token` line in `hub\config.json` and restart.
- **The hub must run in your signed-in desktop session**, not as a Windows service. Otherwise it can't move the mouse or see the screen. The Startup shortcut does this for you. Windows blocks remote input on the lock screen and on UAC prompts.
- **Sleep/Shut down** takes the hub offline until the PC is turned back on.
- **Troubleshooting:** run `start-debug.bat` to see errors in a window, and check `tailscale serve status`.
- **No HTTPS certs?** Set `"host": "0.0.0.0"` in `hub\config.json`, allow port 8765 in Windows Firewall, and open `http://<pc-tailscale-ip>:8765`. This works, but it's plain HTTP inside the tailnet.
