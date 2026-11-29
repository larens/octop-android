package com.octopmobile.app.ui.workbench

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.octopmobile.app.R
import com.octopmobile.app.data.db.AutomationTaskEntity
import com.octopmobile.app.data.db.AutomationTaskStatus
import com.octopmobile.app.data.db.ConversationTaskEntity
import com.octopmobile.app.data.db.ConversationTaskStatus
import com.octopmobile.app.data.db.MemoryItemEntity
import com.octopmobile.app.data.db.ThreadEntity
import com.octopmobile.app.data.db.TodayCardEntity
import com.octopmobile.app.data.db.TodayCardLifecycle
import com.octopmobile.app.data.remote.dto.TodayFeedbackType
import com.octopmobile.app.ui.asText
import com.octopmobile.app.ui.PendingTodayCard
import com.octopmobile.app.ui.threads.ThreadsViewModel
import kotlinx.coroutines.delay

/**
 * Today 页（docs/spec.md §23.4）。
 *
 * 主动事项以统一卡片流呈现，日程只保留今日完成和未来 3 天的摘要。
 * 页面本身不带顶部栏 —— 它只是工作台的一栏（见 [WorkbenchScreen]）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayPane(
    onOpenThread: (agentId: String, threadId: String) -> Unit,
    onReplyToTask: (TodayCardEntity, String, String) -> Unit,
    onOpenMemory: () -> Unit,
    onProcessMobileSignal: (String, String?) -> Unit,
    onNeedsLogin: () -> Unit,
    onOpenTasks: () -> Unit,
) {
    val viewModel: ThreadsViewModel = viewModel(factory = ThreadsViewModel.Factory)
    val memoryViewModel: MemoryViewModel = viewModel(factory = MemoryViewModel.Factory)
    val todayViewModel: TodayViewModel = viewModel(factory = TodayViewModel.Factory)
    val state = viewModel.uiState
    val threads by viewModel.threads.collectAsStateWithLifecycle()
    val memories by memoryViewModel.items.collectAsStateWithLifecycle()
    val todayCards by todayViewModel.cards.collectAsStateWithLifecycle()
    val automationTasks by todayViewModel.automationTasks.collectAsStateWithLifecycle()
    val mainConversation by todayViewModel.mainConversation.collectAsStateWithLifecycle()
    val conversationTasks by todayViewModel.conversationTasks.collectAsStateWithLifecycle()
    val todayState = todayViewModel.uiState
    val pendingTodayCard by PendingTodayCard.pending.collectAsStateWithLifecycle()
    var selectedCardId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTaskId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(state.needsLogin) {
        if (state.needsLogin) onNeedsLogin()
    }
    LaunchedEffect(todayState.needsLogin) {
        if (todayState.needsLogin) onNeedsLogin()
    }
    LaunchedEffect(pendingTodayCard, todayCards) {
        val cardId = pendingTodayCard?.todayCardId ?: return@LaunchedEffect
        val card = todayCards.firstOrNull { it.id == cardId } ?: return@LaunchedEffect
        PendingTodayCard.takeCardId()
        selectedCardId = card.id
        if (card.lifecycle == TodayCardLifecycle.UNREAD) todayViewModel.markRead(card)
    }
    LaunchedEffect(todayCards, selectedCardId) {
        if (selectedCardId != null && todayCards.none { it.id == selectedCardId }) {
            selectedCardId = null
        }
    }

    val taskGroups = remember(conversationTasks) { groupTodayTasks(conversationTasks) }
    val activeTasks = taskGroups.active
    val awaitingTasks = taskGroups.needsUser
    val recentMemory = memories.take(TODAY_MEMORY_LIMIT)
    val routerThreadId = mainConversation?.routerThreadId?.takeIf(String::isNotBlank)
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            nowMillis = System.currentTimeMillis()
        }
    }
    val groups = remember(todayCards, nowMillis) {
        groupTodayCards(todayCards, nowMillis)
    }
    val currentCards = groups.current
    val upcomingCards = groups.upcoming
    val pastCards = groups.past
    val historyCards = groups.history
    val morningDigest = remember(currentCards, nowMillis) {
        buildMorningDigest(currentCards, nowMillis)
    }
    val digestCardIds = morningDigest?.cardIds.orEmpty()
    val remainingCurrentCards = remember(currentCards, digestCardIds) {
        currentCards.filterNot { it.id in digestCardIds }
    }
    val reviewPeriod = remember(nowMillis) { todayReviewPeriod(nowMillis) }
    val completedReview = remember(todayCards, reviewPeriod.date) {
        completedScheduleHighlights(todayCards, nowMillis)
    }
    val conversationHighlights = remember(threads, nowMillis) {
        todayConversationHighlights(threads, nowMillis)
    }
    val updateHighlights = remember(todayCards, reviewPeriod.date) {
        todayUpdateHighlights(todayCards, nowMillis)
    }
    val upcomingSummary = remember(upcomingCards, nowMillis) {
        upcomingCalendarSummary(upcomingCards, nowMillis)
    }
    val automationFailures = remember(automationTasks, nowMillis) {
        automationTasks.filter { task ->
            task.status == AutomationTaskStatus.BLOCKED ||
                isRecentAutomationFailure(task, nowMillis)
        }
    }
    // 全新账号第一次进来时这一页没有任何区块可画，以前会剩一个只有标题的白屏。
    val nothingToShow = currentCards.isEmpty() &&
        upcomingCards.isEmpty() &&
        historyCards.isEmpty() &&
        pastCards.isEmpty() &&
        awaitingTasks.isEmpty() &&
        activeTasks.isEmpty() &&
        recentMemory.isEmpty() &&
        completedReview.isEmpty() &&
        automationFailures.isEmpty() &&
        conversationHighlights.isEmpty() &&
        updateHighlights.isEmpty()
    val snackbarHostState = remember { SnackbarHostState() }
    val feedbackMessage = feedbackMessage(todayState.feedbackType)?.let { stringResource(it) }
    LaunchedEffect(todayState.feedbackRevision) {
        if (todayState.feedbackRevision > 0 && feedbackMessage != null) {
            snackbarHostState.showSnackbar(feedbackMessage)
            todayViewModel.clearFeedbackNotice(todayState.feedbackRevision)
        }
    }
    val renderTodayCard: @Composable (TodayCardEntity, Boolean) -> Unit = { card, isPast ->
        TodayRecommendationCard(
            card = card,
            isPast = isPast,
            nowMillis = nowMillis,
            phoneScheduleCards = todayCards,
            onOpenDetail = {
                if (card.lifecycle == TodayCardLifecycle.UNREAD) todayViewModel.markRead(card)
                selectedCardId = card.id
            },
            onSnooze = { todayViewModel.snooze(card) },
            onFeedback = { todayViewModel.sendFeedback(card, it) },
            onClose = { todayViewModel.dismiss(card) },
            onOpenExecution = if (card.kind == "task" && routerThreadId != null) {
                { onOpenThread(card.agentId, routerThreadId) }
            } else {
                null
            },
            onReply = { message ->
                if (routerThreadId != null) onReplyToTask(card, message, routerThreadId)
            },
            onProcess = {
                todayViewModel.markRead(card)
                onProcessMobileSignal(card.actionPromptForChat(), card.id)
            },
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = todayState.refreshing,
            onRefresh = todayViewModel::refresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = WorkbenchPageTitleStartPadding,
                    top = 0.dp,
                    end = WorkbenchPageTitleStartPadding,
                    bottom = 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    TodayPageHeader(
                        currentCount = currentCards.size,
                        upcomingCount = upcomingCards.size,
                    )
                }

                if (todayState.error != null && todayCards.isNotEmpty()) {
                    item {
                        TodaySyncNotice(
                            message = todayState.error.asText(),
                            onRetry = todayViewModel::refresh,
                        )
                    }
                }
                if (todayState.error != null && todayCards.isEmpty()) {
                    item {
                        EmptyCard(
                            title = stringResource(R.string.today_agent_cards_unavailable),
                            body = todayState.error.asText(),
                        )
                    }
                }

                if (automationFailures.isNotEmpty()) {
                    item(key = "today-automation-failures") {
                        TodayAutomationFailureCard(
                            tasks = automationFailures,
                            busyIds = todayState.automationRetryBusy,
                            onRetry = todayViewModel::retryAutomation,
                            onViewTasks = onOpenTasks,
                        )
                    }
                }

                if (currentCards.isNotEmpty()) {
                    item {
                        TodaySectionTitle(
                            title = stringResource(R.string.today_current_cards_title),
                            body = stringResource(R.string.today_current_cards_body),
                        )
                    }
                    morningDigest?.let { digest ->
                        item(key = "today-morning-digest") {
                            MorningBriefingCard(
                                digest = digest,
                                onOpenCard = { card ->
                                    if (card.lifecycle == TodayCardLifecycle.UNREAD) {
                                        todayViewModel.markRead(card)
                                    }
                                    selectedCardId = card.id
                                },
                            )
                        }
                    }
                    items(remainingCurrentCards, key = { "today-card-${it.id}" }) { card ->
                        renderTodayCard(card, false)
                    }
                }

                if (
                    completedReview.isNotEmpty() ||
                    conversationHighlights.isNotEmpty() ||
                    updateHighlights.isNotEmpty()
                ) {
                    item {
                        TodayDailyReviewCard(
                            completedSchedules = completedReview,
                            conversations = conversationHighlights,
                            updates = updateHighlights,
                            isYesterday = reviewPeriod.isYesterday,
                        )
                    }
                }

                if (upcomingCards.isNotEmpty()) {
                    item {
                        TodayUpcomingScheduleCard(upcomingSummary)
                    }
                }

                if (historyCards.isNotEmpty()) {
                    item {
                        TodaySectionTitle(
                            title = stringResource(R.string.today_history_cards_title),
                            body = stringResource(R.string.today_history_cards_body),
                        )
                    }
                    items(historyCards, key = { "today-history-${it.id}" }) { card ->
                        renderTodayCard(card, true)
                    }
                }

                if (awaitingTasks.isNotEmpty()) {
                    item {
                        SectionTitle(stringResource(R.string.today_waiting_title))
                    }
                    items(awaitingTasks, key = { it.taskId }) { task ->
                        ConversationTaskSummaryCard(
                            task = task,
                            subtitle = stringResource(R.string.today_waiting_subtitle),
                            onClick = { selectedTaskId = task.taskId },
                        )
                    }
                }

                if (activeTasks.isNotEmpty()) {
                    item {
                        SectionTitle(stringResource(R.string.today_running_title))
                    }
                    items(activeTasks, key = { it.taskId }) { task ->
                        ConversationTaskSummaryCard(
                            task = task,
                            subtitle = stringResource(R.string.today_running_subtitle),
                            onClick = { selectedTaskId = task.taskId },
                        )
                    }
                }

                if (recentMemory.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionTitle(stringResource(R.string.today_memory_title))
                            TextButton(onClick = onOpenMemory) {
                                Text(stringResource(R.string.today_memory_more))
                            }
                        }
                    }
                    items(recentMemory, key = { "memory-${it.id}" }) { memory ->
                        TodayMemoryCard(memory = memory, onClick = onOpenMemory)
                    }
                }

                if (nothingToShow && todayState.error == null) {
                    item {
                        val hasAgent = state.selectedAgentId != null
                        EmptyCard(
                            title = stringResource(
                                if (hasAgent) {
                                    R.string.today_empty_title
                                } else {
                                    R.string.today_agent_missing_title
                                },
                            ),
                            body = stringResource(
                                if (hasAgent) {
                                    R.string.today_empty_body
                                } else {
                                    R.string.today_agent_missing_body
                                },
                            ),
                        )
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
        )
    }

    todayCards.firstOrNull { it.id == selectedCardId }?.let { card ->
        TodayRecommendationDetail(
            card = card,
            isPast = pastCards.any { it.id == card.id },
            nowMillis = nowMillis,
            phoneScheduleCards = todayCards,
            onDismiss = { selectedCardId = null },
            onSnooze = {
                todayViewModel.snooze(card)
                selectedCardId = null
            },
            onFeedback = { feedbackType ->
                todayViewModel.sendFeedback(card, feedbackType)
                if (
                    feedbackType == TodayFeedbackType.IRRELEVANT ||
                    feedbackType == TodayFeedbackType.TOO_FREQUENT
                ) {
                    selectedCardId = null
                }
            },
            onOpenEvidenceThread = { threadId ->
                selectedCardId = null
                onOpenThread(card.agentId, threadId)
            },
            onOpenExecution = if (card.executionThreadId != null) {
                {
                    selectedCardId = null
                    onOpenThread(card.agentId, requireNotNull(card.executionThreadId))
                }
            } else if (card.kind == "task" && routerThreadId != null) {
                {
                    selectedCardId = null
                    onOpenThread(card.agentId, routerThreadId)
                }
            } else {
                null
            },
            onReply = { message ->
                selectedCardId = null
                if (routerThreadId != null) onReplyToTask(card, message, routerThreadId)
            },
            onProcess = {
                selectedCardId = null
                todayViewModel.markRead(card)
                onProcessMobileSignal(card.actionPromptForChat(), card.id)
            },
        )
    }

    conversationTasks.firstOrNull { it.taskId == selectedTaskId }?.let { task ->
        val agentId = mainConversation?.agentId ?: state.selectedAgentId
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { selectedTaskId = null },
            title = { Text(task.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(todayTaskStatusLabel(task.status)),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (task.objective.isNotBlank()) {
                        Text(task.objective, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        text = stringResource(
                            R.string.today_task_updated,
                            DateUtils.getRelativeTimeSpanString(task.updatedAt).toString(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                if (routerThreadId != null && agentId != null) {
                    TextButton(
                        onClick = {
                            selectedTaskId = null
                            onOpenThread(agentId, routerThreadId)
                        },
                    ) {
                        Text(stringResource(R.string.today_task_open_main))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedTaskId = null }) {
                    Text(stringResource(R.string.today_task_close_detail))
                }
            },
        )
    }
}

@Composable
private fun TodayAutomationFailureCard(
    tasks: List<AutomationTaskEntity>,
    busyIds: Set<String>,
    onRetry: (AutomationTaskEntity) -> Unit,
    onViewTasks: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.today_automation_failure_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(
                    R.string.today_automation_failure_count,
                    tasks.size,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            tasks.take(TODAY_AUTOMATION_FAILURE_LIMIT).forEach { task ->
                val blocked = task.status == AutomationTaskStatus.BLOCKED
                Text(
                    text = stringResource(
                        if (blocked) R.string.today_automation_failure_blocked
                        else R.string.today_automation_failure_attempt,
                        task.title,
                        task.consecutiveFailures,
                        task.lastError ?: "",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 3.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (blocked) {
                            stringResource(
                                R.string.today_automation_failure_blocked_status,
                            )
                        } else {
                            stringResource(
                                R.string.today_automation_failure_attempt_status,
                                task.consecutiveFailures,
                                (AUTOMATION_FAILURE_LIMIT - task.consecutiveFailures)
                                    .coerceAtLeast(1),
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                    )
                    TextButton(
                        enabled = task.id !in busyIds,
                        onClick = { onRetry(task) },
                    ) {
                        Text(
                            if (task.id in busyIds) {
                                stringResource(R.string.tasks_retrying)
                            } else {
                                stringResource(R.string.tasks_retry_now)
                            },
                        )
                    }
                }
            }
            if (tasks.size > TODAY_AUTOMATION_FAILURE_LIMIT) {
                Text(
                    text = stringResource(
                        R.string.today_automation_failure_more,
                        tasks.size - TODAY_AUTOMATION_FAILURE_LIMIT,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onViewTasks) {
                Text(stringResource(R.string.today_automation_failure_view_tasks))
            }
        }
    }
}

private const val TODAY_AUTOMATION_FAILURE_LIMIT = 3
private const val AUTOMATION_FAILURE_LIMIT = 3

private fun feedbackMessage(feedbackType: String?): Int? = when (feedbackType) {
    TodayFeedbackType.USEFUL -> R.string.today_feedback_confirmation_useful
    TodayFeedbackType.IRRELEVANT -> R.string.today_feedback_confirmation_irrelevant
    TodayFeedbackType.TOO_FREQUENT -> R.string.today_feedback_confirmation_too_frequent
    TodayFeedbackType.POOR_SOURCE -> R.string.today_feedback_confirmation_poor_source
    else -> null
}

@Composable
private fun TodayPageHeader(
    currentCount: Int,
    upcomingCount: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = WorkbenchPageTitleTopPadding, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.today_title),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.offset(y = (-3).dp),
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = if (currentCount > 0 || upcomingCount > 0) {
                    stringResource(R.string.today_header_summary, currentCount, upcomingCount)
                } else {
                    stringResource(R.string.today_header_clear)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TodaySectionTitle(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TodaySyncNotice(message: String, onRetry: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = onRetry) {
                Text(stringResource(R.string.today_retry))
            }
        }
    }
}

/**
 * 分栏页头。**不是** `TopAppBar` —— 它只是内容的第一行，用在没有顶部栏的任务页 / 记忆页上。
 *
 * [onAdd] 与 [onRefresh] 都是可选动作：记忆页没有「同步」，任务页才有。
 */
@Composable
fun PaneHeader(
    title: String,
    addDescription: String? = null,
    onAdd: (() -> Unit)? = null,
    refreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.weight(1f),
        )
        if (onRefresh != null) {
            if (refreshing) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(end = 12.dp).size(18.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                    )
                }
            }
        }
        if (onAdd != null) {
            IconButton(onClick = onAdd) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = addDescription,
                )
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun ConversationTaskSummaryCard(
    task: ConversationTaskEntity,
    subtitle: String,
    onClick: () -> Unit,
    busy: Boolean = false,
    onComplete: (() -> Unit)? = null,
    onDefer: (() -> Unit)? = null,
    onIgnore: (() -> Unit)? = null,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(todayTaskStatusLabel(task.status)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = task.objective.takeIf(String::isNotBlank) ?: subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val deferredUntil = task.deferredUntilMillis()
            if (deferredUntil != null && deferredUntil > task.updatedAt) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.task_action_deferred_hint,
                        DateUtils.getRelativeTimeSpanString(
                            deferredUntil,
                            System.currentTimeMillis(),
                            DateUtils.MINUTE_IN_MILLIS,
                        ).toString(),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onComplete != null || onDefer != null || onIgnore != null) {
                Spacer(Modifier.height(4.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        onComplete?.let {
                            TextButton(onClick = it) {
                                Text(stringResource(R.string.task_action_complete))
                            }
                        }
                        onDefer?.let {
                            TextButton(onClick = it) {
                                Text(stringResource(R.string.task_action_defer))
                            }
                        }
                        onIgnore?.let {
                            TextButton(onClick = it) {
                                Text(
                                    text = stringResource(R.string.task_action_ignore),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal data class TodayTaskGroups(
    val needsUser: List<ConversationTaskEntity>,
    val active: List<ConversationTaskEntity>,
    val deferred: List<ConversationTaskEntity> = emptyList(),
)

internal fun groupTodayTasks(
    tasks: List<ConversationTaskEntity>,
    nowMillis: Long = System.currentTimeMillis(),
): TodayTaskGroups {
    val actionable = tasks.filter { it.canActOn() }
    val deferred = actionable.filter { it.isDeferred(nowMillis) }
    return TodayTaskGroups(
        needsUser = actionable.filter {
            it.status == ConversationTaskStatus.NEEDS_USER && !it.isDeferred(nowMillis)
        },
        active = actionable.filter {
            (it.status == ConversationTaskStatus.OPEN ||
                it.status == ConversationTaskStatus.IN_PROGRESS) &&
                !it.isDeferred(nowMillis)
        },
        deferred = deferred,
    )
}

private fun todayTaskStatusLabel(status: String): Int = when (status) {
    ConversationTaskStatus.NEEDS_USER -> R.string.today_task_status_needs_user
    ConversationTaskStatus.IN_PROGRESS -> R.string.today_task_status_in_progress
    ConversationTaskStatus.OPEN -> R.string.today_task_status_open
    else -> R.string.today_task_status_other
}

/** Today 上的记忆提炼卡：与主动建议使用同一套信息层级，整理动作留在记忆页。 */
@Composable
private fun TodayMemoryCard(memory: MemoryItemEntity, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.14f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.11f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.size(5.dp))
                        Text(
                            text = memoryKindLabel(memory.kind),
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = DateUtils.getRelativeTimeSpanString(
                        memory.updatedAt,
                        System.currentTimeMillis(),
                        DateUtils.MINUTE_IN_MILLIS,
                    ).toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(9.dp))
            Text(
                text = memory.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (memory.summary.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = memory.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun EmptyCard(title: String, body: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Today 上最多摆几条记忆 —— 再多就变成第二个记忆页了。 */
private const val TODAY_MEMORY_LIMIT = 3
