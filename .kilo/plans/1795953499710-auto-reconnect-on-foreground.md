# Plan: Auto-reconnect WebSocket on App Foreground

## Problem
When the app is restored from background (user switches back to the app), the WebSocket connection may have been closed by the OS or server. The app needs to automatically reconnect.

## Current Architecture
- `TodoViewModel` (AndroidViewModel) owns `WebSocketClient`
- WebSocket connection established in `init` block when settings change (line 144)
- `WebSocketClient` has `connect(url)` and `disconnect()` methods
- Connection state exposed via `ws.connected: StateFlow<Boolean>`

## Solution
Add lifecycle-aware reconnection using `ProcessLifecycleOwner` from `androidx.lifecycle:lifecycle-process`.

## Implementation Steps

### 1. Add Dependency
Add to `app/build.gradle.kts`:
```kotlin
implementation("androidx.lifecycle:lifecycle-process:2.8.7")
```

### 2. Modify TodoViewModel
- Add `ProcessLifecycleOwner` observer in `init` block
- On `ON_START` (app foreground): call `reconnectIfNeeded()`
- On `ON_STOP` (app background): optional - could disconnect to save resources, but keep for now

### 3. Add reconnectIfNeeded() Method
```kotlin
private fun reconnectIfNeeded() {
    val settings = settingsRepo.settings.value
    val token = barrierToken.value
    if (settings.wsUrl.isNotBlank() && token.isNotBlank() && !ws.connected.value) {
        apiCollectionWsUrl(settings.wsUrl, token)?.let { ws.connect(it) }
    }
}
```

### 4. Register Lifecycle Observer
```kotlin
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner

// In init block:
ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
    override fun onStart(owner: LifecycleOwner) = reconnectIfNeeded()
})
```

## Edge Cases
- App killed by OS: `onCreate` will re-run, settings flow will trigger reconnection
- Token expired: reconnection will fail, user must re-login (existing behavior)
- No network: `connect()` will fail, `onFailure` logs error (existing behavior)

## Testing
1. Connect to server, verify WebSocket connected
2. Background app (home button)
3. Wait 30+ seconds (or kill app from recents)
4. Foreground app - should auto-reconnect
5. Verify `connected` state becomes true

## Files to Modify
- `app/build.gradle.kts` - add dependency
- `app/src/main/java/com/gthrepwood/allday/TodoViewModel.kt` - add lifecycle observer and reconnect logic