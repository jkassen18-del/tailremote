# TailRemote

A premium Android remote for Fire TV / Android TV devices over ADB TCP (often routed through Tailscale), plus a Windows PC hub.

## Features

- **Remote:** tactile D-pad, touchpad navigation, back/home/menu, media, volume, power and text input.
- **Cast:** send compatible HTTP(S) media streams to Chromecast and Android TV devices with Google Cast built in.
- **Apps:** list, open, stop, clear data and uninstall TV apps.
- **Install:** install an APK from the phone or a download URL; send files to the TV's Download folder.
- **Shell:** run ADB shell commands.
- **Screen:** capture or view the TV screen and tap the image to send a tap.
- **PC:** trackpad, keyboard, live screen, media/volume, power controls, PowerShell and file transfer through `pc-hub/`.

## Casting compatibility

The Cast tab uses Google's Cast sender framework and the default media receiver. The receiver fetches the supplied HTTP(S) media URL directly, so the TV must be able to reach it. This supports Chromecast and Android TV devices with Google Cast built in. It is not universal screen mirroring and does not make Fire TV devices Cast-compatible unless they have a compatible receiver installed.

## TV setup

1. On the TV stick, enable ADB / Network debugging in Developer options.
2. Run Tailscale on the TV and phone if connecting over your tailnet.
3. In TailRemote, add the TV's Tailscale IP or MagicDNS name and ADB port (usually 5555).
4. Accept the first "Allow debugging?" prompt on the TV and enable "Always allow".

## Windows PC hub

See [pc-hub/README.md](pc-hub/README.md). Run `pc-hub/install.ps1` on the PC, then enter the hub URL and token in the PC tab.

## Build and validation

Requirements: Java 17, Android SDK 35 and Gradle 8.11.1.

```bash
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
gradle :app:lintDebug
```

GitHub Actions runs build, unit tests and Android lint for pull requests and pushes to `main`. Release publication remains in [build.yml](.github/workflows/build.yml).

## APK analysis

Use the manual [APK Intelligence workflow](.github/workflows/apk-analysis.yml) to statically inspect APK, XAPK and APKS packages. See [the usage and safety guide](docs/apk-analysis.md). Never execute untrusted packages or commit third-party APKs/decompiled output.

## Repository workflow

Read [AGENTS.md](AGENTS.md), [PROJECT.md](PROJECT.md), [SKILLS.md](SKILLS.md) and [CLAUDE.md](CLAUDE.md) before contributing. Work on a feature branch, use pull requests, and obtain independent review.

## Security note

The existing Android signing keystore and release signing configuration require a controlled migration to GitHub Actions secrets. Do not rotate or remove the signing key until installed-app upgrade continuity has been verified.
