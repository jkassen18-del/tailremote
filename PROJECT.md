# TailRemote project guide

## Product
TailRemote is an Android remote for Fire TV / Android TV devices over ADB TCP (often routed through Tailscale), with a separate Windows PC hub.

## Architecture
- Android client: Kotlin, Jetpack Compose, Material 3.
- TV transport: `dadb` library, one ADB connection per saved device.
- TV capabilities: D-pad/key events, text input, app management, APK/file transfer, shell, screenshots and tap-on-screen.
- PC capability: Python hub and web UI under `pc-hub/`, embedded in the Android app's WebView.
- Build: Gradle Kotlin DSL, Android Gradle Plugin 8.7.3, Kotlin 2.0.21, Java 17.

## Design direction
A TailRemote-specific Vercel × Nike blend:
- Deep near-black canvas, clean white hierarchy and fine neutral borders.
- Volt accent (#D7FF00) used sparingly for active and primary actions.
- Dense but breathable control layout, clear hit areas and tactile pressed/haptic feedback.
- Avoid decorative motion, gradients and unnecessary cards. The remote controls are the primary interface.

## Performance principles
- Input queues must be bounded.
- Coalesce bursts of navigation key events where ordering is preserved.
- Keep ADB work off the main thread.
- Do not run repeated shell calls to read state when a single operation can do the job.
- Use profiling/latency measurements to validate changes.

## Casting
Google Cast sender support is distinct from ADB remote control. The initial sender supports compatible HTTP(S) media URLs through the default media receiver on Chromecast and Android TV with Google Cast built in. The TV must be able to reach the URL. This is not universal screen mirroring and does not make Fire TV universally Cast-compatible. Evaluate DLNA/other receiver protocols as separate future work.

## Security / release
The Android signing keystore is currently tracked and release signing configuration is embedded in Gradle. Treat this as a known security debt. Do not remove or rotate it until a secure Actions-secret migration is prepared and tested against installed-app upgrade compatibility.
