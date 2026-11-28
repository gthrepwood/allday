package com.gthrepwood.allday.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gthrepwood.allday.R
import com.gthrepwood.allday.data.Json
import com.gthrepwood.allday.data.LocaleMode
import com.gthrepwood.allday.data.Settings
import com.gthrepwood.allday.data.SortOrder
import com.gthrepwood.allday.data.ThemeMode
import com.gthrepwood.allday.data.TodoCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: Settings,
    categories: List<TodoCategory>,
    onBack: () -> Unit,
    onUpdate: ((Settings) -> Settings) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedCategoryName = settings.todoCategory.takeIf { it.isNotBlank() } ?: stringResource(R.string.todo_category_none)
    val noneCategoryName = stringResource(R.string.todo_category_none)
    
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

            Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LanguageChip(LocaleMode.DEVICE_DEFAULT, settings.locale, R.string.language_device_default, onUpdate)
                LanguageChip(LocaleMode.EN, settings.locale, R.string.language_en, onUpdate)
                LanguageChip(LocaleMode.HU, settings.locale, R.string.language_hu, onUpdate)
                LanguageChip(LocaleMode.ZH, settings.locale, R.string.language_zh, onUpdate)
            }

            Text(stringResource(R.string.todo_category), style = MaterialTheme.typography.titleMedium)
            CategoryDropdown(
                categories = categories,
                selectedName = selectedCategoryName,
                noneCategoryName = noneCategoryName,
                onCategorySelected = { categoryName ->
                    onUpdate { it.copy(todoCategory = if (categoryName == noneCategoryName) "" else categoryName) }
                },
                modifier = Modifier.fillMaxWidth(),
                expanded = expanded,
                onExpandedChange = { expanded = it }
            )
        }
    }
}

@Composable
private fun CategoryDropdown(
    categories: List<TodoCategory>,
    selectedName: String,
    noneCategoryName: String,
    onCategorySelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit
) {
    val categoryNames = categories.map { it.name }
    
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable { onExpandedChange(!expanded) }
    ) {
        Text(
            text = selectedName,
            style = MaterialTheme.typography.bodyLarge
        )
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = { onExpandedChange(false) }
    ) {
        categoryNames.forEach { name ->
            DropdownMenuItem(
                text = { Text(name) },
                onClick = {
                    onCategorySelected(name)
                    onExpandedChange(false)
                }
            )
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

@Composable
private fun LanguageChip(
    mode: LocaleMode,
    selected: LocaleMode,
    labelRes: Int,
    onUpdate: ((Settings) -> Settings) -> Unit
) {
    FilterChip(
        selected = mode == selected,
        onClick = { onUpdate { it.copy(locale = mode) } },
        label = { Text(stringResource(labelRes)) }
    )
}