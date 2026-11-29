package com.octopmobile.app.ui.workbench

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.octopmobile.app.R
import com.octopmobile.app.data.db.AutomationTaskEntity
import com.octopmobile.app.data.db.AutomationTaskStatus
import com.octopmobile.app.data.db.ConversationTaskEntity
import com.octopmobile.app.data.db.ConversationTaskStatus
import com.octopmobile.app.data.remote.dto.TaskApprovalDto
import com.octopmobile.app.ui.asText
import com.octopmobile.app.ui.chat.TaskApprovalCard

internal enum class TaskStatusTab { ACTIVE, PAUSED, COMPLETED }

private val CompletedConversationStatuses = setOf(
    ConversationTaskStatus.DONE,
    ConversationTaskStatus.FAILED,
    ConversationTaskStatus.CANCELLED,
    ConversationTaskStatus.EXPIRED,
)

internal fun completedConversationTasks(
    tasks: List<ConversationTaskEntity>,
): List<ConversationTaskEntity> =
    tasks
        .filter { it.status in CompletedConversationStatuses }
        .sortedByDescending { it.updatedAt }

/**
 * One user-facing task ledger.
 *
 * The server already has three different task objects (cron, Router task, write
 * approval). They are projected here by "what the user has to do next", not by
 * the internal object that happens to own the record.
 */
@Composable
internal fun TaskCenterPane(
    state: TasksUiState,
    automationTasks: List<AutomationTaskEntity>,
    status: TaskStatusTab,
    onOpenAutomation: (AutomationTaskEntity) -> Unit,
    onRetryAutomation: (AutomationTaskEntity) -> Unit,
    onOpenConversation: () -> Unit,
    onApprove: (TaskApprovalDto) -> Unit,
    onReject: (TaskApprovalDto) -> Unit,
    onTaskAction: (ConversationTaskEntity, String) -> Unit,
) {
    val now = remember(state.conversationTasks) { System.currentTimeMillis() }
    val conversationGroups = remember(state.conversationTasks, now) {
        groupTodayTasks(state.conversationTasks, now)
    }
    val completedTasks = remember(state.conversationTasks) {
        completedConversationTasks(state.conversationTasks)
    }
    val activeAutomationTasks = remember(automationTasks) {
        automationTasks.filter { it.status == AutomationTaskStatus.ACTIVE }
    }
    val pausedAutomationTasks = remember(automationTasks) {
        automationTasks.filter { it.status != AutomationTaskStatus.ACTIVE }
    }
    val automationGroups = remember(activeAutomationTasks, now) {
        groupAutomationTasks(activeAutomationTasks, now)
    }
    val approvals = if (status == TaskStatusTab.ACTIVE) state.taskApprovals else emptyList()
    val needsUser = if (status == TaskStatusTab.ACTIVE) conversationGroups.needsUser else emptyList()
    val active = if (status == TaskStatusTab.ACTIVE) conversationGroups.active else emptyList()
    val paused = if (status == TaskStatusTab.PAUSED) conversationGroups.deferred else emptyList()
    val completed = if (status == TaskStatusTab.COMPLETED) completedTasks else emptyList()
    val hasContent = when (status) {
        TaskStatusTab.ACTIVE ->
            approvals.isNotEmpty() ||
                needsUser.isNotEmpty() ||
                active.isNotEmpty() ||
                automationGroups.isNotEmpty()
        TaskStatusTab.PAUSED -> paused.isNotEmpty() || pausedAutomationTasks.isNotEmpty()
        TaskStatusTab.COMPLETED -> completed.isNotEmpty()
    }
    var ignoreTarget by remember { mutableStateOf<ConversationTaskEntity?>(null) }
    val listState = rememberLazyListState()
    val needsUserTotal = approvals.size + needsUser.size
    var previousNeedsUserTotal by remember { mutableIntStateOf(needsUserTotal) }
    LaunchedEffect(needsUserTotal) {
        if (needsUserTotal > previousNeedsUserTotal) {
            listState.animateScrollToItem(0)
        }
        previousNeedsUserTotal = needsUserTotal
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when {
            !state.loaded && !hasContent -> item {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
            !hasContent -> item {
                EmptyCard(
                    title = stringResource(
                        if (state.agentId == null) {
                            R.string.tasks_agent_missing
                        } else {
                            when (status) {
                                TaskStatusTab.ACTIVE -> R.string.task_center_empty_title
                                TaskStatusTab.PAUSED -> R.string.tasks_paused_empty_title
                                TaskStatusTab.COMPLETED -> R.string.tasks_completed_empty_title
                            }
                        },
                    ),
                    body = state.error?.asText()
                        ?: stringResource(
                            if (state.agentId == null) {
                                R.string.tasks_agent_missing_body
                            } else {
                                when (status) {
                                    TaskStatusTab.ACTIVE -> R.string.task_center_empty_body
                                    TaskStatusTab.PAUSED -> R.string.tasks_paused_empty_body
                                    TaskStatusTab.COMPLETED -> R.string.tasks_completed_empty_body
                                }
                            },
                        ),
                )
            }
            status == TaskStatusTab.ACTIVE -> {
                if (approvals.isNotEmpty() || needsUser.isNotEmpty()) {
                    item(key = "needs-user-title") {
                        SectionTitle(
                            text = stringResource(R.string.task_center_needs_user),
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
                        )
                    }
                    items(
                        items = approvals,
                        key = { "approval-${it.approvalId}" },
                    ) { approval ->
                        TaskApprovalCard(
                            approval = approval,
                            busy = approval.approvalId in state.approvalBusy,
                            onApprove = { onApprove(approval) },
                            onReject = { onReject(approval) },
                        )
                    }
                    items(
                        items = needsUser,
                        key = { "conversation-task-${it.taskId}" },
                    ) { task ->
                        ConversationTaskSummaryCard(
                            task = task,
                            subtitle = stringResource(R.string.task_center_needs_user_hint),
                            onClick = onOpenConversation,
                            busy = task.taskId in state.taskActionBusy,
                            onComplete = {
                                onTaskAction(task, ConversationTaskAction.COMPLETE)
                            },
                            onDefer = {
                                onTaskAction(task, ConversationTaskAction.DEFER)
                            },
                            onIgnore = { ignoreTarget = task },
                        )
                    }
                }

                if (active.isNotEmpty()) {
                    item(key = "active-title") {
                        SectionTitle(
                            text = stringResource(R.string.task_center_active),
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
                        )
                    }
                    items(
                        items = active,
                        key = { "active-task-${it.taskId}" },
                    ) { task ->
                        ConversationTaskSummaryCard(
                            task = task,
                            subtitle = stringResource(R.string.task_center_active_hint),
                            onClick = onOpenConversation,
                            busy = task.taskId in state.taskActionBusy,
                            onComplete = {
                                onTaskAction(task, ConversationTaskAction.COMPLETE)
                            },
                            onDefer = {
                                onTaskAction(task, ConversationTaskAction.DEFER)
                            },
                            onIgnore = { ignoreTarget = task },
                        )
                    }
                }

                if (automationGroups.isNotEmpty()) {
                    item(key = "automation-title") {
                        SectionTitle(
                            text = stringResource(R.string.task_center_scheduled),
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
                        )
                    }
                    automationGroups.forEach { group ->
                        item(key = "automation-header-${group.bucket.name}") {
                            Text(
                                text = stringResource(group.bucket.labelRes),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                            )
                        }
                        item(key = "automation-group-${group.bucket.name}") {
                            AutomationTaskGroupCard(
                                tasks = group.tasks,
                                showPausedLabel = group.bucket != AutomationTaskBucket.PAUSED,
                                onOpen = onOpenAutomation,
                                onRetry = onRetryAutomation,
                                retryBusyIds = state.automationActionBusy,
                            )
                        }
                    }
                }
            }
            status == TaskStatusTab.PAUSED -> {
                if (paused.isNotEmpty()) {
                    item(key = "paused-title") {
                        SectionTitle(
                            text = stringResource(R.string.task_center_deferred),
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
                        )
                    }
                    items(
                        items = paused,
                        key = { "paused-task-${it.taskId}" },
                    ) { task ->
                        ConversationTaskSummaryCard(
                            task = task,
                            subtitle = stringResource(R.string.tasks_paused_conversation_hint),
                            onClick = onOpenConversation,
                            busy = task.taskId in state.taskActionBusy,
                            onComplete = {
                                onTaskAction(task, ConversationTaskAction.COMPLETE)
                            },
                            onIgnore = { ignoreTarget = task },
                        )
                    }
                }
                if (pausedAutomationTasks.isNotEmpty()) {
                    item(key = "paused-automation-title") {
                        SectionTitle(
                            text = stringResource(R.string.task_center_scheduled),
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
                        )
                    }
                    item(key = "paused-automation-group") {
                        AutomationTaskGroupCard(
                            tasks = pausedAutomationTasks,
                            showPausedLabel = false,
                            onOpen = onOpenAutomation,
                            onRetry = onRetryAutomation,
                            retryBusyIds = state.automationActionBusy,
                        )
                    }
                }
            }
            status == TaskStatusTab.COMPLETED -> {
                item(key = "completed-title") {
                    SectionTitle(
                        text = stringResource(R.string.tasks_completed_section),
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
                    )
                }
                items(
                    items = completed,
                    key = { "completed-task-${it.taskId}" },
                ) { task ->
                    ConversationTaskSummaryCard(
                        task = task,
                        subtitle = stringResource(conversationTaskStatusLabel(task.status)),
                        onClick = onOpenConversation,
                    )
                }
            }
        }
    }

    ignoreTarget?.let { task ->
        AlertDialog(
            onDismissRequest = { ignoreTarget = null },
            title = { Text(stringResource(R.string.task_action_ignore_title)) },
            text = { Text(stringResource(R.string.task_action_ignore_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        ignoreTarget = null
                        onTaskAction(task, ConversationTaskAction.IGNORE)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.task_action_ignore),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { ignoreTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

/** Count shown in the page header, shared by the tabs and the Today entry point. */
internal fun TasksUiState.needsUserCount(): Int =
    taskApprovals.size + groupTodayTasks(conversationTasks).needsUser.size

internal fun TasksUiState.activeTaskCount(): Int =
    groupTodayTasks(conversationTasks).active.size
