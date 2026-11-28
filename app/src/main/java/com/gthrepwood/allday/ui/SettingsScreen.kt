package com.gthrepwood.allday.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.gthrepwood.allday.R
import com.gthrepwood.allday.data.Settings
import com.gthrepwood.allday.data.SortOrder
import com.gthrepwood.allday.data.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: Settings,
    onBack: () -> Unit,
    onUpdate: ((Settings) -> Settings) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.menu_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = settings.wsUrl,
                onValueChange = { value -> onUpdate { it.copy(wsUrl = value) } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.ws_url)) },
                placeholder = { Text(stringResource(R.string.ws_url_placeholder)) }
            )
            OutlinedTextField(
                value = settings.loginName,
                onValueChange = { value -> onUpdate { it.copy(loginName = value) } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.login_name)) }
            )
            OutlinedTextField(
                value = settings.password,
                onValueChange = { value -> onUpdate { it.copy(password = value) } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.password)) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )
            OutlinedTextField(
                value = settings.list,
                onValueChange = { value -> onUpdate { it.copy(list = value) } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.list)) }
            )

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.show_completed))
                Switch(
                    checked = settings.showCompleted,
                    onCheckedChange = { value -> onUpdate { it.copy(showCompleted = value) } }
                )
            }

            Text(stringResource(R.string.sort_order), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SortChip(SortOrder.NAME, settings.sortOrder, R.string.sort_name, onUpdate)
                SortChip(SortOrder.ADDED_AT, settings.sortOrder, R.string.sort_added_at, onUpdate)
            }

            Text(stringResource(R.string.theme), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeChip(ThemeMode.SYSTEM, settings.theme, R.string.theme_system, onUpdate)
                ThemeChip(ThemeMode.LIGHT, settings.theme, R.string.theme_light, onUpdate)
                ThemeChip(ThemeMode.DARK, settings.theme, R.string.theme_dark, onUpdate)
            }
        }
    }
}

@Composable
private fun SortChip(
    order: SortOrder,
    selected: SortOrder,
    labelRes: Int,
    onUpdate: ((Settings) -> Settings) -> Unit
) {
    FilterChip(
        selected = order == selected,
        onClick = { onUpdate { it.copy(sortOrder = order) } },
        label = { Text(stringResource(labelRes)) }
    )
}

@Composable
private fun ThemeChip(
    mode: ThemeMode,
    selected: ThemeMode,
    labelRes: Int,
    onUpdate: ((Settings) -> Settings) -> Unit
) {
    FilterChip(
        selected = mode == selected,
        onClick = { onUpdate { it.copy(theme = mode) } },
        label = { Text(stringResource(labelRes)) }
    )
}