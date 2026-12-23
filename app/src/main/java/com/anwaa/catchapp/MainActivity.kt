package com.anwaa.catchapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anwaa.catchapp.capture.CaptureModes
import com.anwaa.catchapp.ui.CatchRoot
import com.anwaa.catchapp.ui.CatchViewModel
import com.anwaa.catchapp.ui.theme.CatchTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val pendingCapture = MutableStateFlow<String?>(null)
    private val pendingOpenTask = MutableStateFlow<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        val app = application as CatchApp
        setContent {
            CatchTheme {
                val viewModel: CatchViewModel = viewModel(
                    factory = CatchViewModel.factory(
                        app.repository,
                        app.prefs,
                        app.aiSettings,
                        app.applicationContext,
                    ),
                )
                val captureMode by pendingCapture.collectAsStateWithLifecycle()
                val openTaskId by pendingOpenTask.collectAsStateWithLifecycle()
                CatchRoot(
                    viewModel = viewModel,
                    pendingCaptureMode = captureMode,
                    pendingOpenTaskId = openTaskId,
                    onCaptureConsumed = { pendingCapture.value = null },
                    onOpenTaskConsumed = { pendingOpenTask.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val openTaskId = intent.getLongExtra(EXTRA_OPEN_TASK_ID, -1L)
        if (openTaskId > 0) pendingOpenTask.value = openTaskId
        if (intent.getBooleanExtra(EXTRA_OPEN_CAPTURE, false)) {
            pendingCapture.value = intent.getStringExtra(EXTRA_CAPTURE_MODE) ?: CaptureModes.TEXT
        }
        intent.removeExtra(EXTRA_OPEN_TASK_ID)
        intent.removeExtra(EXTRA_OPEN_CAPTURE)
        intent.removeExtra(EXTRA_CAPTURE_MODE)
    }

    companion object {
        const val EXTRA_OPEN_TASK_ID = "open_task_id"
        const val EXTRA_OPEN_CAPTURE = "open_capture"
        const val EXTRA_CAPTURE_MODE = "capture_mode"

        fun captureIntent(context: Context, mode: String): Intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_CAPTURE, true)
                putExtra(EXTRA_CAPTURE_MODE, mode)
            }
    }
}
