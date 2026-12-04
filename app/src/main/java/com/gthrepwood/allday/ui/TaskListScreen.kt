package com.gthrepwood.allday.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gthrepwood.allday.R
import com.gthrepwood.allday.TodoViewModel
import com.gthrepwood.allday.data.Settings
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListScreen(
    onAuthorizeClick: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onRestore: () -> Unit,
    onRemoveCompleted: () -> Unit,
    showCompleted: Boolean,
    onToggleShowCompleted: () -> Unit,
    onBack: () -> Unit,
    viewModel: TodoViewModel,
    settings: Settings
) {
    val scope = rememberCoroutineScope()
    val isAuthorized by viewModel.isAuthorized.collectAsStateWithLifecycle()

    // List management state
    var lists by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedList by remember { mutableStateOf(settings.list) }
    var showAddListDialog by remember { mutableStateOf(false) }
    var newListName by remember { mutableStateOf("") }
    var showRenameListDialog by remember { mutableStateOf(false) }
    var renameListName by remember { mutableStateOf("") }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.auth.fetchLists()?.let { fetched ->
            lists = fetched
            if (fetched.isNotEmpty() && !fetched.contains(settings.list)) {
                selectedList = fetched.first()
                viewModel.updateSettings { it.copy(list = fetched.first()) }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.menu_task_list)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { padding ->
        Column(Modifier.fillMaxWidth().padding(padding).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // ---- List selector + Add List ----
            SectionHeader(stringResource(R.string.section_list))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.list),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        var listExpanded by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .clickable(enabled = isAuthorized) { listExpanded = !listExpanded }
                        ) {
                            Text(
                                text = if (selectedList.contains("/")) {
                                    val parts = selectedList.split("/")
                                    "${parts[1]} (${parts[0]})"
                                } else selectedList,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            DropdownMenu(
                                expanded = listExpanded,
                                onDismissRequest = { listExpanded = false }
                            ) {
                                lists.forEach { list ->
                                    val shared = list.contains("/")
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                            ) {
                                        Text(
                                            text = if (list.contains("/")) {
                                                val parts = list.split("/")
                                                "${parts[1]} (${parts[0]})"
                                            } else list,
                                            modifier = Modifier.weight(1f)
                                        )
                                                if (shared) {
                                                    Text(
                                                        text = stringResource(R.string.shared_short),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {
                                            selectedList = list
                                            listExpanded = false
                                            viewModel.updateSettings { it.copy(list = list) }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = { showAddListDialog = true },
                            enabled = isAuthorized
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Text(stringResource(R.string.add_list))
                        }
                        FilledTonalButton(
                            onClick = { renameListName = selectedList; showRenameListDialog = true },
                            enabled = isAuthorized && selectedList.isNotEmpty() && !selectedList.contains("/")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null)
                            Text(stringResource(R.string.rename))
                        }
                    }
                }
            }

            // ---- Task list actions ----
            SectionHeader(stringResource(R.string.section_actions))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActionFlowRow(
                        onShare = onShare,
                        onSave = onSave,
                        onRestore = onRestore,
                        onRemoveCompleted = onRemoveCompleted,
                        isAuthorized = isAuthorized
                    )
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.menu_show_completed)) },
                        leadingContent = { Icon(Icons.Default.Visibility, contentDescription = null) },
                        trailingContent = {
                            androidx.compose.material3.Switch(checked = showCompleted, onCheckedChange = { onToggleShowCompleted() })
                        },
                        modifier = Modifier.clickable(onClick = onToggleShowCompleted)
                    )
                }
            }

            // ---- Authorize users (separate page) ----
            SectionHeader(stringResource(R.string.section_authorization))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(Modifier.padding(16.dp)) {
                    TaskListAction(
                        stringResource(R.string.authorize_user),
                        Icons.Default.Done,
                        enabled = isAuthorized,
                        onClick = onAuthorizeClick
                    )
                }
            }
        }
    }

    // Add List dialog
    if (showAddListDialog) {
        AlertDialog(
            onDismissRequest = { showAddListDialog = false },
            title = { Text(stringResource(R.string.add_list)) },
            text = {
                TextField(
                    value = newListName,
                    onValueChange = { newListName = it.trim() },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.list_name)) }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newListName.isNotBlank()) {
                            selectedList = newListName
                            viewModel.updateSettings { it.copy(list = newListName) }
                            lists = lists + newListName
                            newListName = ""
                        }
                        showAddListDialog = false
                    },
                    enabled = newListName.isNotBlank()
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    newListName = ""
                    showAddListDialog = false
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Rename List dialog
    if (showRenameListDialog) {
        AlertDialog(
            onDismissRequest = { showRenameListDialog = false },
            title = { Text(stringResource(R.string.rename_list)) },
            text = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.current_name) + ": " + selectedList,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextField(
                        value = renameListName,
                        onValueChange = { renameListName = it.trim() },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.new_name)) }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (selectedList.isNotEmpty() && !selectedList.contains("/") && renameListName.isNotBlank() && renameListName != selectedList) {
                            // Call API to rename the list (only the owner can rename)
                            viewModel.renameList(selectedList, renameListName)
                        }
                        showRenameListDialog = false
                    },
                    enabled = renameListName.isNotBlank() && renameListName != selectedList
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    renameListName = ""
                    showRenameListDialog = false
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun TaskListAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { Icon(icon, contentDescription = null) },
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick)
    )
}

@Composable
private fun ActionFlowRow(
    onShare: () -> Unit,
    onSave: () -> Unit,
    onRestore: () -> Unit,
    onRemoveCompleted: () -> Unit,
    isAuthorized: Boolean
) {
    Column(
        modifier = Modifier.wrapContentWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ListItem(
            headlineContent = { Text(stringResource(R.string.menu_share)) },
            leadingContent = { Icon(Icons.Default.Share, contentDescription = null) },
            modifier = Modifier.clickable(enabled = isAuthorized, onClick = onShare)
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.menu_save)) },
            leadingContent = { Icon(Icons.Default.Save, contentDescription = null) },
            modifier = Modifier.clickable(enabled = isAuthorized, onClick = onSave)
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.menu_restore)) },
            leadingContent = { Icon(Icons.Default.Restore, contentDescription = null) },
            modifier = Modifier.clickable(enabled = isAuthorized, onClick = onRestore)
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.menu_remove_completed)) },
            leadingContent = { Icon(Icons.Default.Delete, contentDescription = null) },
            modifier = Modifier.clickable(enabled = isAuthorized, onClick = onRemoveCompleted)
        )
    }
}
