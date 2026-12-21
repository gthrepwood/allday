# TodoApp

A Material You 3 todo list for Android (Kotlin + Jetpack Compose).

## Features
- Add, complete (with strikethrough text), and delete todos (swipe).
- Instantly save locally to a Room database (restored after restart).
- WebSocket synchronization (OkHttp) with the host specified in Settings.
- Settings from a QR code: camera + QR scanning, configure `wsUrl`, `loginName`, and `password`.
- Save / restore JSON files using the Storage Access Framework.
- Dynamic colors (Android 12+), light/dark/system theme.
- Undo delete: snackbar appears with count, auto-commits after 4 seconds.
- Connection error dialog: click red dot to see WebSocket error details.
- **Rich todo editing**: Notes, emoji, and color picker (tap "More" in add/edit dialog).
- **Flexible sorting**: Sort by name, date added, emoji, or color.
- **Share and clipboard safeguards**: External short text creates a task; long text becomes a dated `item (MM/dd/yyyy)` task with the content in notes. Empty notes are never copied, and non-text shares show an error.
- **Categories**: Predefined item lists selectable when adding new todos.
- **Long-press to edit**, swipe right to cancel editing.
- **Hidden completed counter**: When "Show completed" is off, shows "(N. completed task)" below the list.
- **Clickable links**: URLs and email addresses in todo text are clickable.

## QR Code Format
The `Read Settings QR (camera)` menu item processes the QR content scanned from the camera image
(`TodoViewModel.applyQr`). The expected format is a JSON object:

```json
{ "wsUrl": "ws://192.168.1.10:8080", "loginName": "myapp", "password": "my-secret-password" }
```

- `wsUrl` (text) → WebSocket URL.
- `loginName` (text, optional) → login name.
- `password` (text, optional) → password.

If the scanned content is not valid JSON, the entire text is set as `wsUrl`, while the
login information remains unchanged.

When connecting (`WebSocketClient.connect`), whitespace characters are removed, and
`http://` is normalized to `ws://` and `https://` to `wss://`. The barrier token is
obtained through the `/login` endpoint (`loginName` + `password`) and is sent in the
`getDatastoreWS?token=<AccesToken>` query parameter or in the
`Authorization: Bearer <token>` header.

## Build
```bash
./gradlew :app:assembleDebug --console=plain
```
APK: `app/build/outputs/apk/debug/app-debug.apk`

## Build release
```bash
./gradlew :app:bumpMinor --console=plain && ./gradlew :app:assembleRelease --console=plain
```
APK: `app/build/outputs/apk/release/allday-release-1.20.apk`

## Run debug
```bash
./start.sh
```

## Debug crashes with logcat
```bash
adb logcat | grep -iE "FATAL|Exception|AndroidRuntime|TodoListScreen|TodoViewModel|ApiWS"
```

## Useful Tools
- [Android Asset Studio](https://romannurik.github.io/AndroidAssetStudio) — Generate adaptive icons, notifications, and other assets from source images. Used for the app icon.

[![Build and publish Android release](https://github.com/gthrepwood/allday/actions/workflows/release.yml/badge.svg)](https://github.com/gthrepwood/allday/actions/workflows/release.yml)
