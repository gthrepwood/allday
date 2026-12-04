package com.gthrepwood.allday.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gthrepwood.allday.R
import com.gthrepwood.allday.TodoViewModel
import com.gthrepwood.allday.data.Settings
import kotlinx.coroutines.launch

/**
 * Standalone screen for authorizing users (grant/revoke read/write access)
 * to the todo datastore.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthorizationScreen(
    onBack: () -> Unit,
    viewModel: TodoViewModel,
    settings: Settings
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val isAuthorized by viewModel.isAuthorized.collectAsStateWithLifecycle()

    // Authorize user state
    var users by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedUser by remember { mutableStateOf<String?>(null) }
    var usersLoading by remember { mutableStateOf(false) }
    var authorizedUsers by remember { mutableStateOf<List<String>>(emptyList()) }
    var authorizedWrite by remember { mutableStateOf<List<String>>(emptyList()) }
    var authRead by remember { mutableStateOf(true) }
    var authWrite by remember { mutableStateOf(false) }
    var authorizeResult by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(Unit) {
        usersLoading = true
        scope.launch {
            viewModel.auth.fetchUsers()?.let { fetched ->
                users = fetched
            }
            viewModel.auth.fetchAccess()?.let { access ->
                authorizedUsers = access?.read ?: emptyList()
                authorizedWrite = access?.write ?: emptyList()
            }
            usersLoading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.authorize_user)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.authorize_user))
                var userExpanded by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable(enabled = isAuthorized) { userExpanded = !userExpanded }
                ) {
                    Text(
                        text = selectedUser ?: stringResource(R.string.authorize_select_user)
                    )
                    DropdownMenu(
                        expanded = userExpanded,
                        onDismissRequest = { userExpanded = false }
                    ) {
                        val currentLogin = settings.loginName
                        val alreadyAuthorized = authorizedUsers + authorizedWrite
                        val availableUsers = users.filter { user ->
                            user != currentLogin && !alreadyAuthorized.contains(user)
                        }
                        if (usersLoading) {
                            Text(stringResource(R.string.authorize_failed))
                        } else if (availableUsers.isEmpty()) {
                            Text(stringResource(R.string.authorize_no_users))
                        } else {
                            availableUsers.forEach { name ->
                                val isAuthorized = authorizedUsers.contains(name)
                                DropdownMenuItem(
                                    text = {
                                        Row(Modifier.wrapContentWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(text = name)
                                            if (isAuthorized) {
                                                Icon(Icons.Default.Done, contentDescription = null, modifier = Modifier.padding(start = 8.dp))
                                            }
                                        }
                                    },
                                    onClick = {
                                        selectedUser = name
                                        userExpanded = false
                                        val already = authorizedUsers.contains(name)
                                        authRead = true
                                        authWrite = if (already) authorizedWrite.contains(name) else false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.authorize_user),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.authorize_read))
                    Switch(checked = authRead, onCheckedChange = { authRead = it }, enabled = isAuthorized)
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.authorize_write))
                    Switch(checked = authWrite, onCheckedChange = { authWrite = it }, enabled = isAuthorized)
                }
                Button(
                    onClick = {
                        selectedUser?.let { user ->
                            scope.launch {
                                val ok = viewModel.auth.authorizeUser(user, authRead, authWrite)
                                authorizeResult = ok
                                if (ok) {
                                    users = users.filter { it != user } + user
                                    selectedUser = user
                                    viewModel.auth.fetchAccess()?.let { access ->
                                        authorizedUsers = access?.read ?: emptyList()
                                        authorizedWrite = access?.write ?: emptyList()
                                    }
                                    snackbarHostState.showSnackbar(
                                        message = "Access granted to $user",
                                        duration = SnackbarDuration.Short
                                    )
                                } else {
                                    snackbarHostState.showSnackbar(
                                        message = "Could not authorize $user",
                                        duration = SnackbarDuration.Short
                                    )
                                }
                            }
                        }
                    },
                    enabled = isAuthorized && selectedUser != null && !usersLoading
                ) {
                    Text(stringResource(R.string.authorize))
                }
            }

            Text(
                text = stringResource(R.string.authorized_users),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                ),
                modifier = Modifier.fillMaxWidth(),
                textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
            )
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (authorizedUsers.isEmpty() && authorizedWrite.isEmpty()) {
                    Text(
                        text = stringResource(R.string.authorize_no_users),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    authorizedUsers.forEach { name ->
                        val write = authorizedWrite.contains(name)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                Modifier.wrapContentWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = name)
                                Spacer(Modifier.width(4.dp))
                                if (write) {
                                    Text(
                                        text = "RW",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Text(
                                        text = "R",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                    onClick = {
                                        scope.launch {
                                            val ok = viewModel.auth.revokeUser(name)
                                            if (ok) {
                                                users = users.filter { it != name }
                                                viewModel.auth.fetchAccess()?.let { access ->
                                                    authorizedUsers = access?.read ?: emptyList()
                                                    authorizedWrite = access?.write ?: emptyList()
                                                }
                                                snackbarHostState.showSnackbar(
                                                    message = "Access revoked for $name",
                                                    duration = SnackbarDuration.Short
                                                )
                                            } else {
                                                snackbarHostState.showSnackbar(
                                                    message = "Could not authorize $name",
                                                    duration = SnackbarDuration.Short
                                                )
                                            }
                                        }
                                    }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null)
                            }
                        }
                        Divider()
                    }
                }
            }

            if (isAuthorized == false) {
                Text(
                    text = stringResource(R.string.not_authorized_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
