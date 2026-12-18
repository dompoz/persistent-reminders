package com.pinktakhyper.persist.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner as LifecycleOwnerLocal
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pinktakhyper.persist.BuildConfig
import com.pinktakhyper.persist.PersistApp
import com.pinktakhyper.persist.data.Settings
import com.pinktakhyper.persist.ui.common.DatePickerSheet
import com.pinktakhyper.persist.ui.editor.EditorScreen
import com.pinktakhyper.persist.ui.editor.EditorViewModel
import com.pinktakhyper.persist.ui.onboarding.OnboardingScreen
import com.pinktakhyper.persist.ui.onboarding.OnboardingViewModel
import com.pinktakhyper.persist.ui.settings.SettingsScreen
import com.pinktakhyper.persist.ui.setup.SetupChecks
import com.pinktakhyper.persist.ui.setup.SetupScreen
import com.pinktakhyper.persist.domain.Task
import com.pinktakhyper.persist.ui.tasks.DeleteTasksDialog
import com.pinktakhyper.persist.ui.tasks.TaskSelectionActions
import com.pinktakhyper.persist.ui.tasks.TaskSelectionBar
import com.pinktakhyper.persist.ui.tasks.TasksScreen
import com.pinktakhyper.persist.ui.tasks.rememberTaskSelection
import com.pinktakhyper.persist.ui.tasks.stateChangeMessage
import com.pinktakhyper.persist.ui.today.ReminderSheet
import com.pinktakhyper.persist.ui.today.SheetActions
import com.pinktakhyper.persist.ui.today.TodayActions
import com.pinktakhyper.persist.ui.today.TodayScreen
import com.pinktakhyper.persist.ui.today.TodayViewModel
import com.pinktakhyper.persist.ui.theme.Band
import kotlinx.coroutines.launch

private object Routes {
    const val TODAY = "today"
    const val TASKS = "tasks"
    const val SETTINGS = "settings"
    const val SETUP = "setup"
    const val WELCOME = "welcome?replay={replay}"
    fun welcome(replay: Boolean) = "welcome?replay=$replay"
    const val EDIT = "edit/{taskId}"
    fun edit(id: Long) = "edit/$id"
}

@Composable
fun PersistRoot(app: PersistApp, openReminder: Long?, onReminderOpened: () -> Unit) {
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settings by app.settings.settings.collectAsState(initial = null)
    val tasks by app.repository.tasks.collectAsState(initial = null)
    val todayVm: TodayViewModel = viewModel()
    val todayState by todayVm.state.collectAsState()
    var sheetFor by rememberSaveable { mutableStateOf<Long?>(null) }
    var pickDay by remember { mutableStateOf(false) }
    var setupStatus by remember { mutableStateOf(SetupChecks.status(context)) }
    val snackbar = remember { SnackbarHostState() }
    val selection = rememberTaskSelection()
    var confirmDelete by remember { mutableStateOf<List<Task>?>(null) }
    val selectionActions = TaskSelectionActions(
        onSetState = { picked, state ->
            selection.clear()
            scope.launch {
                val before = app.repository.setStates(picked.map { it.id }, state)
                val from = before.map { it.state }.distinct().singleOrNull()
                val result = snackbar.showSnackbar(
                    stateChangeMessage(picked, state, from),
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) app.repository.restoreStates(before)
            }
        },
        onAskDelete = { confirmDelete = it },
        onDuplicate = { task -> selection.clear(); scope.launch { app.repository.duplicate(task.id) } },
        onEdit = { task -> selection.clear(); nav.navigate(Routes.edit(task.id)) },
    )

    val lifecycleOwner = LifecycleOwnerLocal.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            setupStatus = SetupChecks.status(context)
        }
    }
    LaunchedEffect(openReminder) {
        if (openReminder != null) {
            nav.navigate(Routes.TODAY) { popUpTo(Routes.TODAY) { inclusive = true } }
            todayVm.selectDay(null)
            sheetFor = openReminder
            onReminderOpened()
        }
    }
    LaunchedEffect(settings != null) {
        val loaded = settings ?: return@LaunchedEffect
        when {
            !loaded.setupSeen && !loaded.onboardingSeen -> nav.navigate(Routes.welcome(replay = false))
            !loaded.setupSeen -> nav.navigate(Routes.SETUP)
        }
    }

    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val topLevel = route == null || route in setOf(Routes.TODAY, Routes.TASKS, Routes.SETTINGS)
    val selecting = route == Routes.TASKS && selection.active
    LaunchedEffect(route) { if (route != Routes.TASKS) selection.clear() }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (selecting) {
                val picked = tasks.orEmpty().filter { it.id in selection }
                TaskSelectionBar(picked, selectionActions)
            } else if (topLevel) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    listOf(
                        Triple(Routes.TODAY, "Today", Icons.Rounded.CalendarToday),
                        Triple(Routes.TASKS, "Tasks", Icons.Rounded.Checklist),
                        Triple(Routes.SETTINGS, "Settings", Icons.Rounded.Settings),
                    ).forEach { (r, label, icon) ->
                        NavigationBarItem(
                            selected = route == r || (route == null && r == Routes.TODAY),
                            onClick = {
                                if (r == Routes.TODAY && route == Routes.TODAY) todayVm.selectDay(null)
                                nav.navigate(r) {
                                    popUpTo(Routes.TODAY) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(icon, contentDescription = null) },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (route == Routes.TASKS && !selecting) {
                ExtendedFloatingActionButton(
                    onClick = { nav.navigate(Routes.edit(0)) },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Task") },
                    modifier = Modifier.semantics { contentDescription = "Add task" },
                    containerColor = Band.colors.ground,
                    contentColor = Band.colors.ink,
                )
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Routes.TODAY) {
            composable(Routes.TODAY) {
                TodayScreen(
                    state = todayState,
                    snoozeLabel = todayVm.snoozeLabel(settings?.snoozeMinutes ?: 60),
                    banner = if (todayState.isToday) setupStatus.bannerText else null,
                    actions = TodayActions(
                        onDone = { todayVm.done(it) },
                        onLater = { todayVm.later(it) },
                        onSnooze = { todayVm.snooze(it) },
                        onOpen = { sheetFor = it },
                        onPrevDay = { todayVm.selectDay(todayState.day.minusDays(1)) },
                        onNextDay = { todayVm.selectDay(todayState.day.plusDays(1)) },
                        onPickDay = { pickDay = true },
                        onToday = { todayVm.selectDay(null) },
                        onAddTask = { nav.navigate(Routes.edit(0)) },
                        onOpenSetup = { nav.navigate(Routes.SETUP) },
                    ),
                    contentPadding = padding,
                )
            }
            composable(Routes.TASKS) {
                TasksScreen(
                    tasks,
                    selection = selection,
                    onOpen = { nav.navigate(Routes.edit(it)) },
                    onAdd = { nav.navigate(Routes.edit(0)) },
                    contentPadding = padding,
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    settings = settings ?: Settings(),
                    version = BuildConfig.VERSION_NAME + if (BuildConfig.DEBUG) " (debug)" else "",
                    onDayStart = { m -> scope.launch { app.settings.setDayStart(m); app.engine.reconcile(com.pinktakhyper.persist.engine.Trigger.EDIT) } },
                    onSnooze = { m -> scope.launch { app.settings.setSnooze(m); app.engine.reconcile(com.pinktakhyper.persist.engine.Trigger.EDIT) } },
                    onDefaultShowLater = { v -> scope.launch { app.settings.setDefaultShowLater(v); app.engine.reconcile(com.pinktakhyper.persist.engine.Trigger.EDIT) } },
                    onDefaultNonSwipeable = { v -> scope.launch { app.settings.setDefaultNonSwipeable(v); app.engine.reconcile(com.pinktakhyper.persist.engine.Trigger.EDIT) } },
                    onAutoArchive = { v -> scope.launch { app.settings.setAutoArchiveFinished(v); app.engine.reconcile(com.pinktakhyper.persist.engine.Trigger.EDIT) } },
                    onOpenSetup = { nav.navigate(Routes.SETUP) },
                    onOpenWelcome = { nav.navigate(Routes.welcome(replay = true)) },
                    contentPadding = padding,
                )
            }
            composable(
                Routes.WELCOME,
                arguments = listOf(navArgument("replay") { type = NavType.BoolType; defaultValue = false }),
            ) {
                val vm: OnboardingViewModel = viewModel()
                OnboardingScreen(vm, onFinish = {
                    when {
                        vm.replay -> nav.navigate(Routes.TODAY) { popUpTo(Routes.TODAY) { inclusive = true } }
                        settings?.setupSeen == false -> nav.navigate(Routes.SETUP) { popUpTo(Routes.WELCOME) { inclusive = true } }
                        else -> nav.popBackStack()
                    }
                })
            }
            composable(Routes.SETUP) {
                SetupScreen(
                    firstRun = settings?.setupSeen == false,
                    onClose = {
                        scope.launch { app.settings.setSetupSeen() }
                        if (!nav.popBackStack()) nav.navigate(Routes.TODAY)
                    },
                )
            }
            composable(Routes.EDIT, arguments = listOf(navArgument("taskId") { type = NavType.LongType })) {
                val vm: EditorViewModel = viewModel()
                EditorScreen(vm, onClose = { nav.popBackStack() })
            }
        }
    }

    sheetFor?.let { id ->
        ReminderSheet(
            app = app,
            reminderId = id,
            actions = SheetActions(
                onDone = { todayVm.done(it) },
                onSkip = { todayVm.skip(it) },
                onSnooze = { r, m -> todayVm.snooze(r, m) },
                onEndSnooze = { todayVm.endSnooze(it) },
                onUndo = { todayVm.undo(it) },
                onEditTask = { taskId -> sheetFor = null; nav.navigate(Routes.edit(taskId)) },
            ),
            onDismiss = { sheetFor = null },
        )
    }
    confirmDelete?.let { picked ->
        DeleteTasksDialog(
            picked,
            onConfirm = {
                confirmDelete = null
                selection.clear()
                scope.launch {
                    app.repository.deleteAll(picked.map { it.id })
                    snackbar.showSnackbar(if (picked.size == 1) "${picked[0].name} deleted" else "${picked.size} tasks deleted")
                }
            },
            onDismiss = { confirmDelete = null },
        )
    }
    if (pickDay) {
        DatePickerSheet(todayState.day, { todayVm.selectDay(it) }, { pickDay = false })
    }
}
