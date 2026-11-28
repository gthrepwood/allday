package com.gthrepwood.allday

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gthrepwood.allday.data.LocaleMode
import com.gthrepwood.allday.ui.TodoApp
import java.util.Locale

class MainActivity : ComponentActivity() {
    private companion object {
        private const val PREFS = "settings"
        private const val KEY_LOCALE = "locale"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setLocaleConfig(savedLocale())
        setContent {
            val viewModel: TodoViewModel = viewModel()
            TodoApp(viewModel)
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
        }
        val current = resources.configuration.locale
        if (current.language == target.language) return
        val config = resources.configuration
        config.locale = target
        resources.updateConfiguration(config, resources.displayMetrics)
    }
}
