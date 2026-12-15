# TailRemote engineering playbook

## Android build
- Java: 17
- Gradle: 8.11.1 (the current workflow provisions this version)
- Android Gradle Plugin: 8.7.3
- Compile / target SDK: 35
- Minimum SDK: 26

## Required validation
Run before opening a PR:
```bash
gradle :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --no-daemon --stacktrace
```
GitHub Actions runs the same validation on pull requests. Record the exact workflow URL and result.

## UI
- Use Compose Material 3 and the TailRemote token direction in `PROJECT.md`.
- Keep controls accessible, with clear labels and sufficiently large touch targets.
- Prefer stable state, `remember` and lazy layouts where appropriate.
- Test D-pad and touchpad gestures on a physical Android phone and an actual TV receiver.

## ADB / performance
- Keep socket and shell work off the main thread.
- Keep input queues bounded and protect control commands from starvation.
- Preserve ordering for key sequences and do not batch unrelated shell operations.
- Measure end-to-end key press latency on a real TV before and after optimization.

## Casting
- Test discovery and playback with a Chromecast or Android TV device that has Google Cast built in.
- Confirm media URLs are reachable from the TV itself.
- Report unsupported receiver protocols explicitly; do not imply Fire TV or screen mirroring support where it is not implemented.

## Security
- Never include keystore material or credentials in logs, PRs or docs.
- Keep signing migration separate from UI work so upgrade compatibility can be verified.
- Review Android manifest permissions and network access after dependency changes.
