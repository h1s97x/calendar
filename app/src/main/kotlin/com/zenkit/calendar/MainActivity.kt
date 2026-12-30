package com.zenkit.calendar

import android.Manifest
import android.content.ContentResolver
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.zenkit.calendar.domain.event.EventTime
import com.zenkit.calendar.reminder.CalendarNotifications
import com.zenkit.calendar.reminder.ReminderPermissions
import com.zenkit.calendar.ui.BottomTab
import com.zenkit.calendar.ui.BottomTabBar
import com.zenkit.calendar.ui.CalendarScreen
import com.zenkit.calendar.ui.CalendarTheme
import com.zenkit.calendar.ui.CalendarViewModel
import com.zenkit.calendar.ui.EditorScreen
import com.zenkit.calendar.ui.EditorState
import com.zenkit.calendar.ui.SearchScreen
import com.zenkit.calendar.ui.SearchUiState
import com.zenkit.calendar.ui.SettingsDialog
import com.zenkit.calendar.ui.TodoScreen
import com.zenkit.calendar.ui.editorEnter
import com.zenkit.calendar.ui.editorExit
import com.zenkit.calendar.ui.rememberResponsiveLayout
import com.zenkit.calendar.ui.searchEnter
import com.zenkit.calendar.ui.searchExit
import com.zenkit.calendar.ui.viewSwitchTransition
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** 记住最近一次的编辑/搜索状态，退出转场期间旧界面仍可完整渲染。 */
private class HeldScreens {
    var editor: EditorState? = null
    var search: SearchUiState? = null
}

private const val MAX_HOLIDAY_JSON_BYTES = 2 * 1024 * 1024
private const val MAX_ICS_BYTES = 4 * 1024 * 1024

/** 读取用户选择的本地文件（限制大小，避免异常文件占用内存）。 */
private fun readTextFile(resolver: ContentResolver, uri: Uri, maxBytes: Int): String {
    val stream = resolver.openInputStream(uri) ?: error("无法打开所选文件")
    return stream.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            require(total <= maxBytes) { "文件过大" }
            out.write(buffer, 0, read)
        }
        out.toString(Charsets.UTF_8.name())
    }
}

class MainActivity : ComponentActivity() {

    private val viewModel: CalendarViewModel by viewModels {
        CalendarViewModel.Factory(application as CalendarApplication)
    }

    /** 每次回到前台自增，驱动界面重新检查通知与精确闹钟权限状态。 */
    private var permissionTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleOpenIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsState()
            CalendarTheme(darkTheme = state.themeMode.isDark(isSystemInDarkTheme())) {
                val responsiveLayout = rememberResponsiveLayout()
                val context = LocalContext.current
                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { permissionTick++ }
                val holidayPicker = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument(),
                ) { uri ->
                    if (uri != null) {
                        val message = runCatching {
                            readTextFile(context.contentResolver, uri, MAX_HOLIDAY_JSON_BYTES)
                        }.fold(
                            onSuccess = { text ->
                                viewModel.importHolidayJson(text).fold(
                                    onSuccess = { year ->
                                        context.getString(
                                            R.string.settings_holiday_imported,
                                            year.year,
                                            year.days.size,
                                        )
                                    },
                                    onFailure = { error ->
                                        context.getString(
                                            R.string.settings_holiday_failed,
                                            error.message?.takeIf { it.isNotBlank() }
                                                ?: context.getString(R.string.settings_import_invalid),
                                        )
                                    },
                                )
                            },
                            onFailure = { error ->
                                context.getString(
                                    R.string.settings_holiday_failed,
                                    error.message?.takeIf { it.isNotBlank() }
                                        ?: context.getString(R.string.settings_import_invalid),
                                )
                            },
                        )
                        viewModel.postSettingsMessage(message)
                    }
                }
                var pendingExportIcs by remember { mutableStateOf<String?>(null) }
                val icsExportPicker = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("text/calendar"),
                ) { uri ->
                    val text = pendingExportIcs
                    pendingExportIcs = null
                    if (uri != null && text != null) {
                        val message = runCatching {
                            val stream = context.contentResolver.openOutputStream(uri)
                                ?: error("无法写入所选文件")
                            stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                        }.fold(
                            onSuccess = { context.getString(R.string.settings_ics_exported) },
                            onFailure = { error ->
                                context.getString(
                                    R.string.settings_ics_failed,
                                    error.message?.takeIf { it.isNotBlank() }
                                        ?: context.getString(R.string.settings_import_invalid),
                                )
                            },
                        )
                        viewModel.postSettingsMessage(message)
                    }
                }
                val icsImportPicker = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument(),
                ) { uri ->
                    if (uri != null) {
                        runCatching {
                            readTextFile(context.contentResolver, uri, MAX_ICS_BYTES)
                        }.onSuccess { text ->
                            viewModel.importIcs(text) { summary ->
                                val message = when {
                                    summary.total == 0 && summary.todoTotal == 0 ->
                                        context.getString(R.string.settings_ics_empty)
                                    summary.todoTotal == 0 -> context.getString(
                                        R.string.settings_ics_imported,
                                        summary.imported,
                                        summary.duplicates,
                                    )
                                    summary.total == 0 -> context.getString(
                                        R.string.settings_ics_imported_todos,
                                        summary.todoImported,
                                        summary.todoDuplicates,
                                    )
                                    else -> context.getString(
                                        R.string.settings_ics_imported_both,
                                        summary.imported,
                                        summary.todoImported,
                                        summary.duplicates + summary.todoDuplicates,
                                    )
                                }
                                viewModel.postSettingsMessage(message)
                            }
                        }.onFailure { error ->
                            viewModel.postSettingsMessage(
                                context.getString(
                                    R.string.settings_ics_failed,
                                    error.message?.takeIf { it.isNotBlank() }
                                        ?: context.getString(R.string.settings_import_invalid),
                                ),
                            )
                        }
                    }
                }
                val openSystemSettings: (Intent) -> Unit = { intent ->
                    val activity = this@MainActivity
                    runCatching { activity.startActivity(intent) }
                        .onFailure {
                            runCatching {
                                activity.startActivity(ReminderPermissions.appDetailsIntent(activity))
                            }
                        }
                }
                val requestNotificationPermission = {
                    val activity = this@MainActivity
                    if (!CalendarNotifications.canPostNotifications(activity)) {
                        val canAskRuntime = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED
                        if (canAskRuntime) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            openSystemSettings(ReminderPermissions.notificationSettingsIntent(activity))
                        }
                    }
                }
                val permissionVersion = permissionTick
                val settingsOpen = state.settingsOpen
                val notificationsAllowed = remember(permissionVersion, settingsOpen) {
                    CalendarNotifications.canPostNotifications(this@MainActivity)
                }
                val exactAlarmsAllowed = remember(permissionVersion, settingsOpen) {
                    ReminderPermissions.canScheduleExactAlarms(this@MainActivity)
                }
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    val held = remember { HeldScreens() }
                    state.editor?.let { held.editor = it }
                    if (state.search.open) held.search = state.search
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f)) {
                                AnimatedContent(
                                    targetState = state.bottomTab,
                                    transitionSpec = { viewSwitchTransition() },
                                    label = "bottomTab",
                                ) { tab ->
                                    when (tab) {
                                        BottomTab.CALENDAR -> CalendarScreen(
                                            state = state,
                                            onSelectDate = viewModel::selectDate,
                                            onSelectMonth = viewModel::openMonth,
                                            onSetViewMode = viewModel::setViewMode,
                                            onPrevious = viewModel::showPrevious,
                                            onNext = viewModel::showNext,
                                            onToday = viewModel::goToToday,
                                            onJumpToDate = viewModel::jumpToDate,
                                            onOpenSearch = viewModel::openSearch,
                                            onOpenSettings = viewModel::openSettings,
                                            onNewEvent = viewModel::newEvent,
                                            onEditEvent = viewModel::editOccurrence,
                                            onCopyEvents = { occurrences, targetDate ->
                                                if (occurrences.any { it.event.reminders.isNotEmpty() }) {
                                                    requestNotificationPermission()
                                                }
                                                viewModel.copyEventsTo(occurrences, targetDate)
                                            },
                                            onDeleteEvents = viewModel::deleteEvents,
                                        )

                                        BottomTab.TODO -> TodoScreen(
                                            state = state.todo,
                                            today = state.today,
                                            onSetFilter = viewModel::setTodoFilter,
                                            onSetSort = viewModel::setTodoSort,
                                            onToggleHideCompleted = viewModel::toggleHideCompleted,
                                            onToggleDone = viewModel::toggleTodoDone,
                                            onClearCompleted = viewModel::clearCompletedTodos,
                                            onNewTodo = viewModel::newTodo,
                                            onEditTodo = viewModel::editTodo,
                                        )
                                    }
                                }
                            }
                            BottomTabBar(
                                selected = state.bottomTab,
                                onSelect = viewModel::selectBottomTab,
                                maxWidthDp = responsiveLayout.tabBarMaxWidthDp,
                            )
                        }

                        // 浮层：搜索与编辑器覆盖在主界面之上，底层月历保留在背后做背景。
                        AnimatedVisibility(
                            visible = state.search.open,
                            enter = searchEnter(),
                            exit = searchExit(),
                        ) {
                            val search = held.search
                            if (search != null) {
                                SearchScreen(
                                    state = search,
                                    today = state.today,
                                    onClose = viewModel::closeSearch,
                                    onQueryChange = viewModel::updateSearchQuery,
                                    onOpenResult = viewModel::openSearchResult,
                                    onOpenTodoResult = viewModel::openSearchTodoResult,
                                    onCreateEvent = viewModel::createEventFromSearch,
                                    onCreateTodo = viewModel::createTodoFromSearch,
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = state.editor != null,
                            enter = editorEnter(),
                            exit = editorExit(),
                        ) {
                            val editor = held.editor
                            if (editor != null) {
                                EditorScreen(
                                    state = editor,
                                    today = state.today,
                                    onClose = viewModel::closeEditor,
                                    onUpdate = viewModel::updateEditor,
                                    onSave = {
                                        if ((editor.isEvent && editor.reminders.isNotEmpty()) ||
                                            (!editor.isEvent && editor.reminderMinutes != null)
                                        ) {
                                            requestNotificationPermission()
                                        }
                                        viewModel.saveEditor()
                                    },
                                    onConfirmSaveConflict = viewModel::confirmSaveConflict,
                                    onCancelSaveConflict = viewModel::cancelSaveConflict,
                                    onCopyEvent = { targetDate ->
                                        if (editor.isEvent && editor.reminders.isNotEmpty()) {
                                            requestNotificationPermission()
                                        }
                                        viewModel.copyEditorEventTo(targetDate)
                                    },
                                    onSwitchKind = viewModel::switchEditorKind,
                                    onRequestDelete = viewModel::requestDelete,
                                    onCancelDelete = viewModel::cancelDelete,
                                    onConfirmDelete = viewModel::confirmDelete,
                                    onReminderEnabled = requestNotificationPermission,
                                    onChooseScope = viewModel::chooseScope,
                                    onCancelScope = viewModel::cancelScope,
                                )
                            }
                        }

                        if (state.settingsOpen) {
                            SettingsDialog(
                                weekStart = state.weekStartDay,
                                themeMode = state.themeMode,
                                message = state.settingsMessage,
                                notificationsAllowed = notificationsAllowed,
                                exactAlarmsAllowed = exactAlarmsAllowed,
                                onSelectWeekStart = viewModel::setWeekStart,
                                onSelectThemeMode = viewModel::setThemeMode,
                                onRequestNotificationPermission = requestNotificationPermission,
                                onOpenNotificationSettings = {
                                    openSystemSettings(
                                        ReminderPermissions.notificationSettingsIntent(this@MainActivity),
                                    )
                                },
                                onOpenExactAlarmSettings = {
                                    openSystemSettings(
                                        ReminderPermissions.exactAlarmSettingsIntent(this@MainActivity),
                                    )
                                },
                                onImportHoliday = {
                                    holidayPicker.launch(
                                        arrayOf("application/json", "text/plain", "application/octet-stream"),
                                    )
                                },
                                onExportIcs = {
                                    viewModel.exportIcs { text ->
                                        pendingExportIcs = text
                                        val name = "calendar-${LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)}.ics"
                                        icsExportPicker.launch(name)
                                    }
                                },
                                onImportIcs = {
                                    icsImportPicker.launch(
                                        arrayOf("text/calendar", "application/ics", "text/plain", "application/octet-stream", "*/*"),
                                    )
                                },
                                onDismiss = viewModel::closeSettings,
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOpenIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        permissionTick++
        viewModel.refreshToday()
    }

    private fun handleOpenIntent(intent: Intent?) {
        val startAt = intent?.getLongExtra(CalendarNotifications.EXTRA_OPEN_AT, 0L) ?: 0L
        if (startAt > 0L) {
            viewModel.selectDate(EventTime.toLocalDate(startAt))
            intent?.removeExtra(CalendarNotifications.EXTRA_OPEN_AT)
        }
        if (intent?.getBooleanExtra(CalendarNotifications.EXTRA_OPEN_AGENDA, false) == true) {
            viewModel.openAgenda(viewModel.uiState.value.today)
            intent.removeExtra(CalendarNotifications.EXTRA_OPEN_AGENDA)
        }
        if (intent?.getBooleanExtra(CalendarNotifications.EXTRA_OPEN_TODO, false) == true) {
            viewModel.selectBottomTab(BottomTab.TODO)
            intent.removeExtra(CalendarNotifications.EXTRA_OPEN_TODO)
        }
    }
}
