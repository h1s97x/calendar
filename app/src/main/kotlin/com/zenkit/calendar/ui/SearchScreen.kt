package com.zenkit.calendar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.event.CalendarEvent

private const val PHASE_PROMPT = 0
private const val PHASE_EMPTY = 1
private const val PHASE_RESULTS = 2

@Composable
fun SearchScreen(
    state: SearchUiState,
    onClose: () -> Unit,
    onQueryChange: (String) -> Unit,
    onOpenResult: (CalendarEvent) -> Unit,
) {
    BackHandler(onBack = onClose)
    val scheme = MaterialTheme.colorScheme
    val responsive = rememberResponsiveLayout()
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    val phase = when {
        !state.searched -> PHASE_PROMPT
        state.results.isEmpty() -> PHASE_EMPTY
        else -> PHASE_RESULTS
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .pointerInput(Unit) {
                // 浮层命中测试拦截：避免点击穿透到下层日历。
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            },
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxHeight()
                .adaptiveContentWidth(responsive)
                .fillMaxWidth()
                .statusBarsPadding()
                .imePadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .tappable(
                            onClick = onClose,
                            shape = CalendarShapes.Pill,
                            pressedScale = 0.92f,
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_hint),
                            fontSize = 15.sp,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = CalendarIcons.Search,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailingIcon = if (state.query.isNotEmpty()) {
                        {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    imageVector = CalendarIcons.Close,
                                    contentDescription = stringResource(R.string.cd_clear_query),
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = CalendarShapes.Pill,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = scheme.surface,
                        unfocusedContainerColor = scheme.surface,
                        focusedBorderColor = scheme.primary,
                        unfocusedBorderColor = Color.Transparent,
                        cursorColor = scheme.primary,
                        focusedTextColor = scheme.onSurface,
                        unfocusedTextColor = scheme.onSurface,
                        focusedPlaceholderColor = scheme.onSurfaceVariant,
                        unfocusedPlaceholderColor = scheme.onSurfaceVariant,
                        focusedLeadingIconColor = scheme.onSurfaceVariant,
                        unfocusedLeadingIconColor = scheme.onSurfaceVariant,
                        focusedTrailingIconColor = scheme.onSurfaceVariant,
                        unfocusedTrailingIconColor = scheme.onSurfaceVariant,
                    ),
                )
            }
            AnimatedContent(
                targetState = phase,
                transitionSpec = {
                    fadeIn(tween(durationMillis = 220)) togetherWith fadeOut(tween(durationMillis = 140))
                },
                modifier = Modifier.fillMaxSize(),
                label = "searchPhase",
            ) { targetPhase ->
                when (targetPhase) {
                    PHASE_PROMPT -> EmptyState(
                        icon = CalendarIcons.Search,
                        title = stringResource(R.string.search_prompt),
                        modifier = Modifier.padding(top = 24.dp),
                    )

                    PHASE_EMPTY -> EmptyState(
                        icon = CalendarIcons.Search,
                        title = stringResource(R.string.search_empty),
                        modifier = Modifier.padding(top = 24.dp),
                    )

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "search-count") {
                            Text(
                                text = stringResource(R.string.search_result_count, state.results.size),
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }
                        items(items = state.results, key = { it.id }) { event ->
                            EventCard(
                                event = event,
                                startAt = event.startAt,
                                endAt = event.endAt,
                                onClick = { onOpenResult(event) },
                                showDate = true,
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }
}
