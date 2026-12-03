package com.gthrepwood.allday.ui

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.gthrepwood.allday.MainActivity
import com.gthrepwood.allday.R
import com.gthrepwood.allday.TodoUiState
import com.gthrepwood.allday.TodoViewModel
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
    TodoTheme(themeMode = settings.theme) {
        val navController = rememberNavController()
        val drawerState = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        val context = LocalContext.current

        // Add items shared into this app from other applications (e.g. a link shared to this app).
        LaunchedEffect(mainActivity) {
            mainActivity.sharedTexts.onEach { text ->
                viewModel.add(text.trim())
            }.launchIn(this)
        }
        LaunchedEffect(settings.locale) {
            val activity = context as? MainActivity ?: return@LaunchedEffect
            val target = when (settings.locale) {
                LocaleMode.DEVICE_DEFAULT -> Locale.getDefault()
                LocaleMode.EN -> Locale("en", "")
                LocaleMode.HU -> Locale("hu", "")
                LocaleMode.ZH -> Locale("zh", "")
            }
            if (activity.resources.configuration.locale.language != target.language) {
                activity.applyLocale(settings.locale)
            }
        }

        // Redirect to Google login when not logged in and we are at the list (start) destination.
        val isLoggedIn by viewModel.isLoggedIn.collectAsStateWithLifecycle()
        var currentRoute by remember { mutableStateOf(navController.currentBackStackEntry?.destination?.route ?: "") }
        LaunchedEffect(Unit) {
            navController.addOnDestinationChangedListener { _, _, _ ->
                currentRoute = navController.currentBackStackEntry?.destination?.route ?: ""
            }
        }
        LaunchedEffect(isLoggedIn, currentRoute) {
            if (!isLoggedIn && currentRoute == "list") {
                navController.navigate("login")
            }
        }

        var showQr by remember { mutableStateOf(false) }
        var showSearch by remember { mutableStateOf(false) }
        var editTodoId by remember { mutableStateOf<String?>(null) }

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

        LaunchedEffect(Unit) {
            viewModel.wsEvents.collect { event ->
                val text = "WS: ${event.action} ${event.datastore}/${event.key}"
                Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            }
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                AppDrawer(
                    onSave = {
                        scope.launch { drawerState.close() }
                        settingsExportLauncher.launch("settings.json")
                    },
                    onRestore = {
                        scope.launch { drawerState.close() }
                        settingsImportLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    onScanQr = {
                        scope.launch { drawerState.close() }
                        scanLauncher.launch(
                            ScanOptions()
                                .setPrompt(context.getString(R.string.scan_prompt))
                                .setBeepEnabled(false)
                                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                .setOrientationLocked(false)
                        )
                    },
                    onShowQr = {
                        scope.launch { drawerState.close() }
                        showQr = true
                    },
                    onRemoveCompleted = {
                        scope.launch { drawerState.close() }
                        viewModel.removeCompleted()
                    },
                    onToggleShowCompleted = {
                        scope.launch { drawerState.close() }
                        viewModel.updateSettings { it.copy(showCompleted = !it.showCompleted) }
                    },
                    showCompleted = settings.showCompleted,
                    onShare = {
                        scope.launch { drawerState.close() }
                        shareList(viewModel.exportJson(), context, settings.list)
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
                    val onUndoDelete = remember(viewModel) { { viewModel.undoDelete() } }
                    val pendingDeletions by viewModel.pendingDeletions.collectAsStateWithLifecycle()
                    val categories by viewModel.categories.collectAsStateWithLifecycle()
                    TodoListScreen(
                        state = state,
                        listName = settings.list,
                        settings = settings,
                        categories = categories,
                        onMenu = { scope.launch { drawerState.open() } },
                        onAdd = onAdd,
                        onToggle = onToggle,
                        onEdit = onEdit,
                        onDelete = onDelete,
                        onUndoDelete = onUndoDelete,
                        pendingDeletions = pendingDeletions,
                        onRefresh = { viewModel.refresh() },
                        editTodoId = editTodoId,
                        onEditConsumed = { editTodoId = null }
                    )
                }
composable("settings") {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    SettingsScreen(settings, categories, { navController.popBackStack() }, viewModel::updateSettings) {
        navController.navigate("login")
    }
}
composable("login") {
    val settingsSnapshot by viewModel.settings.collectAsStateWithLifecycle()
    GoogleLoginScreen(
        googleClientId = settingsSnapshot.googleClientId,
        onLoginSuccess = { account ->
            val idToken = account.idToken ?: ""
            val email = account.email ?: ""
            viewModel.updateSettings { it.copy(
                googleIdToken = idToken,
                loginName = if (email.isNotBlank()) email else it.loginName
            )}
            navController.popBackStack()
        },
        onLoginError = { error ->
            android.util.Log.e("TodoApp", "Google login error: $error")
        },
        onBack = { navController.popBackStack() }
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