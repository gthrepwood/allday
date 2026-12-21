# Allday Android — Feature Reference

Do not break any of the following features when changing code. Build + unit tests must pass: `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest`.

## Todo list (`TodoListScreen`)

- **Add todo**: FAB opens `AddRow` dialog; tap "Save" to create.
- **Complete todo**: Short tap anywhere on a row (checkbox or text) toggles `done` → text gets strikethrough + `onSurfaceVariant` color; persisted locally + synced to server.
- **Edit todo**: **Long-press** anywhere on a row opens `EditTodoScreen` (full-screen, route `"edit/{todoId}"`). No swipe-to-edit.
- **Delete todo**: Not exposed on row directly; use `RemoveCompletedDialog` from tasklist screen or pending deletion flow.
- **Copy text**: **Double-tap** row text copies todo text to clipboard.
- **Sort order**: The list can be sorted by name, date added, emoji, or color from the list menu or Settings.
- **Copy notes**: The Edit screen trims notes before copying; whitespace-only notes show an empty-note message and are not copied.
- **External sharing**: Short shared text becomes a task. Long shared text is stored in the note field and creates an `item (MM/dd/yyyy)` task title. Non-text shares show an informative error dialog.
- **Pending deletion**: Deleted items fade to 50% alpha for 4s with an "Undo" snackbar; auto-commits after timeout.

## Completed items visibility

- **Show/hide completed**: Controlled by `settings.showCompleted` (default `true`). When `false`, done items are filtered out of the list.
- **Hidden completed counter**: At the bottom of the list, a clickable text shows:
  - `"Hide completed tasks"` when `showCompleted = true` and completed items exist.
  - `"(N. completed task)"` when `showCompleted = false` and completed items exist.
  - Clicking toggles `showCompleted` immediately via `viewModel.updateSettings { it.copy(showCompleted = !it.showCompleted) }`.
- **Done items are fully visible**: done color = `onSurface` (full contrast), not faded `onSurfaceVariant`.

## Connection status

- **Connection dot** (`ConnectionDot`): green/red dot in the top-right app bar; click red dot when disconnected to see error details.
- **Bottom connection status bar**: Always visible at the bottom of the list when `connectionStatus != null`. Shows:
  - `"connecting... X.Xs / 15s (IPv4/IPv6)"` while connecting (updates every 500ms).
  - `"Connected! (host, IPv4)"` / `"connected (IPv4)"` on success (clears after 20s).
  - `"retry N: <error>"` on retrying.
  - `"connection failed after 5 retries"` on exhaustion.
  - `"connecting timed out (15s)"` on timeout.
- Collected from `TodoViewModel.connectionStatus`, `connectedHost`, `connectedIpVersion`.
- Layout: `PullToRefreshBox` is wrapped in `Column(Modifier.weight(1f))` so the bottom status bar is never pushed off-screen.

## Swipe behavior (removed)

- **No swipe gestures** on todo rows. Right/left swipe indicators (Done/Edit boxes) removed. Drag gesture detection removed.
- Row content is static; only tap/long-press/double-tap gestures are handled.

## Add / Edit row dialog (`AddRow`)

- **Used for**: Adding new todos (via FAB).
- **Fields**: text (required), notes, emoji, color.
- **"More" / "Edit Item" button**: Shows "More" when adding, "Edit Item" when editing. Expands `MoreOptions` (notes, emoji, color picker).
- **Color picker**: 10 color chips (black, purple, blue, green, pink, orange, teal, indigo, red, plus default).
- **Category dropdown**: Predefined category chips selectable when adding new todos.
- **Cancel**: Reverts to empty state.

## Dedicated Edit Screen (`EditTodoScreen`)

- **Route**: `"edit/{todoId}"` — full-screen navigation destination (replaces inline edit dialog).
- **Triggered by**: Long-press on any todo row, or search result tap.
- **Layout**:
  - **Top**: Text field (single line, editable, keyboard focus on open).
  - **Below in one line**: Emoji label + emoji dropdown, Color label + color dropdown.
  - **Bottom**: Large notes text area (fills remaining vertical space, min 200dp, scrollable).
- **Actions**: Save button in top app bar applies changes via `viewModel.edit()` and pops back stack. Back arrow / cancel pops back stack without saving.
- **Navigation callback**: `TodoListScreen.onEditNavigate(todoId)` → `navController.navigate("edit/$todoId")`.

## Settings page (`SettingsScreen`)

- **Login section**: WS URL, login name, password (hidden when Google ID token present), Google sign-in / logout buttons, error display.
- **Order section**: Sort chips — Name / Added At / Emoji / Color.
- **Appearance section**: Theme dropdown — System / Light / Dark (replaced chip row); Color theme chips (8 colors with emoji + selected border) remain.
- **Language section**: Inline row `{bold Select language}: {dropdown}`. Dropdown opens anchored to the clicked field. Options: Device Default, English, Hungarian, Chinese, French, German, Vietnamese.
  - **Immediate switch**: Selecting a language calls `activity.applyLocale(locale)` → `recreate()` so the UI switches language instantly (no Save required).
  - Separate `languageExpanded` state — opening language dropdown does not open category dropdown.
- **Categories section**: Inline row `{bold Categories}: {dropdown}`. Dropdown opens anchored to the clicked field. Lists predefined category names + "None".
  - Separate `categoryExpanded` state — independent from language dropdown.
- **Actions section**: QR scan, show QR, save JSON, restore JSON.
- **Save / Cancel**: Top bar buttons — Cancel reverts all fields; Save persists via `viewModel.updateSettings` and shows "Settings saved" dialog, then pops back.

## Navigation (`TodoApp`)

- Routes: `list` (main todo list), `settings`, `tasklist` (shared list management), `authorize`, `about`.
- `ModalNavigationDrawer` with drawer: Task List, Search, About, Settings.
- Search dialog: search todos; tapping a done item when `showCompleted=false` auto-enables completed view.

## Localization

- Supported locales: `DEVICE_DEFAULT`, `EN`, `HU`, `ZH`, `FR`, `DE`.
- String resources in `app/src/main/res/values/strings.xml` (+ `values-hu`, `values-zh`).
- `MainActivity.applyLocale(mode)` reconfigures resources + `recreate()`.
- `TodoViewModel` collects `settings.locale` changes and reloads categories for the new language.

## Sync / WebSocket

- WebSocket URL normalized (`http://`→`ws://`, `https://`→`wss://`), connects to `/getdatastorews?token=<barrierToken>`.
- Barrier token from `/login` (username/password or Google ID token).
- Auto-reconnect on app foreground via `ProcessLifecycleOwner`.
- Auto-connect when authorization becomes available.
- Two-way sync: pull → push local-only → merge → prune; pending deletions with undo.
- IPv4-preferred DNS resolution in `WebSocketClient`.

## QR / Import-Export

- **QR scan**: Scan settings QR → `{"wsUrl","loginName","password"}`; invalid JSON → whole text becomes `wsUrl`.
- **Show QR**: Displays current settings as QR.
- **Save/Restore JSON**: Storage Access Framework for settings backup/restore.

## Tech stack

- Gradle 8.x, Kotlin 2.1.10, Compose 1.7.5, Material3 1.3.1, Room 2.7.2 (KSP), OkHttp 4.12.0
- compileSdk 36, minSdk 26, targetSdk 34, Java 17
- Single Activity + Navigation Compose
