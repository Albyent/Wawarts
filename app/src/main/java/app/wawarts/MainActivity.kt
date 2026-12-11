package app.wawarts

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.wawarts.platform.ReminderScheduler
import app.wawarts.ui.WawartsApp
import app.wawarts.ui.WawartsViewModel
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as WawartsApplication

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
                            hourOfDay = settings.reminderHour
                        )
                    }
                }
            }
        }

        setContent {
            val vm: WawartsViewModel = viewModel(factory = WawartsViewModel.Factory(app.repository))
            WawartsApp(viewModel = vm)
        }
    }
}
