package com.gthrepwood.allday

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gthrepwood.allday.data.LocaleMode
import com.gthrepwood.allday.ui.TodoApp
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import java.util.Locale

class MainActivity : ComponentActivity() {
    private companion object {
        private const val PREFS = "settings"
        private const val KEY_LOCALE = "locale"
    }

    private val sharedTextFlow = MutableSharedFlow<String>(extraBufferCapacity = 10)

    /** Flow of texts shared into this app from other applications. */
    val sharedTexts: SharedFlow<String> = sharedTextFlow

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setLocaleConfig(savedLocale())
        handleIntent(intent)
        setContent {
            val viewModel: TodoViewModel = viewModel()
            TodoApp(viewModel, this)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_SEND || action == Intent.ACTION_SEND_MULTIPLE || action == Intent.ACTION_VIEW) {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                ?: intent.getStringExtra(Intent.EXTRA_SUBJECT)
                ?: intent.data?.toString()
            if (!text.isNullOrBlank()) {
                sharedTextFlow.tryEmit(text)
            }
        }
    }

    private fun savedLocale(): LocaleMode {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        return runCatching {
            LocaleMode.valueOf(prefs.getString(KEY_LOCALE, null) ?: "DEVICE_DEFAULT")
        }.getOrDefault(LocaleMode.DEVICE_DEFAULT)
    }

    fun applyLocale(mode: LocaleMode) {
        setLocaleConfig(mode)
        recreate()
    }

    private fun setLocaleConfig(mode: LocaleMode) {
        val target = when (mode) {
            LocaleMode.DEVICE_DEFAULT -> Locale.getDefault()
            LocaleMode.EN -> Locale("en", "")
            LocaleMode.HU -> Locale("hu", "")
            LocaleMode.ZH -> Locale("zh", "")
            LocaleMode.FR -> Locale("fr", "")
            LocaleMode.DE -> Locale("de", "")
            LocaleMode.VI -> Locale("vi", "")
        }
        val current = resources.configuration.locale
        if (current.language == target.language) return
        val config = resources.configuration
        config.locale = target
        resources.updateConfiguration(config, resources.displayMetrics)
    }
}
