package com.gthrepwood.allday.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gthrepwood.allday.R
import com.gthrepwood.allday.TodoViewModel
import kotlinx.coroutines.launch

/**
 * Dialog that lists all server users (GET /users) and grants the selected user read/write access
 * to the todo datastore (POST /authorize).
 * Filters out users already authorized (read/write) and the current user.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthorizeUserDialog(viewModel: TodoViewModel, onDismiss: () -> Unit) {
    var users by remember { mutableStateOf<List<String>>(emptyList()) }
    var authorizedRead by remember { mutableStateOf<List<String>>(emptyList()) }
    var authorizedWrite by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<String?>(null) }
    var read by remember { mutableStateOf(true) }
    var write by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Boolean?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        scope.launch {
            val fetched = viewModel.auth.fetchUsers()
            val access = viewModel.auth.fetchAccess()
            if (fetched == null || access == null) {
                failed = true
            } else {
                users = fetched
                authorizedRead = access.read
                authorizedWrite = access.write
            }
            loading = false
        }
    }

    if (result != null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.authorize_user)) },
            text = {
                Text(
                    text = stringResource(
                        if (result == true) R.string.authorize_success else R.string.authorize_error,
                        selected ?: ""
                    ),
                    color = if (result == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) }
            }
        )
        return
    }

    val currentLogin = viewModel.auth.settings.value.loginName
    val alreadyAuthorized = authorizedRead + authorizedWrite
    val availableUsers = users.filter { user ->
        user != currentLogin && !alreadyAuthorized.contains(user)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.authorize_user)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    loading -> Text(stringResource(R.string.authorize_failed))
                    failed -> Text(
                        stringResource(R.string.authorize_failed),
                        color = MaterialTheme.colorScheme.error
                    )
                    availableUsers.isEmpty() -> Text(stringResource(R.string.authorize_no_users))
                    else -> {
                        Box(Modifier.fillMaxWidth().clickable { expanded = !expanded }) {
                            Text(
                                text = selected ?: stringResource(R.string.authorize_select_user),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            availableUsers.forEach { name ->
                                DropdownMenuItem(
                                    text = { Text(name) },
                                    onClick = { selected = name; expanded = false }
                                )
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.authorize_read))
                    Switch(checked = read, onCheckedChange = { read = it })
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.authorize_write))
                    Switch(checked = write, onCheckedChange = { write = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    selected?.let { user ->
                        submitting = true
                        scope.launch {
                            val ok = viewModel.auth.authorizeUser(user, read, write)
                            submitting = false
                            result = ok
                        }
                    }
                },
                enabled = selected != null && (read || write) && !submitting
            ) {
                Text(stringResource(R.string.authorize))
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}