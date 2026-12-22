package com.gthrepwood.allday.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gthrepwood.allday.R
import com.gthrepwood.allday.TodoUiState
import com.gthrepwood.allday.FailedChange
import com.gthrepwood.allday.TodoViewModel
import com.gthrepwood.allday.data.Json
import com.gthrepwood.allday.data.Settings
import com.gthrepwood.allday.data.SortOrder
import com.gthrepwood.allday.data.Todo
import com.gthrepwood.allday.data.TodoCategory
import kotlinx.coroutines.launch
import android.util.Log
import java.util.regex.Pattern

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoListScreen(
    state: TodoUiState,
    listName: String,
    settings: Settings,
    categories: List<TodoCategory>,
    viewModel: TodoViewModel,
    onMenu: () -> Unit,
    onAdd: (String, String, String, Int) -> Unit,
    onToggle: (Todo) -> Unit,
    onEdit: (Todo, String, String, String, Int) -> Unit,
    onDelete: (String) -> Unit,
    onUndoDelete: () -> Unit,
    pendingDeletions: Map<String, Todo>,
    onRefresh: () -> Unit,
    editTodoId: String? = null,
    onEditConsumed: () -> Unit = {},
    onUpdateSettings: ((Settings) -> Settings) -> Unit = {},
    onEditNavigate: (String) -> Unit = {},
    onShare: () -> Unit = {},
    onSearch: () -> Unit = {},
    openAddItem: Boolean = false,
    onAddItemRequestConsumed: () -> Unit = {}
) {
    var showInput by remember { mutableStateOf(false) }
    var showAddMultiple by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }
    var showSortDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val isAuthorized by viewModel.isAuthorized.collectAsStateWithLifecycle()
    val connectionStatus by viewModel.connectionStatus.collectAsStateWithLifecycle()
    val connectedHost by viewModel.connectedHost.collectAsStateWithLifecycle()
    val connectedIpVersion by viewModel.connectedIpVersion.collectAsStateWithLifecycle()
    val connectedSince by viewModel.connectedSince.collectAsStateWithLifecycle()
    val syncErrors by viewModel.syncErrors.collectAsStateWithLifecycle(initialValue = emptyList())

    LaunchedEffect(openAddItem) {
        if (openAddItem) {
            showInput = true
            onAddItemRequestConsumed()
        }
    }

    // List selection state (main screen)
    var lists by remember { mutableStateOf<List<String>>(emptyList()) }
    var listExpanded by remember { mutableStateOf(false) }
    var showSelectListDialog by remember { mutableStateOf(false) }
    var selectListPicked by remember { mutableStateOf(settings.list) }

    LaunchedEffect(Unit) {
        runCatching { viewModel.auth.fetchLists()?.let { fetched ->
            lists = (fetched + settings.list).distinct()
            viewModel.refresh()
        } }.onFailure { Log.w("TodoListScreen", "fetchLists failed offline: ${it.message}") }
    }

    LaunchedEffect(settings.list) {
        runCatching { viewModel.auth.fetchLists()?.let { fetched ->
            lists = (fetched + settings.list).distinct()
        } }.onFailure { Log.w("TodoListScreen", "fetchLists failed offline: ${it.message}") }
        viewModel.refresh()
    }

    if (showRenameDialog) {
        val newName = renameText.trim()
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text(stringResource(R.string.rename_list)) },
            text = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.current_name) + ": " + settings.list,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.new_name)) }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameList(settings.list, newName)
                        showRenameDialog = false
                    },
                    enabled = newName.isNotBlank() && newName != settings.list
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showSortDialog) {
        AlertDialog(
            onDismissRequest = { showSortDialog = false },
            title = { Text(stringResource(R.string.menu_sort_by)) },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    val ctx = LocalContext.current
                    Text(
                        text = "${sortLabel(ctx, settings.sortOrder)} ${if (settings.sortAscending) "↑" else "↓"}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    listOf(
                        SortOrder.NAME to R.string.sort_name,
                        SortOrder.ADDED_AT to R.string.sort_added_at,
                        SortOrder.EMOJI to R.string.sort_emoji,
                        SortOrder.COLOR to R.string.sort_color
                    ).forEach { (order, label) ->
                        val isCurrent = settings.sortOrder == order
                        val arrow = if (isCurrent) if (settings.sortAscending) " ↑" else " ↓" else ""
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = if (isCurrent) {
                                        settings.copy(sortAscending = !settings.sortAscending)
                                    } else {
                                        settings.copy(sortOrder = order, sortAscending = true)
                                    }
                                    onUpdateSettings { next }
                                    showSortDialog = false
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isCurrent,
                                onClick = {
                                    val next = if (isCurrent) {
                                        settings.copy(sortAscending = !settings.sortAscending)
                                    } else {
                                        settings.copy(sortOrder = order, sortAscending = true)
                                    }
                                    onUpdateSettings { next }
                                    showSortDialog = false
                                }
                            )
                            Text(text = stringResource(label) + arrow)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showSortDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Box(
                        modifier = Modifier.clickable(enabled = isAuthorized) {
                            scope.launch {
                                runCatching { viewModel.auth.fetchLists()?.let { fetched ->
                                    lists = fetched
                                    if (fetched.isNotEmpty()) {
                                        showSelectListDialog = true
                                    }
                                } }.onFailure { Log.w("TodoListScreen", "fetchLists failed offline: ${it.message}") }
                            }
                        }
                    ) {
                        val ctx = LocalContext.current
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (settings.list.contains("/")) {
                                    val parts = settings.list.split("/")
                                    "${parts[1]} (${parts[0]})"
                                } else settings.list,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "${sortLabel(ctx, settings.sortOrder)} ${if (settings.sortAscending) "↑" else "↓"}",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onMenu) {
                        Icon(Icons.Default.Menu, stringResource(R.string.menu))
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Default.MoreVert, stringResource(R.string.menu_more))
                        }
                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_search)) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                onClick = { showMoreMenu = false; onSearch() }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.add_multiple)) },
                                leadingIcon = { Icon(Icons.Default.Notes, contentDescription = null) },
                                onClick = { showMoreMenu = false; showAddMultiple = true }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.rename_list)) },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                // Only the owner can rename a list (shared lists look like "owner/name").
                                enabled = isAuthorized && settings.list.isNotEmpty() && !settings.list.contains("/"),
                                onClick = {
                                    showMoreMenu = false
                                    renameText = settings.list
                                    showRenameDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_sort_by)) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null) },
                                onClick = { showMoreMenu = false; showSortDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_send_copy)) },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                onClick = { showMoreMenu = false; onShare() }
                            )
                        }
                    }
                    ConnectionDot(state.connected, state.wsError, state.pendingCount, connectedSince, connectedHost, syncErrors)
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showInput = !showInput }) {
                Icon(Icons.Default.Add, stringResource(R.string.action_add))
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(Modifier.padding(padding)) {
            if (showInput) {
                AddRow(
                    settings = settings,
                    categories = categories,
                    onAdd = { text, notes, emoji, color -> onAdd(text, notes, emoji, color); showInput = false },
                    onCancel = { showInput = false }
                )
            }

            Column(Modifier.weight(1f)) {
                PullToRefreshBox(
                    isRefreshing = state.refreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(Modifier.fillMaxSize()) {
                    if (state.visible.isEmpty()) {
                        Box(Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.empty_list), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(Modifier
                            .fillMaxSize()
                            .weight(1f)
                        ) {
                            items(state.visible, key = { it.id }, contentType = { "todo" }) { todo ->
                                TodoRow(todo, settings, categories, onToggle, onEdit, onDelete, pendingDeletions.contains(todo.id), onEditNavigate, startInEdit = editTodoId == todo.id)
                            }
                        }
                    }
                    val completedCount = state.todos.count { it.done }
                    if (completedCount > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                                .wrapContentWidth(Alignment.CenterHorizontally)
                                .clickable {
                                    onUpdateSettings { it.copy(showCompleted = !it.showCompleted) }
                                }
                        ) {
                            Text(
                                text = if (state.showCompleted) stringResource(R.string.hide_completed) else stringResource(R.string.completed_hidden, completedCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            }

            // Connection status bar at bottom
            connectionStatus?.let { status ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = buildString {
                            append(status)
                            // The status text may already contain the host (e.g. "Connected! (host, IPv4)").
                            if (connectedHost != null && !status.contains(connectedHost!!)) append(" ($connectedHost)")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.wrapContentWidth(Alignment.CenterHorizontally)
                    )
                }
            }

            // Select list popup
            if (showSelectListDialog && lists.isNotEmpty()) {
                AlertDialog(
                    onDismissRequest = { showSelectListDialog = false },
                    title = { Text(stringResource(R.string.select_list)) },
                    text = {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            lists.forEach { list ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selectListPicked == list,
                                        onClick = { selectListPicked = list }
                                    )
                                    Text(text = list)
                                }
                            }
                        }
                    },
                    confirmButton = {
                        FilledTonalButton(onClick = {
                            viewModel.switchList(selectListPicked)
                            showSelectListDialog = false
                        }) {
                            Text(stringResource(R.string.ok))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            showSelectListDialog = false
                        }) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                )
            }
        }
    }

    // Show undo snackbar when items are pending deletion
    LaunchedEffect(pendingDeletions) {
        if (pendingDeletions.isNotEmpty()) {
            val count = pendingDeletions.size
            val result = snackbarHostState.showSnackbar(
                message = "Undo: $count",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                onUndoDelete()
            }
        }
    }

    if (showAddMultiple) {
        AddMultipleDialog(
            onAdd = { lines ->
            scope.launch {
                for (line in lines) {
                    if (!viewModel.todoExists(line)) {
                        onAdd(line, "", "", 0)
                    }
                }
            }
            showAddMultiple = false
        },
            onCancel = { showAddMultiple = false }
        )
    }
}

@Composable
private fun AddMultipleDialog(
    onAdd: (List<String>) -> Unit,
    onCancel: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                    Text(
                        text = stringResource(R.string.add_multiple),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 8.dp)
                        .focusRequester(focusRequester),
                    placeholder = { Text(stringResource(R.string.hint_add_multiple)) }
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            val lines = parseLines(text)
                            if (lines.isNotEmpty()) onAdd(lines)
                        },
                        enabled = text.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.add))
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
        }
    }
}

private fun parseLines(raw: String): List<String> {
    val lines = raw.split("\n")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    if (lines.isEmpty()) return emptyList()
    val prefix = commonPrefix(lines)
    return lines.map { it.removePrefix(prefix).trim() }.filter { it.isNotEmpty() }
}

private fun commonPrefix(lines: List<String>): String {
    if (lines.size < 2) return ""
    var prefix = lines.first()
    for (line in lines.drop(1)) {
        var i = 0
        val max = minOf(prefix.length, line.length)
        while (i < max && prefix[i] == line[i]) i++
        prefix = prefix.substring(0, i)
        if (prefix.isEmpty()) return ""
    }
    return prefix
}

@Composable
private fun DeleteBackground() {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        Icon(
            Icons.Default.Delete,
            stringResource(R.string.delete),
            tint = MaterialTheme.colorScheme.onErrorContainer
        )
    }
}
@Composable
private fun AddRow(
    settings: Settings,
    categories: List<TodoCategory>,
    onAdd: (String, String, String, Int) -> Unit,
    onCancel: () -> Unit,
    editing: Todo? = null,
    onEdit: ((Todo, String, String, String, Int) -> Unit)? = null
) {
    val selectedCategory = remember(settings) { settings.todoCategory }
    val categoryItems: List<String> = remember(selectedCategory, categories) {
        if (selectedCategory.isBlank()) emptyList() else {
            var result: List<String> = emptyList()
            for (cat in categories) {
                if (cat.name == selectedCategory) {
                    result = cat.items
                    break
                }
            }
            result
        }
    }

    val isEdit = editing != null
    val hasMoreData = editing?.notes?.isNotBlank() == true || editing?.emoji?.isNotBlank() == true || (editing?.color ?: 0) != 0
    var text by remember(editing?.id) { mutableStateOf(editing?.text ?: "") }
    var notes by remember(editing?.id) { mutableStateOf(editing?.notes ?: "") }
    var emoji by remember(editing?.id) { mutableStateOf(editing?.emoji ?: "") }
    var color by remember(editing?.id) { mutableStateOf(editing?.color ?: 0) }
    var showMore by remember(editing?.id) { mutableStateOf(isEdit && hasMoreData) }

    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    fun submit() {
        val trimmed = text.trim()
        if (trimmed.isNotBlank()) {
            if (isEdit) {
                onEdit?.invoke(editing!!, trimmed, notes, emoji, color)
            } else {
                onAdd(trimmed, notes, emoji, color)
            }
            onCancel()
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(8.dp)
            .pointerInput(isEdit) {
                if (isEdit) {
                    var accumulated = 0f
                    detectDragGestures(
                        onDragStart = { accumulated = 0f },
                        onDrag = { change, dragAmount ->
                            accumulated += dragAmount.x
                            change.consume()
                        },
                        onDragEnd = {
                            if (accumulated < -50f || accumulated > 50f) onCancel()
                        },
                        onDragCancel = { }
                    )
                }
            },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            placeholder = { Text(if (isEdit) stringResource(R.string.action_edit) else stringResource(R.string.hint_new_task)) },
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { submit() })
        )

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = ::submit,
            ) {
                Text(stringResource(R.string.save))
            }
            OutlinedButton(
                onClick = { text = ""; notes = ""; emoji = ""; color = 0; showMore = false; onCancel() },
            ) {
                Text(stringResource(R.string.cancel))
            }
            OutlinedButton(
                onClick = { showMore = !showMore },
            ) {
                Text(stringResource(if (isEdit) R.string.edit_item else R.string.more))
            }
        }

        if (showMore) {
            MoreOptions(
                notes = notes,
                onNotesChange = { notes = it },
                emoji = emoji,
                onEmojiChange = { emoji = it },
                color = color,
                onColorChange = { color = it }
            )
        }

        if (!isEdit && categoryItems.isNotEmpty()) {
            AddCategoryDropdown(items = categoryItems, onAdd = { item ->
                if (isEdit) {
                    onEdit?.invoke(editing!!, item, notes, emoji, color)
                } else {
                    onAdd(item, notes, emoji, color)
                }
                notes = ""; emoji = ""; color = 0
            })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoreOptions(
    notes: String,
    onNotesChange: (String) -> Unit,
    emoji: String,
    onEmojiChange: (String) -> Unit,
    color: Int,
    onColorChange: (Int) -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.notes), style = MaterialTheme.typography.labelMedium)
        TextField(
            value = notes,
            onValueChange = { value -> if (value.length <= MAX_NOTES_CHARS) onNotesChange(value) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            maxLines = 20,
        )

        Text(stringResource(R.string.emoji), style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            EMOJIS.forEach { e ->
                EmojiChip(emoji = e, selected = emoji == e, onClick = { onEmojiChange(e) })
            }
        }

        Text(stringResource(R.string.color), style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            COLORS.forEach { c ->
                ColorChip(color = c, selected = color == c, onClick = { onColorChange(c) })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmojiChip(emoji: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text = emoji, style = MaterialTheme.typography.bodyLarge)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColorChip(color: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .background(if (color == 0) Color.Transparent else Color(color), CircleShape)
            .border(if (selected) 2.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape)
            .clickable { onClick() }
    )
}

private val EMOJIS = listOf(
    // Színes pöttyök és csillag
    "🔴", "🟢", "🔵", "🟡", "⭐",

    // Bevásárlás, háztartás és teendők
    "🛒", "🍎", "🥛", "🍞", "🧀", "🥩", "☕", "🧹", "💊", "🎁",
    "✅", "⏰", "📌", "💡", "📝"
)

private val COLORS = listOf(
    0xFFE57373.toInt(), 0xFFFF8A65.toInt(), 0xFFFFD54F.toInt(), 0xFFC5E1A5.toInt(),
    0xFFB39DDB.toInt(), 0xFF80CBC4.toInt(), 0xFFB0BEC5.toInt(), 0xFFFFAB91.toInt()
)

private const val MAX_NOTES_CHARS = 30_000
private const val EDIT_ITEM_BOTTOM_PADDING_Dp = 0f
private const val DROPDOWN_EMPTY_ITEM = "❌"

private val URL_PATTERN = Pattern.compile(
    """(https?://[^\s]+)""",
    Pattern.CASE_INSENSITIVE
)

private val EMAIL_PATTERN = Pattern.compile(
    """([a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,})""",
    Pattern.CASE_INSENSITIVE
)

@Composable
private fun buildClickableText(text: String, context: Context): AnnotatedString {
    return buildAnnotatedString {
        var lastEnd = 0
        val urlMatcher = URL_PATTERN.matcher(text)
        val emailMatcher = EMAIL_PATTERN.matcher(text)

        // Collect all matches
        val matches = mutableListOf<MatchInfo>()
        while (urlMatcher.find()) {
            matches.add(MatchInfo(urlMatcher.start(), urlMatcher.end(), urlMatcher.group(), "URL"))
        }
        while (emailMatcher.find()) {
            matches.add(MatchInfo(emailMatcher.start(), emailMatcher.end(), emailMatcher.group(), "EMAIL"))
        }
        matches.sortBy { it.start }

        for (match in matches) {
            if (match.start > lastEnd) {
                append(text.substring(lastEnd, match.start))
            }
            withStyle(style = SpanStyle(
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline,
                fontSize = 16.sp
            )) {
                append(match.value)
            }
            addStringAnnotation(
                tag = "ACTION",
                annotation = if (match.type == "URL") "OPEN_URL" else "OPEN_EMAIL",
                start = length - match.value.length,
                end = length
            )
            addStringAnnotation(
                tag = match.type,
                annotation = match.value,
                start = length - match.value.length,
                end = length
            )
            lastEnd = match.end
        }
        if (lastEnd < text.length) {
            append(text.substring(lastEnd))
        }
    }
}

private data class MatchInfo(
    val start: Int,
    val end: Int,
    val value: String,
    val type: String // "URL" or "EMAIL"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCategoryDropdown(
    items: List<String>,
    onAdd: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable { expanded = !expanded }
    ) {
        Text(
            text = stringResource(R.string.select_category_item),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = { expanded = false }
    ) {
        items.forEach { item ->
            DropdownMenuItem(
                text = { Text(item) },
                onClick = {
                    onAdd(item)
                    expanded = false
                }
            )
        }
    }
}

private fun sortLabel(context: Context, sortOrder: SortOrder): String = when (sortOrder) {
    SortOrder.NAME -> context.getString(R.string.sort_name)
    SortOrder.ADDED_AT -> context.getString(R.string.sort_added_at)
    SortOrder.EMOJI -> context.getString(R.string.sort_emoji)
    SortOrder.COLOR -> context.getString(R.string.sort_color)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodoRow(todo: Todo, settings: Settings, categories: List<TodoCategory>, onToggle: (Todo) -> Unit, onEdit: (Todo, String, String, String, Int) -> Unit, onDelete: (String) -> Unit, isPendingDeletion: Boolean, onEditNavigate: (String) -> Unit, startInEdit: Boolean = false) {
    val context = LocalContext.current
    LaunchedEffect(startInEdit) {
        if (startInEdit) {
            onEditNavigate(todo.id)
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(todo.text) {
                detectTapGestures(
                    onLongPress = { onEditNavigate(todo.id) },
                    onTap = { onToggle(todo) },
                    onDoubleTap = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("", todo.text))
                    }
                )
            }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = todo.done, onCheckedChange = { onToggle(todo) })
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (todo.emoji.isNotBlank()) {
                    Text(
                        text = todo.emoji,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(end = 4.dp).graphicsLayer { alpha = if (isPendingDeletion) 0.5f else 1f }
                    )
                }
                val textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = if (isPendingDeletion) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    else if (todo.color != 0) Color(todo.color)
                    else if (todo.done) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (todo.done) TextDecoration.LineThrough else null
                )
                Text(
                    text = todo.text,
                    style = textStyle,
                    modifier = if (isPendingDeletion) Modifier.graphicsLayer { alpha = 0.5f } else Modifier
                )
                if (todo.notes.isNotBlank()) {
                    Icon(
                        Icons.Default.Notes,
                        contentDescription = stringResource(R.string.notes),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .size(18.dp)
                            .graphicsLayer { alpha = if (isPendingDeletion) 0.5f else 1f }
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectionDot(connected: Boolean, error: String?, pendingCount: Int, connectedSince: Long?, connectedHost: String?, syncErrors: List<FailedChange>) {
    val color = if (connected) Color(0xFF4CAF50) else Color(0xFFF44336)
    val desc = stringResource(if (connected) R.string.connected else R.string.disconnected)
    var showDialog by remember { mutableStateOf(false) }
    Box(
        Modifier
            .padding(horizontal = 8.dp)
            .size(12.dp)
            .clip(CircleShape)
            .background(color)
            .semantics { contentDescription = desc }
            .clickable(enabled = connected || (!connected && (pendingCount > 0 || syncErrors.isNotEmpty()))) { showDialog = true }
    )
    if (showDialog) {
        if (connected) {
            val secs = connectedSince?.let { ((System.currentTimeMillis() - it) / 1000.0).toInt() } ?: 0
            val server = connectedHost ?: wsUrlFromSettings(LocalContext.current)
            AlertDialog(
                onDismissRequest = { showDialog = false },
                confirmButton = {
                    FilledTonalButton(onClick = { showDialog = false }) {
                        Text(stringResource(R.string.ok))
                    }
                },
                title = { Text(stringResource(R.string.connected_to_title)) },
                text = {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text = stringResource(R.string.connected_for, secs), style = MaterialTheme.typography.bodyMedium)
                        Text(text = server, style = MaterialTheme.typography.bodySmall)
                    }
                }
            )
        } else {
            val hasPending = pendingCount > 0
            val hasErrors = syncErrors.isNotEmpty()
            AlertDialog(
                onDismissRequest = { showDialog = false },
                confirmButton = {
                    FilledTonalButton(onClick = { showDialog = false }) {
                        Text(stringResource(R.string.ok))
                    }
                },
                title = { Text(if (hasErrors) stringResource(R.string.sync_errors_title) else stringResource(R.string.pending_operations_title)) },
                text = {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hasPending) {
                            Text(
                                text = stringResource(R.string.pending_changes, pendingCount),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (hasErrors) {
                            val errorText = syncErrors.joinToString("\n") { fc ->
                                "${fc.op}: ${fc.text} — ${fc.error}"
                            }
                            Text(
                                text = errorText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        }
    }
}

private fun wsUrlFromSettings(context: android.content.Context): String = try {
    val prefs = context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
    prefs.getString("wsUrl", "unknown server") ?: "unknown server"
} catch (e: Exception) {
    "unknown server"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTodoScreen(
    todo: Todo?,
    onSave: (Todo) -> Unit,
    onCancel: () -> Unit
) {
    val editing = todo ?: return
    val context = LocalContext.current
    var text by remember(editing.id) { mutableStateOf(editing.text) }
    var notes by remember(editing.id) { mutableStateOf(editing.notes) }
    var emoji by remember(editing.id) { mutableStateOf(editing.emoji) }
    var color by remember(editing.id) { mutableStateOf(editing.color) }
    var emojiExpanded by remember { mutableStateOf(false) }
    var colorExpanded by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var showNotesCopiedDialog by remember { mutableStateOf(false) }
    var showNotesEmptyDialog by remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }

    val hasUnsavedChanges = text != editing.text || notes != editing.notes || emoji != editing.emoji || color != editing.color

    BackHandler {
        if (hasUnsavedChanges) {
            showUnsavedDialog = true
        } else {
            onCancel()
        }
    }

    fun save() {
        val trimmed = text.trim()
        if (trimmed.isNotBlank()) {
            onSave(editing.copy(text = trimmed, notes = notes, emoji = emoji, color = color))
        }
    }

    fun requestCancel() {
        if (hasUnsavedChanges) {
            showUnsavedDialog = true
        } else {
            onCancel()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.edit_item)) },
                navigationIcon = {
                    IconButton(onClick = { requestCancel() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                },
                actions = {
                    OutlinedButton(onClick = { save() }) {
                        Text(stringResource(R.string.save))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .imePadding()          // shrink the layout when the keyboard is shown
                .fillMaxHeight()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 3.dp)
            ) {
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.weight(1f).focusRequester(focusRequester).padding(end = 8.dp),
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { save() })
                )
                Box {
                    Box(
                        modifier = Modifier
                            .padding(16.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .clickable { emojiExpanded = !emojiExpanded }
                    ) {
                        Text(text = emoji.takeIf { it.isNotBlank() } ?: "📝", style = MaterialTheme.typography.bodyLarge)
                    }
                    DropdownMenu(
                        expanded = emojiExpanded,
                        onDismissRequest = { emojiExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(DROPDOWN_EMPTY_ITEM) },
                            onClick = { emoji = ""; emojiExpanded = false }
                        )
                        EMOJIS.forEach { e ->
                            DropdownMenuItem(
                                text = { Text(e) },
                                onClick = { emoji = e; emojiExpanded = false }
                            )
                        }
                    }
                }

                Box {
                    Box(
                        modifier = Modifier
                            .padding(16.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .clickable { colorExpanded = !colorExpanded }
                    ) {
                        Box(
                            modifier = Modifier.size(24.dp).background(if (color == 0) Color.Transparent else Color(color), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (color != 0) Text("✓", style = MaterialTheme.typography.bodySmall, color = Color.White)
                        }
                    }
                    DropdownMenu(
                        expanded = colorExpanded,
                        onDismissRequest = { colorExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(DROPDOWN_EMPTY_ITEM) },
                            onClick = { color = 0; colorExpanded = false }
                        )
                        COLORS.forEach { c ->
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.size(24.dp).background(if (c == 0) Color.Transparent else Color(c), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (c != 0) Text("✓", style = MaterialTheme.typography.bodySmall, color = Color.White)
                                        }
                                    }
                                },
                                onClick = { color = c; colorExpanded = false }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(3.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 3.dp)
            ) {
                Text(
                    stringResource(R.string.notes),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    val trimmedNotes = notes.trim()
                    if (trimmedNotes.isEmpty()) {
                        showNotesEmptyDialog = true
                        return@IconButton
                    }
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("", trimmedNotes))
                    showNotesCopiedDialog = true
                }) {
                    Text("📎", style = MaterialTheme.typography.bodyMedium)
                }
            }

            // 1.notes_box
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val density = LocalDensity.current
                val scrollState = rememberScrollState()
                val viewportPx = with(density) { maxHeight.toPx() }

                // Scrollbar geometry: thumb size = viewport / total content height
                val scrollRange = scrollState.maxValue.toFloat()
                val contentPx = (viewportPx + scrollRange).coerceAtLeast(1f)
                val minThumbPx = with(density) { 24.dp.toPx() }
                val thumbHeightPx = (viewportPx * viewportPx / contentPx)
                    .coerceAtLeast(minThumbPx)
                    .coerceAtMost(viewportPx)
                val thumbOffsetPx = if (scrollRange > 0f)
                    scrollState.value / scrollRange * (viewportPx - thumbHeightPx)
                else 0f

                TextField(
                    value = notes,
                    onValueChange = { notes = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = maxHeight)      // tap area fills the whole box
                        .verticalScroll(scrollState),
                    minLines = 4,
                    // no maxLines: the outer verticalScroll handles long text
                )

                // Scrollbar track (always visible)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .fillMaxHeight()
                        .width(6.dp)
                        .padding(vertical = 2.dp, horizontal = 1.dp)
                        .background(
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f),
                            RoundedCornerShape(3.dp)
                        )
                )
                // Scrollbar thumb (always visible, full height when nothing to scroll)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset { IntOffset(0, thumbOffsetPx.toInt()) }
                        .height(with(density) { thumbHeightPx.toDp() })
                        .width(6.dp)
                        .padding(vertical = 2.dp, horizontal = 1.dp)
                        .background(
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            RoundedCornerShape(3.dp)
                        )
                )
            }

            Spacer(Modifier.height(0.dp))
        }
    }

    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            title = { Text(stringResource(R.string.unsaved_changes)) },
            text = { Text(stringResource(R.string.unsaved_changes_message)) },
            confirmButton = {
                FilledTonalButton(onClick = { showUnsavedDialog = false; onCancel() }) {
                    Text(stringResource(R.string.discard))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showUnsavedDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showNotesCopiedDialog) {
        AlertDialog(
            onDismissRequest = { showNotesCopiedDialog = false },
            title = { Text(stringResource(R.string.notes)) },
            text = { Text(stringResource(R.string.notes_copied)) },
            confirmButton = {
                FilledTonalButton(onClick = { showNotesCopiedDialog = false }) {
                    Text(stringResource(R.string.ok))
                }
            }
        )
    }

    if (showNotesEmptyDialog) {
        AlertDialog(
            onDismissRequest = { showNotesEmptyDialog = false },
            title = { Text(stringResource(R.string.notes)) },
            text = { Text(stringResource(R.string.notes_empty)) },
            confirmButton = {
                FilledTonalButton(onClick = { showNotesEmptyDialog = false }) {
                    Text(stringResource(R.string.ok))
                }
            }
        )
    }
}
