package com.zenkit.calendar

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.zenkit.calendar.domain.event.EventTime
import com.zenkit.calendar.reminder.CalendarNotifications
import com.zenkit.calendar.ui.BottomTab
import com.zenkit.calendar.ui.BottomTabBar
import com.zenkit.calendar.ui.CalendarScreen
import com.zenkit.calendar.ui.CalendarViewModel
import com.zenkit.calendar.ui.EditorScreen
import com.zenkit.calendar.ui.SearchScreen
import com.zenkit.calendar.ui.TodoScreen
import com.zenkit.common.designsystem.ZenKitTheme

class MainActivity : ComponentActivity() {

    private val viewModel: CalendarViewModel by viewModels {
        CalendarViewModel.Factory(application as CalendarApplication)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleOpenIntent(intent)

        setContent {
            ZenKitTheme(darkTheme = isSystemInDarkTheme()) {
                val state by viewModel.uiState.collectAsState()
                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { }
                val requestNotificationPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !CalendarNotifications.canPostNotifications(this)
                    ) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    val editor = state.editor
                    when {
                        editor != null -> EditorScreen(
                            state = editor,
                            today = state.today,
                            onClose = viewModel::closeEditor,
                            onUpdate = viewModel::updateEditor,
                            onSave = {
                                if (editor.isEvent && editor.reminders.isNotEmpty()) {
                                    requestNotificationPermission()
                                }
                                viewModel.saveEditor()
                            },
                            onSwitchKind = viewModel::switchEditorKind,
                            onRequestDelete = viewModel::requestDelete,
                            onCancelDelete = viewModel::cancelDelete,
                            onConfirmDelete = viewModel::confirmDelete,
                            onReminderEnabled = requestNotificationPermission,
                        )

                        state.search.open -> SearchScreen(
                            state = state.search,
                            onClose = viewModel::closeSearch,
                            onQueryChange = viewModel::updateSearchQuery,
                            onOpenResult = viewModel::openSearchResult,
                        )

                        else -> Column(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f)) {
                                when (state.bottomTab) {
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
                                        onNewEvent = viewModel::newEvent,
                                        onEditEvent = viewModel::editEvent,
                                    )

                                    BottomTab.TODO -> TodoScreen(
                                        state = state.todo,
                                        today = state.today,
                                        onSetFilter = viewModel::setTodoFilter,
                                        onSetSort = viewModel::setTodoSort,
                                        onToggleHideCompleted = viewModel::toggleHideCompleted,
                                        onToggleDone = viewModel::toggleTodoDone,
                                        onNewTodo = viewModel::newTodo,
                                        onEditTodo = viewModel::editTodo,
                                    )
                                }
                            }
                            BottomTabBar(
                                selected = state.bottomTab,
                                onSelect = viewModel::selectBottomTab,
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
        viewModel.refreshToday()
    }

    private fun handleOpenIntent(intent: Intent?) {
        val startAt = intent?.getLongExtra(CalendarNotifications.EXTRA_OPEN_AT, 0L) ?: 0L
        if (startAt > 0L) {
            viewModel.selectDate(EventTime.toLocalDate(startAt))
            intent?.removeExtra(CalendarNotifications.EXTRA_OPEN_AT)
        }
    }
}
