package com.gthrepwood.allday.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Checkbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.gthrepwood.allday.R
import com.gthrepwood.allday.TodoUiState
import com.gthrepwood.allday.data.Json
import com.gthrepwood.allday.data.Settings
import com.gthrepwood.allday.data.Todo
import com.gthrepwood.allday.data.TodoCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoListScreen(
    state: TodoUiState,
    listName: String,
    settings: Settings,
    categories: List<TodoCategory>,
    onMenu: () -> Unit,
    onAdd: (String) -> Unit,
    onToggle: (Todo) -> Unit,
    onEdit: (Todo, String) -> Unit,
    onDelete: (String) -> Unit,
    onRefresh: () -> Unit
) {
    var showInput by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(listName) },
                navigationIcon = {
                    IconButton(onClick = onMenu) {
                        Icon(Icons.Default.Menu, stringResource(R.string.menu))
                    }
                },
                actions = { ConnectionDot(state.connected) }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showInput = !showInput }) {
                Icon(Icons.Default.Add, stringResource(R.string.action_add))
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding)) {
            if (showInput) {
                AddRow(
                    settings = settings,
                    categories = categories,
                    onAdd = { onAdd(it); showInput = false }
                )
            }
            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                if (state.visible.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.empty_list), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(state.visible, key = { it.id }, contentType = { "todo" }) { todo ->
                            TodoRow(todo, onToggle, onEdit, onDelete)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddRow(
    settings: Settings,
    categories: List<TodoCategory>,
    onAdd: (String) -> Unit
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
    
    var text by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    fun submit() {
        if (text.isNotBlank()) { onAdd(text); text = "" }
    }
    Column(
        Modifier.fillMaxWidth().padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.weight(1f).focusRequester(focusRequester),
                placeholder = { Text(stringResource(R.string.hint_new_task)) },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { submit() })
            )
            Spacer(Modifier.width(8.dp))
            androidx.compose.material3.FilledTonalButton(
                onClick = ::submit,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.Add, stringResource(R.string.action_add))
            }
        }
        
        if (categoryItems.isNotEmpty()) {
            Text(
                text = stringResource(R.string.select_category_item),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(categoryItems) { item ->
                    androidx.compose.material3.Text(
                        text = item,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .fillMaxWidth()
                            .clickable { onAdd(item) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodoRow(todo: Todo, onToggle: (Todo) -> Unit, onEdit: (Todo, String) -> Unit, onDelete: (String) -> Unit) {
    var showEdit by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) { onDelete(todo.id); false } else true
        }
    )
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = { DeleteBackground() },
        enableDismissFromStartToEnd = false
    ) {
        ListItem(
            modifier = Modifier.pointerInput(todo.text) {
                detectTapGestures(
                    onLongPress = { showEdit = true },
                    onDoubleTap = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("", todo.text))
                    }
                )
            },
            headlineContent = {
                Text(
                    text = "${todo.text}",
                    // text = "${todo.text} (${todo.id})",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (todo.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (todo.done) TextDecoration.LineThrough else null
                )
            },
            leadingContent = {
                Checkbox(checked = todo.done, onCheckedChange = { onToggle(todo) })
            }
        )
    }

    if (showEdit) {
        EditTextDialog(
            initial = todo.text,
            onDismiss = { showEdit = false },
            onConfirm = { newText -> onEdit(todo, newText); showEdit = false }
        )
    }
}

@Composable
private fun EditTextDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_edit)) },
        text = {
            TextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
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
private fun ConnectionDot(connected: Boolean) {
    val color = if (connected) Color(0xFF4CAF50) else Color(0xFFF44336)
    val desc = stringResource(if (connected) R.string.connected else R.string.disconnected)
    Box(
        Modifier
            .padding(horizontal = 8.dp)
            .size(12.dp)
            .clip(CircleShape)
            .background(color)
            .semantics { contentDescription = desc }
    )
}