package com.anwaa.catchapp.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.anwaa.catchapp.capture.CaptureModes
import com.anwaa.catchapp.ui.components.CatchBottomBar
import com.anwaa.catchapp.ui.screens.CaptureSheet
import com.anwaa.catchapp.ui.screens.FocusTimerSheet
import com.anwaa.catchapp.ui.screens.InboxScreen
import com.anwaa.catchapp.ui.screens.NoteDetailScreen
import com.anwaa.catchapp.ui.screens.SearchScreen
import com.anwaa.catchapp.ui.screens.SettingsScreen
import com.anwaa.catchapp.ui.screens.TaskEditorSheet
import com.anwaa.catchapp.ui.screens.TasksScreen
import com.anwaa.catchapp.ui.screens.TodayScreen
import com.anwaa.catchapp.ui.theme.Ink
import com.anwaa.catchapp.ui.theme.Lime
import com.anwaa.catchapp.ui.theme.Paper

@Composable
fun CatchRoot(
    viewModel: CatchViewModel,
    pendingCaptureMode: String?,
    pendingOpenTaskId: Long?,
    onCaptureConsumed: () -> Unit,
    onOpenTaskConsumed: () -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val topLevelRoutes = setOf("today", "inbox", "tasks", "search")
    val showBottomBar = currentRoute in topLevelRoutes
    val snackbarHostState = remember { SnackbarHostState() }

    var captureSheetMode by rememberSaveable { mutableStateOf<String?>(null) }
    val taskEditor by viewModel.taskEditor.collectAsStateWithLifecycle()
    val focusTask by viewModel.focusTask.collectAsStateWithLifecycle()
    val aiState by viewModel.aiSettingsState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.onAppResumed()
        onPauseOrDispose { }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.undoRequests.collect { request ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = request.message,
                actionLabel = request.actionLabel,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) request.onUndo()
        }
    }

    LaunchedEffect(pendingCaptureMode) {
        val mode = pendingCaptureMode
        if (mode != null) {
            captureSheetMode = mode
            onCaptureConsumed()
        }
    }

    LaunchedEffect(pendingOpenTaskId) {
        val taskId = pendingOpenTaskId
        if (taskId != null) {
            viewModel.openTaskEditor(taskId)
            onOpenTaskConsumed()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Paper,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(20.dp),
                    containerColor = Ink,
                    contentColor = Paper,
                    actionColor = Lime,
                    dismissActionContentColor = Paper,
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                CatchBottomBar(
                    currentRoute = currentRoute,
                    onNavigate = { route ->
                        if (route != currentRoute) {
                            navController.navigate(route) {
                                popUpTo("today") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    onCapture = { captureSheetMode = CaptureModes.TEXT },
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "today",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            composable("today") {
                TodayScreen(
                    viewModel = viewModel,
                    onOpenNote = { noteId -> navController.navigate("note/$noteId") },
                    onOpenTask = { taskId -> viewModel.openTaskEditor(taskId) },
                    onOpenSettings = { navController.navigate("settings") },
                    onCapture = { captureSheetMode = CaptureModes.TEXT },
                )
            }
            composable("inbox") {
                InboxScreen(
                    viewModel = viewModel,
                    onOpenNote = { noteId -> navController.navigate("note/$noteId") },
                    onCapture = { captureSheetMode = CaptureModes.TEXT },
                )
            }
            composable("tasks") {
                TasksScreen(
                    viewModel = viewModel,
                    onOpenTask = { taskId -> viewModel.openTaskEditor(taskId) },
                    onAddTask = { viewModel.openNewTask() },
                )
            }
            composable("search") {
                SearchScreen(
                    viewModel = viewModel,
                    onOpenNote = { noteId -> navController.navigate("note/$noteId") },
                    onOpenTask = { taskId -> viewModel.openTaskEditor(taskId) },
                )
            }
            composable("note/{noteId}") { entry ->
                val noteId = entry.arguments?.getString("noteId")?.toLongOrNull() ?: 0L
                NoteDetailScreen(
                    viewModel = viewModel,
                    noteId = noteId,
                    onBack = { navController.popBackStack() },
                    onOpenTask = { taskId -> viewModel.openTaskEditor(taskId) },
                    onSearchLabel = { label ->
                        viewModel.setSearchQuery(label)
                        navController.navigate("search") {
                            popUpTo("today") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
            composable("settings") {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }

    captureSheetMode?.let { mode ->
        CaptureSheet(
            initialMode = mode,
            onDismiss = { captureSheetMode = null },
            onSave = { draft -> viewModel.saveCapture(draft) },
            quietAdjusted = { viewModel.quietAdjusted(it) },
        )
    }

    taskEditor?.let { request ->
        TaskEditorSheet(
            request = request,
            is24Hour = is24Hour,
            onDismiss = { viewModel.dismissTaskEditor() },
            onSave = { title, notes, dueAt, remindAt, recurrence, focusToday, waitingOn, waitingFor ->
                viewModel.saveTask(
                    request = request,
                    title = title,
                    notes = notes,
                    dueAt = dueAt,
                    remindAt = remindAt,
                    recurrence = recurrence,
                    focusToday = focusToday,
                    waitingOn = waitingOn,
                    waitingFor = waitingFor,
                )
            },
            onDelete = { taskId -> viewModel.deleteTask(taskId) },
            quietAdjusted = { viewModel.quietAdjusted(it) },
            aiReady = aiState.isReady,
            onBreakDown = { title, notes, callback ->
                viewModel.breakDownTask(title, notes, callback)
            },
            onStartFocus = { task -> viewModel.startFocusSession(task.id) },
            onPostponeNotToday = { request.task?.let { viewModel.postponeTask(it.id, toWeekend = false) } },
            onPostponeWeekend = { request.task?.let { viewModel.postponeTask(it.id, toWeekend = true) } },
        )
    }

    focusTask?.let { task ->
        FocusTimerSheet(
            task = task,
            onDismiss = { viewModel.dismissFocusSession() },
            onMarkDone = {
                viewModel.completeTask(task.id)
                viewModel.dismissFocusSession()
            },
        )
    }
}
