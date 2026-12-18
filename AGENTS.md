# allday_android — TodoApp (Android client)

Kotlin + Jetpack Compose todo client. Single Activity (`MainActivity`) + Navigation Compose. Its own git repo — commit/push/branch here, not at the parent `/home/crown/dev/allday`.

## Build & run

- Debug APK: `./gradlew :app:assembleDebug --console=plain` → `app/build/outputs/apk/debug/app-debug.apk`
- Build + install + launch: `./start.sh` (needs `adb`, a device/emulator, and `sdk.dir` in `local.properties`)
- Release: `./gradlew :app:bumpMinor --console=plain && ./gradlew :app:assembleRelease --console=plain` → `app/build/outputs/apk/release/allday-release-<version>.apk`
- Crash logcat: `adb logcat | grep -iE "FATAL|Exception|AndroidRuntime|TodoViewModel|ApiWS"`

## Local config (gitignored — do not commit)

- `local.properties` — must contain `sdk.dir=/home/crown/android-sdk`
- `keystore.properties` + `secrets/release.jks` — required for release signing; both gitignored
- `secrets/` — gitignored

## Tests

- Unit tests: `app/src/test/java/com/gthrepwood/allday/TodoUiStateTest.kt`
- Android instrumented tests: `app/src/androidTest/java/com/gthrepwood/allday/` (TodoViewModelTest, JsonTest, ApiEventTest, TodoDaoTest, SettingsRepositoryTest, JsonCategoryTest)
- Run via Gradle (standard `:app:testDebugUnitTest` / `:app:connectedAndroidTest` tasks). No CI config at this level.

## Tooling

- Gradle 8.x, Kotlin 2.1.10, Compose 1.7.5, Material3 1.3.1, Room 2.7.2 (KSP), OkHttp 4.12.0
- compileSdk 36, minSdk 26, targetSdk 34, Java 17
- No ktlint/detekt configured. Lint disabled for release builds (`checkReleaseBuilds = false`, `abortOnError = false`).
- `buildConfig = true` enabled.

## Architecture (entrypoints & flow)

- `MainActivity.kt` — single Activity, handles shared-text intents, locale config, hosts Compose content
- `ui/TodoApp.kt` — Navigation Compose host (`list`, `settings`, `tasklist`, `authorize`, `about`) + drawer
- `TodoViewModel.kt` — AndroidViewModel, single source of truth (`state: StateFlow<TodoUiState>`), owns `AuthManager` + `SyncManager` + `WebSocketClient`
- `AuthManager.kt` — login (username/password or Google ID token), barrier token, `/settings` (web URL + googleClientId), authorize/revoke users
- `SyncManager.kt` — two-way sync: pull → push local-only → merge → prune; pending deletions with 4s undo; applies WebSocket `ApiEvent`s
- `ApiCollectionClient.kt` — HTTP datastore client (`/login`, `/addkey`, `/delete`, `/getdatastore`, `/getDatastoreWS?token=`, `/authorize`, `/rename`, `/users`, `/keysindatastore`, `/datastore/access`, `/settings`, `/getdefaults`)
- `TodoRepository.kt` — Room DAO boundary (`todos` table, datastore = "todo")
- `SettingsRepository.kt` — SharedPreferences + durable JSON file mirror; `SEED_VERSION = 14` (bumping overwrites ALL settings from `assets/settings.json`)

## Key behaviors

- Datastore key is `"todo"`; shared lists use `"owner/key"` prefix in `settings.list`
- WebSocket URL: `wsUrl` normalized (`http://`→`ws://`, `https://`→`wss://`), connects to `/getdatastorews?token=<barrierToken>`
- Reconnects on app foreground via `ProcessLifecycleOwner` (see `.kilo/plans/1795953499710-auto-reconnect-on-foreground.md`)
- Settings seed defaults come from `app/src/main/assets/settings.json` (wsUrl `ws://192.168.100.135:8080`, includes `googleClientId`)
- QR code settings format: `{"wsUrl":..., "loginName":..., "password":...}`; invalid JSON → whole text becomes `wsUrl`

## Kilo config

- `.kilo/agent-manager.json` — sessions/worktrees state
- `.kilo/plans/` — e.g. auto-reconnect-on-foreground plan
- `.kilo/skills/api_collection/` — API collection skill
