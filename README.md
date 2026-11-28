# TodoApp

A Material You 3 todo list for Android (Kotlin + Jetpack Compose).

## Features
- Add, complete (with strikethrough text), and delete todos (swipe).
- Instantly save locally to a Room database (restored after restart).
- WebSocket synchronization (OkHttp) with the host specified in Settings.
- Settings from a QR code: camera + QR scanning, configure `wsUrl`, `loginName`, and `password`.
- Save / restore JSON files using the Storage Access Framework.
- Dynamic colors (Android 12+), light/dark/system theme.

## QR Code Format
The `Settings from QR` menu item processes the QR content scanned from the camera image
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
./build.sh              # or: ./gradlew :app:assembleDebug
```
APK: `app/build/outputs/apk/debug/app-debug.apk`


## Build release
```bash
./gradlew :app:bumpMinor --console=plain && ./gradlew :app:assembleRelease --console=plain
```
APK: `app/build/outputs/apk/release/allday-release-1.10.apk`

# Compile and run in debug

```sh
for device in $(/home/crown/android-sdk/platform-tools/adb devices | awk '/^emulator-[0-9]+[[:space:]]+device$/{print $1}'); do if [ \"$(/home/crown/android-sdk/platform-tools/adb -s \"$device\" emu avd name | head -n 1 | tr -d '\\r')\" = \"todo_emulator\" ]; then echo \"INFO | Successfully reusing todo_emulator on $device\"; exit 0; fi; done; exec /home/crown/android-sdk/emulator/emulator -avd todo_emulator -no-snapshot -no-boot-anim -no-audio -gpu swiftshader_indirect

./gradlew :app:assembleDebug && \
adb install -r app/build/outputs/apk/debug/app-debug.apk && \
adb shell am start -n com.gthrepwood.allday/.MainActivity
```

## Debug crashes with logcat
```bash
adb logcat | grep -iE "FATAL|Exception|AndroidRuntime|TodoListScreen|TodoViewModel"
```