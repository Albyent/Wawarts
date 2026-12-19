package app.wawarts

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.wawarts.platform.ReminderScheduler
import app.wawarts.ui.WawartsApp
import app.wawarts.ui.WawartsViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private val incomingShortcut = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as WawartsApplication

        if (savedInstanceState == null) {
            extractShortcutAction(intent)?.let { incomingShortcut.value = it }
        }

        var lastPrivacyBlur: Boolean? = null
        var lastReminderConfig: Pair<Boolean, Int>? = null
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                app.repository.settingsFlow.collect { settings ->
                    if (lastPrivacyBlur != settings.recentsPrivacyBlur) {
                        lastPrivacyBlur = settings.recentsPrivacyBlur
                        if (settings.recentsPrivacyBlur) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        }
                    }

                    val reminderConfig = settings.remindersEnabled to settings.reminderHour
                    if (lastReminderConfig != reminderConfig) {
                        lastReminderConfig = reminderConfig
                        ReminderScheduler.syncSchedule(
                            context = this@MainActivity,
                            enabled = settings.remindersEnabled,
                            hourOfDay = settings.reminderHour,
                            forceUpdate = false
                        )
                    }
                }
            }
        }

        setContent {
            val vm: WawartsViewModel = viewModel(factory = WawartsViewModel.Factory(app, app.repository))
            val shortcutAction by incomingShortcut.collectAsState()
            LaunchedEffect(shortcutAction) {
                val action = shortcutAction
                if (!action.isNullOrBlank()) {
                    vm.triggerShortcut(action)
                    incomingShortcut.value = null
                }
            }
            WawartsApp(viewModel = vm)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractShortcutAction(intent)?.let { incomingShortcut.value = it }
    }

    private fun extractShortcutAction(intent: Intent?): String? {
        return intent?.getStringExtra(EXTRA_SHORTCUT)?.trim()?.takeIf { it.isNotEmpty() }
    }

    companion object {
        const val EXTRA_SHORTCUT = "wawarts_shortcut"
    }
}
