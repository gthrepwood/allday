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
        const val ACTION_ADD_ITEM = "com.gthrepwood.allday.action.ADD_ITEM"
    }

    private val sharedContentFlow = MutableSharedFlow<SharedContent>(replay = 1, extraBufferCapacity = 10)
    private val addItemRequestFlow = MutableSharedFlow<Unit>(replay = 1, extraBufferCapacity = 1)

    /** Flow of content shared into this app from other applications. */
    val sharedContent: SharedFlow<SharedContent> = sharedContentFlow

    /** Emits when the launcher shortcut requests the add-item editor. */
    val addItemRequests: SharedFlow<Unit> = addItemRequestFlow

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
        if (action == ACTION_ADD_ITEM) {
            addItemRequestFlow.tryEmit(Unit)
            return
        }
        if (action == Intent.ACTION_SEND || action == Intent.ACTION_SEND_MULTIPLE || action == Intent.ACTION_VIEW) {
            val hasNonTextPayload = intent.hasExtra(Intent.EXTRA_STREAM) ||
                (action == Intent.ACTION_SEND_MULTIPLE && !intent.hasExtra(Intent.EXTRA_TEXT))
            val text = if (hasNonTextPayload) null else {
                intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                    ?: if (intent.type?.startsWith("text/") == true) {
                        intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString()
                    } else null
                    ?: if (action == Intent.ACTION_VIEW) intent.data?.toString() else null
            }
            if (!text.isNullOrBlank()) {
                sharedContentFlow.tryEmit(SharedContent.Text(text))
            } else {
                sharedContentFlow.tryEmit(SharedContent.Unsupported(intent.type))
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
