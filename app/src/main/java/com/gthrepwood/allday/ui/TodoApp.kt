package com.gthrepwood.allday.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.gthrepwood.allday.MainActivity
import com.gthrepwood.allday.R
import com.gthrepwood.allday.SharedContent
import com.gthrepwood.allday.TodoUiState
import com.gthrepwood.allday.TodoViewModel
import com.gthrepwood.allday.sharedTextToTodo
import com.gthrepwood.allday.data.Json
import com.gthrepwood.allday.data.LocaleMode
import com.gthrepwood.allday.data.Settings
import com.gthrepwood.allday.data.Todo
import com.gthrepwood.allday.ui.theme.TodoTheme
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.util.Locale
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

@Composable
fun TodoApp(viewModel: TodoViewModel, mainActivity: MainActivity) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    TodoTheme(themeMode = settings.theme, colorTheme = settings.colorTheme) {
        val navController = rememberNavController()
        val drawerState = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        val context = LocalContext.current
        var sharedContentError by remember { mutableStateOf<String?>(null) }

        // Add items shared into this app from other applications (e.g. a link shared to this app).
        LaunchedEffect(mainActivity) {
            mainActivity.sharedContent.onEach { content ->
                when (content) {
                    is SharedContent.Text -> sharedTextToTodo(content.value)?.let { shared ->
                        viewModel.add(shared.text, notes = shared.notes)
                    }
                    is SharedContent.Unsupported -> {
                        sharedContentError = context.getString(R.string.shared_content_not_text)
                    }
                }
            }.launchIn(this)
        }
        LaunchedEffect(settings.locale) {
            val activity = context as? MainActivity ?: return@LaunchedEffect
            val target = when (settings.locale) {
                LocaleMode.DEVICE_DEFAULT -> Locale.getDefault()
                LocaleMode.EN -> Locale("en", "")
                LocaleMode.HU -> Locale("hu", "")
                LocaleMode.ZH -> Locale("zh", "")
                LocaleMode.FR -> Locale("fr", "")
                LocaleMode.DE -> Locale("de", "")
                LocaleMode.VI -> Locale("vi", "")
            }
            if (activity.resources.configuration.locale.language != target.language) {
                activity.applyLocale(settings.locale)
            }
        }

        var showQr by remember { mutableStateOf(false) }
        var showNotAuth by remember { mutableStateOf(false) }
        var showSearch by remember { mutableStateOf(false) }
        var editTodoId by remember { mutableStateOf<String?>(null) }
        var addError by remember { mutableStateOf<String?>(null) }
        var openAddItem by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            viewModel.addError.collect { message -> addError = message }
            viewModel.notAuthorized.onEach { showNotAuth = true }.launchIn(this)
        }

        LaunchedEffect(mainActivity) {
            mainActivity.addItemRequests.collect { openAddItem = true }
        }

        val settingsExportLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            uri?.let {
                context.contentResolver.openOutputStream(it)?.use { out ->
                    out.write(viewModel.exportSettings().toByteArray())
                }
            }
        }
        val settingsImportLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            uri?.let {
                context.contentResolver.openInputStream(it)?.use { input ->
                    viewModel.importSettings(input.bufferedReader().readText())
                }
            }
        }
        val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
            result.contents?.let(viewModel::applyQr)
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                AppDrawer(
                    onTaskList = {
                        scope.launch { drawerState.close(); navController.navigate("tasklist") }
                    },
                    onSearch = {
                        scope.launch { drawerState.close() }
                        showSearch = true
                    },
                    onAbout = {
                        scope.launch { drawerState.close(); navController.navigate("about") }
                    },
                    onSettings = {
                        scope.launch { drawerState.close(); navController.navigate("settings") }
                    }
                )
            }
        ) {
            NavHost(navController, startDestination = "list") {
                composable("list") {
                    val onAdd = remember(viewModel) { { text: String, notes: String, emoji: String, color: Int -> viewModel.add(text, notes, emoji, color) } }
                    val onToggle = remember(viewModel) { { todo: Todo -> viewModel.toggle(todo) } }
                    val onEdit = remember(viewModel) { { todo: Todo, text: String, notes: String, emoji: String, color: Int -> viewModel.edit(todo, text, notes, emoji, color) } }
                    val onDelete = remember(viewModel) { { id: String -> viewModel.delete(id) } }
                    val onUndoDelete = remember(viewModel) { { viewModel.sync.undoDelete() } }
                    val pendingDeletions by viewModel.sync.pendingDeletions.collectAsStateWithLifecycle()
                    val categories by viewModel.categories.collectAsStateWithLifecycle()
                    TodoListScreen(
                        state = state,
                        listName = settings.list,
                        settings = settings,
                        categories = categories,
                        viewModel = viewModel,
                        onMenu = { scope.launch { drawerState.open() } },
                        onAdd = onAdd,
                        onToggle = onToggle,
                        onEdit = onEdit,
                        onDelete = onDelete,
                        onUndoDelete = onUndoDelete,
                        pendingDeletions = pendingDeletions,
                        onRefresh = { viewModel.refresh() },
                        editTodoId = editTodoId,
                        onEditConsumed = { editTodoId = null },
                        onUpdateSettings = { viewModel.updateSettings(it) },
                        onEditNavigate = { todoId -> navController.navigate("edit/$todoId") },
                        onShare = { shareList(viewModel.exportJson(), context, settings.list) },
                        onSearch = { showSearch = true },
                        openAddItem = openAddItem,
                        onAddItemRequestConsumed = { openAddItem = false }
                    )
                }
                composable("edit/{todoId}") { backStackEntry ->
                    val todoId = backStackEntry.arguments?.getString("todoId") ?: ""
                    val todo = state.todos.find { it.id == todoId }
                    if (todo != null) {
                        EditTodoScreen(
                            todo = todo,
                            onSave = { updated ->
                                viewModel.edit(updated, updated.text, updated.notes, updated.emoji, updated.color)
                                navController.popBackStack()
                            },
                            onCancel = { navController.popBackStack() }
                        )
                    }
                }
composable("settings") {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val isAuthorized by viewModel.isAuthorized.collectAsStateWithLifecycle()
    SettingsScreen(settings, categories, { navController.popBackStack() }, viewModel::updateSettings, onGoogleSignIn = { account ->
        val idToken = account.idToken ?: ""
        val email = account.email ?: ""
        viewModel.updateSettings { it.copy(
            googleIdToken = idToken,
            loginName = if (email.isNotBlank()) email else it.loginName
        )}
    }, onLogout = {
        viewModel.logout()
    }, onSave = { settingsExportLauncher.launch("settings.json") },
    onRestore = { settingsImportLauncher.launch(arrayOf("application/json", "*/*")) },
    onScanQr = { scanLauncher.launch(
        ScanOptions()
            .setPrompt(context.getString(R.string.scan_prompt))
            .setBeepEnabled(false)
            .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            .setOrientationLocked(false)
    ) },
    onShowQr = { showQr = true },
    isAuthorized = isAuthorized)
}
composable("tasklist") {
    TaskListScreen(
        onAuthorizeClick = { navController.navigate("authorize") },
        onShare = { shareList(viewModel.exportJson(), context, settings.list) },
        onRemoveCompleted = { viewModel.removeCompleted(); scope.launch { navController.popBackStack() } },
        showCompleted = settings.showCompleted,
        onToggleShowCompleted = { viewModel.updateSettings { it.copy(showCompleted = !it.showCompleted) } },
        onBack = { navController.popBackStack() },
        viewModel = viewModel,
        settings = settings
    )
}
composable("authorize") {
    AuthorizationScreen(
        onBack = { navController.popBackStack() },
        viewModel = viewModel,
        settings = settings
    )
}
                composable("about") {
                        val serverVersion by viewModel.serverVersion.collectAsStateWithLifecycle()
                        val webUrl by viewModel.webUrl.collectAsStateWithLifecycle()
                        AboutScreen({ navController.popBackStack() }, serverVersion, webUrl)
                    }
            }
        }

        if (showQr) {
            SettingsQrDialog(settings) { showQr = false }
        }

        if (showSearch) {
            SearchDialog(
                todos = state.todos,
                onOpen = { todo ->
                    showSearch = false
                    if (todo.done && !settings.showCompleted) {
                        viewModel.updateSettings { it.copy(showCompleted = true) }
                    }
                    editTodoId = todo.id
                },
                onDismiss = { showSearch = false }
            )
        }

        addError?.let { message ->
            AlertDialog(
                onDismissRequest = { addError = null },
                confirmButton = {
                    FilledTonalButton(onClick = { addError = null }) {
                        Text(stringResource(R.string.ok))
                    }
                },
                title = { Text(stringResource(R.string.add_error_title)) },
                text = { Text(message) }
            )
        }

        if (showNotAuth) {
            AlertDialog(
                onDismissRequest = { showNotAuth = false },
                confirmButton = {
                    FilledTonalButton(onClick = { showNotAuth = false }) {
                        Text(stringResource(R.string.ok))
                    }
                },
                title = { Text(stringResource(R.string.not_authorized_title)) },
                text = { Text(stringResource(R.string.not_authorized_message)) }
            )
        }
        sharedContentError?.let { message ->
            AlertDialog(
                onDismissRequest = { sharedContentError = null },
                confirmButton = {
                    FilledTonalButton(onClick = { sharedContentError = null }) {
                        Text(stringResource(R.string.ok))
                    }
                },
                title = { Text(stringResource(R.string.shared_content_error_title)) },
                text = { Text(message) }
            )
        }
    }
}

private fun shareList(jsonText: String, context: android.content.Context, listName: String) {
    val formatted = formatTodoList(jsonText, listName)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Todo list: $listName")
        putExtra(Intent.EXTRA_TEXT, formatted)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.menu_share)))
}

private fun formatTodoList(jsonText: String, listName: String): String {
    val sb = StringBuilder()
    sb.append("📋 $listName\n\n")
    try {
        val array = org.json.JSONArray(jsonText)
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val text = obj.optString("text", "")
            val emoji = obj.optString("emoji", "")
            val done = obj.optBoolean("done", false)
            val notes = obj.optString("notes", "")
            val created = obj.optLong("created", 0)
            
            val line = StringBuilder()
            line.append("${i + 1}. ")
            if (emoji.isNotBlank()) line.append("$emoji ")
            line.append(text)
            if (done) line.append(" ✓")
            if (notes.isNotBlank()) line.append(" · $notes")
            if (created > 0) {
                val date = java.text.SimpleDateFormat("MM/dd/yyyy", Locale.getDefault()).format(java.util.Date(created))
                line.append(" · $date")
            }
            sb.appendLine(line.toString())
        }
    } catch (e: Exception) {
        sb.append("Error formatting list")
    }
    return sb.toString()
}
