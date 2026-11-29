package com.gthrepwood.allday.ui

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
        var sharedText by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(Unit) {
            val text = mainActivity.consumeSharedText()
            if (text != null) sharedText = text
        }
        LaunchedEffect(sharedText) {
            val text = sharedText
            if (text.isNullOrBlank()) return@LaunchedEffect
            viewModel.add(text.trim())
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

        var showQr by remember { mutableStateOf(false) }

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
                        onRefresh = { viewModel.refresh() }
                    )
                }
                composable("settings") {
                    val categories by viewModel.categories.collectAsStateWithLifecycle()
                    SettingsScreen(settings, categories, { navController.popBackStack() }, viewModel::updateSettings)
                }
composable("about") {
                        val serverVersion by viewModel.serverVersion.collectAsStateWithLifecycle()
                        AboutScreen({ navController.popBackStack() }, serverVersion)
                    }
            }
        }

        if (showQr) {
            SettingsQrDialog(settings) { showQr = false }
        }
    }
}