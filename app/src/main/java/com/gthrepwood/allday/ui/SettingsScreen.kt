package com.gthrepwood.allday.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gthrepwood.allday.R
import com.gthrepwood.allday.data.ColorTheme
import com.gthrepwood.allday.data.Json
import com.gthrepwood.allday.data.LocaleMode
import com.gthrepwood.allday.ui.theme.emoji
import com.gthrepwood.allday.ui.theme.palette
import com.gthrepwood.allday.data.Settings
import com.gthrepwood.allday.data.SortOrder
import com.gthrepwood.allday.data.ThemeMode
import com.gthrepwood.allday.data.TodoCategory
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: Settings,
    categories: List<TodoCategory>,
    onBack: () -> Unit,
    onUpdate: ((Settings) -> Settings) -> Unit,
    onGoogleSignIn: (GoogleSignInAccount) -> Unit,
    onLogout: () -> Unit,
    onSave: () -> Unit,
    onRestore: () -> Unit,
    onScanQr: () -> Unit,
    onShowQr: () -> Unit,
    isAuthorized: Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    var showLoggedOutDialog by remember { mutableStateOf(false) }
    var showSavedDialog by remember { mutableStateOf(false) }
    var signInSteps by remember { mutableStateOf<List<String>>(emptyList()) }
    var showStepsDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val selectedCategoryName = settings.todoCategory.takeIf { it.isNotBlank() } ?: stringResource(R.string.todo_category_none)
    val noneCategoryName = stringResource(R.string.todo_category_none)

    // Local state for editing - only saved when Save is clicked
    var wsUrl by remember { mutableStateOf(settings.wsUrl) }
    var loginName by remember { mutableStateOf(settings.loginName) }
    var password by remember { mutableStateOf(settings.password) }
    var sortOrder by remember { mutableStateOf(settings.sortOrder) }
    var theme by remember { mutableStateOf(settings.theme) }
    var colorTheme by remember { mutableStateOf(settings.colorTheme) }
    var locale by remember { mutableStateOf(settings.locale) }
    var todoCategory by remember { mutableStateOf(settings.todoCategory) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val googleSignInClient = remember(context, settings.googleClientId) {
        val builder = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
        if (settings.googleClientId.isNotBlank()) {
            builder.requestIdToken(settings.googleClientId)
        }
        GoogleSignIn.getClient(context, builder.build())
    }

    val signInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        showStepsDialog = false
        if (result.data != null) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account: GoogleSignInAccount = task.getResult(ApiException::class.java)
                    ?: throw IllegalStateException("Google sign-in returned no account")
                val idToken = account.idToken
                    ?: throw IllegalStateException("Google account has no ID token")
                signInSteps = listOf(
                    "✓ Google Sign-In started",
                    "✓ Google account selected: ${account.email ?: "unknown"}",
                    "✓ ID token received (${idToken.length} chars)",
                    "✓ Signed in successfully"
                )
                showStepsDialog = true
                onGoogleSignIn(account)
            } catch (e: ApiException) {
                val detail = "GoogleSignIn ApiException: status code ${e.statusCode}${e.message?.let { " - $it" } ?: ""}"
                signInSteps = listOf(
                    "✗ Google Sign-In failed",
                    "✗ ${e.message ?: "Unknown error"}",
                    "✗ ApiException status code: ${e.statusCode}"
                )
                errorMessage = detail
                showStepsDialog = true
            } catch (e: Exception) {
                val detail = "Google sign-in failed: ${e.message ?: e.toString()}"
                signInSteps = listOf(
                    "✗ Google Sign-In failed",
                    "✗ ${e.message ?: e.toString()}"
                )
                errorMessage = detail
                showStepsDialog = true
            }
        } else {
            val detail = "Google Sign-In did not complete: resultCode=${result.resultCode} data=null"
            signInSteps = listOf(
                "✗ Google Sign-In failed",
                "✗ resultCode=${result.resultCode} data=null"
            )
            errorMessage = detail
            showStepsDialog = true
        }
    }

    val startSignIn = {
        errorMessage = null
        signInSteps = listOf("⏳ Google Sign-In started")
        showStepsDialog = true
        scope.launch {
            runCatching { googleSignInClient.signOut() }
            signInLauncher.launch(googleSignInClient.signInIntent)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.menu_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                },
                actions = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                // Cancel - revert to original values
                                wsUrl = settings.wsUrl
                                loginName = settings.loginName
                                password = settings.password
                                sortOrder = settings.sortOrder
                                theme = settings.theme
                                colorTheme = settings.colorTheme
                                locale = settings.locale
                                todoCategory = settings.todoCategory
                                onBack()
                            },
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Text(stringResource(R.string.cancel))
                        }
                        Button(
                            onClick = {
                                // Save - apply all changes
                                onUpdate { current ->
                                    current.copy(
                                        wsUrl = wsUrl,
                                        loginName = loginName,
                                        password = password,
                                        sortOrder = sortOrder,
                                        theme = theme,
                                        colorTheme = colorTheme,
                                        locale = locale,
                                        todoCategory = todoCategory,
                                        googleIdToken = "",
                                        googleClientId = settings.googleClientId
                                    )
                                }
                                showSavedDialog = true
                            }
                        ) {
                            Text(stringResource(R.string.save))
                        }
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
            SectionHeader(stringResource(R.string.section_login))
            OutlinedTextField(
                value = wsUrl,
                onValueChange = { wsUrl = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.ws_url)) },
                placeholder = { Text(stringResource(R.string.ws_url_placeholder)) }
            )
            OutlinedTextField(
                value = loginName,
                onValueChange = { loginName = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                readOnly = settings.googleIdToken.isNotBlank(),
                label = { Text(stringResource(R.string.login_name)) }
            )
            if (settings.googleIdToken.isBlank()) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.password)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
            }

            SectionHeader(stringResource(R.string.section_google_sign_in))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { startSignIn() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.google_sign_in_button))
                    }
                    if (settings.googleIdToken.isNotBlank()) {
                        Button(
                            onClick = {
                                onLogout()
                                loginName = ""
                                password = ""
                                showLoggedOutDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.log_out))
                        }
                    }
                }
                if (settings.googleIdToken.isNotBlank()) {
                    Text(
                        text = context.getString(R.string.google_sign_in) + " ✓",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (settings.googleClientId.isBlank()) {
                    Text(
                        text = stringResource(R.string.google_client_id_missing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                errorMessage?.let { error ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "❌",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = stringResource(R.string.google_sign_in_error),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            SectionHeader(stringResource(R.string.section_order))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SortChip(SortOrder.NAME, sortOrder, R.string.sort_name) { sortOrder = it }
                SortChip(SortOrder.ADDED_AT, sortOrder, R.string.sort_added_at) { sortOrder = it }
            }

            SectionHeader(stringResource(R.string.section_appearance))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeChip(ThemeMode.SYSTEM, theme, R.string.theme_system) { theme = it }
                ThemeChip(ThemeMode.LIGHT, theme, R.string.theme_light) { theme = it }
                ThemeChip(ThemeMode.DARK, theme, R.string.theme_dark) { theme = it }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ColorThemeChip(ColorTheme.BLACK, colorTheme) { colorTheme = it }
                ColorThemeChip(ColorTheme.PURPLE, colorTheme) { colorTheme = it }
                ColorThemeChip(ColorTheme.BLUE, colorTheme) { colorTheme = it }
                ColorThemeChip(ColorTheme.GREEN, colorTheme) { colorTheme = it }
                ColorThemeChip(ColorTheme.PINK, colorTheme) { colorTheme = it }
                ColorThemeChip(ColorTheme.ORANGE, colorTheme) { colorTheme = it }
                ColorThemeChip(ColorTheme.TEAL, colorTheme) { colorTheme = it }
                ColorThemeChip(ColorTheme.INDIGO, colorTheme) { colorTheme = it }
                ColorThemeChip(ColorTheme.RED, colorTheme) { colorTheme = it }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LanguageChip(LocaleMode.DEVICE_DEFAULT, locale, R.string.language_device_default) { locale = it }
                LanguageChip(LocaleMode.EN, locale, R.string.language_en) { locale = it }
                LanguageChip(LocaleMode.HU, locale, R.string.language_hu) { locale = it }
                LanguageChip(LocaleMode.ZH, locale, R.string.language_zh) { locale = it }
            }

            SectionHeader(stringResource(R.string.section_categories))
            CategoryDropdown(
                categories = categories,
                selectedName = todoCategory.takeIf { it.isNotBlank() } ?: noneCategoryName,
                noneCategoryName = noneCategoryName,
                onCategorySelected = { categoryName ->
                    todoCategory = if (categoryName == noneCategoryName) "" else categoryName
                },
                modifier = Modifier.fillMaxWidth(),
                expanded = expanded,
                onExpandedChange = { expanded = it }
            )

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
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.menu_qr)) },
                        leadingContent = { Icon(Icons.Default.QrCodeScanner, contentDescription = null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onScanQr)
                    )
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.menu_show_qr)) },
                        leadingContent = { Icon(Icons.Default.QrCode, contentDescription = null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onShowQr)
                    )
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.menu_save)) },
                        leadingContent = { Icon(Icons.Default.Save, contentDescription = null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onSave)
                    )
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.menu_restore)) },
                        leadingContent = { Icon(Icons.Default.Restore, contentDescription = null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onRestore)
                    )
                }
            }

            if (showLoggedOutDialog) {
                AlertDialog(
                    onDismissRequest = { showLoggedOutDialog = false },
                    confirmButton = {
                        FilledTonalButton(onClick = { showLoggedOutDialog = false }) {
                            Text(stringResource(R.string.ok))
                        }
                    },
                    title = { Text(stringResource(R.string.logged_out_title)) },
                    text = { Text(stringResource(R.string.logged_out_message)) }
                )
            }

            if (showSavedDialog) {
                AlertDialog(
                    onDismissRequest = { showSavedDialog = false; onBack() },
                    confirmButton = {
                        FilledTonalButton(onClick = { showSavedDialog = false; onBack() }) {
                            Text(stringResource(R.string.ok))
                        }
                    },
                    title = { Text(stringResource(R.string.menu_save)) },
                    text = { Text(stringResource(R.string.settings_saved)) }
                )
            }

            if (showStepsDialog && signInSteps.isNotEmpty()) {
                val hasFailed = signInSteps.any { it.startsWith("✗") }
                val allSucceeded = signInSteps.all { it.startsWith("✓") }
                AlertDialog(
                    onDismissRequest = { showStepsDialog = false },
                    title = {
                        Text(
                            text = if (allSucceeded) stringResource(R.string.google_sign_in_success)
                            else if (hasFailed) stringResource(R.string.google_sign_in_failed)
                            else stringResource(R.string.google_sign_in_cancelled),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (allSucceeded) MaterialTheme.colorScheme.primary
                            else if (hasFailed) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    text = {
                        Column(
                            modifier = Modifier.padding(16.dp).fillMaxWidth().width(320.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            signInSteps.forEach { step ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    when {
                                        step.startsWith("✓") -> {
                                            Text(
                                                text = "✓",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        step.startsWith("✗") -> {
                                            Text(
                                                text = "✗",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                        else -> {
                                            Text(
                                                text = "ℹ️",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = stripMarker(step),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showStepsDialog = false }) {
                            Text(stringResource(R.string.ok))
                        }
                    }
                )
            }
        }
    }
}

private fun stripMarker(step: String): String =
    if (step.startsWith("✓ ")) step.substring(2)
    else if (step.startsWith("✗ ")) step.substring(2)
    else if (step.startsWith("ℹ️ ")) step.substring(2)
    else if (step.startsWith("⏳ ")) step.substring(2)
    else step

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
    onSelect: (SortOrder) -> Unit
) {
    FilterChip(
        selected = order == selected,
        onClick = { onSelect(order) },
        label = { Text(stringResource(labelRes)) }
    )
}

@Composable
private fun ThemeChip(
    mode: ThemeMode,
    selected: ThemeMode,
    labelRes: Int,
    onSelect: (ThemeMode) -> Unit
) {
    FilterChip(
        selected = mode == selected,
        onClick = { onSelect(mode) },
        label = { Text(stringResource(labelRes)) }
    )
}

@Composable
private fun ColorThemeChip(
    mode: ColorTheme,
    selected: ColorTheme,
    onSelect: (ColorTheme) -> Unit
) {
    val activeColor = if (mode == selected) mode.palette().lightPrimary else MaterialTheme.colorScheme.surfaceContainerHighest
    Box(
        modifier = Modifier
            .width(44.dp)
            .height(44.dp)
            .background(activeColor)
            .clickable(onClick = { onSelect(mode) }),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = mode.emoji(),
            fontSize = 24.sp,
            color = if (mode == selected) Color.White else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun LanguageChip(
    mode: LocaleMode,
    selected: LocaleMode,
    labelRes: Int,
    onSelect: (LocaleMode) -> Unit
) {
    FilterChip(
        selected = mode == selected,
        onClick = { onSelect(mode) },
        label = { Text(stringResource(labelRes)) }
    )
}