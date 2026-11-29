package com.octopmobile.app.ui.workbench

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.octopmobile.app.R
import com.octopmobile.app.data.db.AutomationTaskEntity
import com.octopmobile.app.data.db.AutomationTaskStatus
import com.octopmobile.app.data.model.automationTaskDisplayTitle
import com.octopmobile.app.data.model.cleanAutomationTaskText
import com.octopmobile.app.data.remote.ApiError
import com.octopmobile.app.data.remote.dto.ConnectorInstanceDto
import com.octopmobile.app.data.repo.ScheduleRule
import com.octopmobile.app.data.repo.ScheduleRules
import com.octopmobile.app.ui.chat.ArtifactPreviewDialog
import com.octopmobile.app.ui.chat.ChatNotice
import com.octopmobile.app.ui.asText
import com.octopmobile.app.ui.AppActions
import com.octopmobile.app.ui.Handoff
import com.octopmobile.app.ui.PendingChatStart
import com.octopmobile.app.ui.AssistantFloatingHeader
import com.octopmobile.app.ui.rememberAssistantName
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Date

private enum class TasksTab { ACTIVE, PAUSED, COMPLETED, ARTIFACTS, RECOMMENDED }

private enum class RecommendationKind { NEWS, MAIL, READING, WEATHER }

private data class TaskRecommendation(
    val id: String,
    val kind: RecommendationKind,
    val titleRes: Int,
    val descriptionRes: Int,
    val naturalRequestRes: Int,
    val connectorKinds: Set<String>,
    val icon: ImageVector,
)

private val TASK_RECOMMENDATIONS = listOf(
    TaskRecommendation(
        "news-morning",
        RecommendationKind.NEWS,
        R.string.tasks_rec_news_title,
        R.string.tasks_rec_news_body,
        R.string.tasks_rec_news_natural,
        setOf("tencent-news"),
        Icons.Filled.Newspaper,
    ),
    TaskRecommendation(
        "industry-signal-afternoon",
        RecommendationKind.NEWS,
        R.string.tasks_rec_signal_title,
        R.string.tasks_rec_signal_body,
        R.string.tasks_rec_signal_natural,
        setOf("tencent-news"),
        Icons.Filled.AutoAwesome,
    ),
    TaskRecommendation(
        "mail-morning",
        RecommendationKind.MAIL,
        R.string.tasks_rec_mail_title,
        R.string.tasks_rec_mail_body,
        R.string.tasks_rec_mail_natural,
        setOf("qq-mail", "agently-cli"),
        Icons.Filled.Email,
    ),
    TaskRecommendation(
        "reading-daily",
        RecommendationKind.READING,
        R.string.tasks_rec_reading_title,
        R.string.tasks_rec_reading_body,
        R.string.tasks_rec_reading_natural,
        setOf("wechat-reading"),
        Icons.Filled.AutoStories,
    ),
    TaskRecommendation(
        "calendar-morning",
        RecommendationKind.WEATHER,
        R.string.tasks_rec_calendar_title,
        R.string.tasks_rec_calendar_body,
        R.string.tasks_rec_calendar_natural,
        setOf("feishu-cli"),
        Icons.Filled.WbSunny,
    ),
    TaskRecommendation(
        "news-weekly",
        RecommendationKind.NEWS,
        R.string.tasks_rec_news_weekly_title,
        R.string.tasks_rec_news_weekly_body,
        R.string.tasks_rec_news_weekly_natural,
        setOf("tencent-news"),
        Icons.Filled.Newspaper,
    ),
    TaskRecommendation(
        "mail-evening",
        RecommendationKind.MAIL,
        R.string.tasks_rec_mail_evening_title,
        R.string.tasks_rec_mail_evening_body,
        R.string.tasks_rec_mail_evening_natural,
        setOf("qq-mail", "agently-cli"),
        Icons.Filled.Email,
    ),
    TaskRecommendation(
        "reading-weekly",
        RecommendationKind.READING,
        R.string.tasks_rec_reading_weekly_title,
        R.string.tasks_rec_reading_weekly_body,
        R.string.tasks_rec_reading_weekly_natural,
        setOf("wechat-reading"),
        Icons.Filled.AutoStories,
    ),
    TaskRecommendation(
        "calendar-preview",
        RecommendationKind.WEATHER,
        R.string.tasks_rec_calendar_preview_title,
        R.string.tasks_rec_calendar_preview_body,
        R.string.tasks_rec_calendar_preview_natural,
        setOf("feishu-cli"),
        Icons.Filled.WbSunny,
    ),
)

/** 服务端自动任务：已添加任务与按已安装连接器生成的推荐分开呈现。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksPane(
    onNeedsLogin: () -> Unit,
    onOpenConversation: () -> Unit,
    onOpenThread: (agentId: String, threadId: String) -> Unit,
    onOpenSettings: () -> Unit,
    onComposerChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val viewModel: TasksViewModel = viewModel(factory = TasksViewModel.Factory)
    val state = viewModel.uiState
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(TasksTab.ACTIVE) }
    var naturalTaskOpen by remember { mutableStateOf(false) }
    var naturalTaskInitial by remember { mutableStateOf("") }
    var naturalTaskMcpServers by remember { mutableStateOf(emptyList<String>()) }
    var naturalTaskTarget by remember { mutableStateOf<AutomationTaskEntity?>(null) }

    LaunchedEffect(state.needsLogin) {
        if (state.needsLogin) onNeedsLogin()
    }
    val notice = state.notice?.asText()
    LaunchedEffect(notice) {
        if (notice == null) return@LaunchedEffect
        viewModel.consumeNotice()
        Toast.makeText(context, notice, Toast.LENGTH_SHORT).show()
    }
    LaunchedEffect(state.naturalTaskCompleted) {
        if (!state.naturalTaskCompleted) return@LaunchedEffect
        val edited = naturalTaskTarget != null
        naturalTaskOpen = false
        naturalTaskTarget = null
        Toast.makeText(
            context,
            if (edited) R.string.tasks_natural_updated else R.string.tasks_natural_created,
            Toast.LENGTH_SHORT,
        ).show()
        viewModel.consumeNotice()
    }
    LaunchedEffect(state.automationDeleted) {
        if (!state.automationDeleted) return@LaunchedEffect
        naturalTaskOpen = false
        naturalTaskTarget = null
        Toast.makeText(context, R.string.tasks_deleted, Toast.LENGTH_SHORT).show()
        viewModel.consumeAutomationDeleted()
    }
    LaunchedEffect(state.artifactNotice) {
        val notice = state.artifactNotice ?: return@LaunchedEffect
        val text = when (notice) {
            ChatNotice.DownloadStarted -> context.getString(R.string.chat_download_started)
            ChatNotice.DownloadFailed -> context.getString(R.string.err_download_failed)
            ChatNotice.PreviewFailed -> context.getString(R.string.chat_artifact_preview_failed)
            ChatNotice.ArtifactMissing -> context.getString(R.string.chat_artifact_missing)
            is ChatNotice.Failure -> when (val error = notice.error) {
                is ApiError.Http -> error.message
                is ApiError.Network -> error.message
                is ApiError.Parse -> error.message
            }
            else -> null
        }
        viewModel.consumeArtifactNotice()
        if (text != null) Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    DisposableEffect(naturalTaskOpen) {
        val subpage = naturalTaskOpen
        onComposerChanged(subpage)
        onDispose { if (subpage) onComposerChanged(false) }
    }
    BackHandler(enabled = naturalTaskOpen && !state.processingNaturalTask) {
        naturalTaskOpen = false
        naturalTaskTarget = null
        viewModel.dismissNaturalTask()
    }

    if (naturalTaskOpen) {
        NaturalTaskPage(
            initialDescription = naturalTaskInitial,
            target = naturalTaskTarget,
            processing = state.processingNaturalTask,
            deleting = naturalTaskTarget?.id?.let { it in state.automationActionBusy } == true,
            error = state.naturalTaskError,
            onDismiss = {
                if (!state.processingNaturalTask) {
                    naturalTaskOpen = false
                    naturalTaskTarget = null
                    viewModel.dismissNaturalTask()
                }
            },
            onSubmit = { description ->
                naturalTaskTarget?.let { viewModel.modifyFromNaturalLanguage(it, description) }
                    ?: viewModel.createFromNaturalLanguage(description, naturalTaskMcpServers)
            },
            onDelete = { task -> viewModel.deleteAutomation(task) },
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TasksHeader(
            onOpenSettings = onOpenSettings,
            showAdd = tab != TasksTab.RECOMMENDED,
            onAdd = {
                naturalTaskInitial = ""
                naturalTaskMcpServers = emptyList()
                naturalTaskTarget = null
                naturalTaskOpen = true
            },
        )
        TasksTabs(selected = tab, onSelect = { tab = it })

        PullToRefreshBox(
            isRefreshing = state.syncing,
            onRefresh = viewModel::sync,
            modifier = Modifier.weight(1f),
        ) {
            when (tab) {
                TasksTab.RECOMMENDED -> RecommendedTasks(
                    tasks = tasks,
                    connectors = state.connectors,
                    connectorsLoaded = state.connectorsLoaded,
                    onCreate = {
                        naturalTaskInitial = ""
                        naturalTaskMcpServers = emptyList()
                        naturalTaskTarget = null
                        naturalTaskOpen = true
                    },
                    onAdd = { recommendation, connectors ->
                        naturalTaskInitial = context.getString(recommendation.naturalRequestRes)
                        naturalTaskMcpServers = connectors.map(ConnectorInstanceDto::mcpServerName)
                        naturalTaskTarget = null
                        naturalTaskOpen = true
                    },
                )
                TasksTab.ACTIVE -> TaskCenterPane(
                    state = state,
                    automationTasks = tasks,
                    status = TaskStatusTab.ACTIVE,
                    onOpenAutomation = { task ->
                        naturalTaskInitial = ""
                        naturalTaskMcpServers = emptyList()
                        naturalTaskTarget = task
                        naturalTaskOpen = true
                    },
                    onRetryAutomation = viewModel::retryAutomation,
                    onOpenConversation = onOpenConversation,
                    onApprove = viewModel::approveTaskApproval,
                    onReject = viewModel::rejectTaskApproval,
                    onTaskAction = viewModel::applyTaskAction,
                )
                TasksTab.PAUSED -> TaskCenterPane(
                    state = state,
                    automationTasks = tasks,
                    status = TaskStatusTab.PAUSED,
                    onOpenAutomation = { task ->
                        naturalTaskInitial = ""
                        naturalTaskMcpServers = emptyList()
                        naturalTaskTarget = task
                        naturalTaskOpen = true
                    },
                    onRetryAutomation = viewModel::retryAutomation,
                    onOpenConversation = onOpenConversation,
                    onApprove = viewModel::approveTaskApproval,
                    onReject = viewModel::rejectTaskApproval,
                    onTaskAction = viewModel::applyTaskAction,
                )
                TasksTab.COMPLETED -> TaskCenterPane(
                    state = state,
                    automationTasks = emptyList(),
                    status = TaskStatusTab.COMPLETED,
                    onOpenAutomation = {},
                    onRetryAutomation = {},
                    onOpenConversation = onOpenConversation,
                    onApprove = viewModel::approveTaskApproval,
                    onReject = viewModel::rejectTaskApproval,
                    onTaskAction = viewModel::applyTaskAction,
                )
                TasksTab.ARTIFACTS -> ArtifactsTab(
                    state = state,
                    context = context,
                    viewModel = viewModel,
                    onOpenThread = onOpenThread,
                )
            }
        }
    }

    state.artifactPreview?.let { preview ->
        ArtifactPreviewDialog(
            preview = preview,
            onClose = viewModel::closeArtifactPreview,
        )
    }

    state.artifactShare?.let { link ->
        val expiresAt = remember(link.expiresAt) {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date(link.expiresAt * 1000))
        }
        AlertDialog(
            onDismissRequest = viewModel::clearArtifactShare,
            title = { Text(stringResource(R.string.chat_artifact_share_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.chat_artifact_share_public_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.chat_artifact_share_expires, expiresAt),
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Text(
                            text = link.url,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, link.url)
                            }
                            context.startActivity(
                                Intent.createChooser(
                                    send,
                                    context.getString(R.string.chat_artifact_share_system),
                                ),
                            )
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.chat_artifact_share_system))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                            as ClipboardManager
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText(
                                context.getString(R.string.chat_artifact_share_title),
                                link.url,
                            ),
                        )
                        Toast.makeText(
                            context,
                            R.string.chat_artifact_link_copied,
                            Toast.LENGTH_SHORT,
                        ).show()
                        viewModel.clearArtifactShare()
                    },
                ) {
                    Text(stringResource(R.string.chat_artifact_copy_link))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::clearArtifactShare) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
private fun ArtifactsTab(
    state: TasksUiState,
    context: Context,
    viewModel: TasksViewModel,
    onOpenThread: (agentId: String, threadId: String) -> Unit,
) {
    ArtifactWorkbenchPane(
        items = state.artifacts,
        loading = state.syncing,
        busyKey = state.artifactBusyKey,
        shareBusyKey = state.artifactShareBusyKey,
        onPreview = { item -> viewModel.previewArtifact(context, item) },
        onDownload = { item -> viewModel.downloadArtifact(context, item) },
        onOpenThread = { item ->
            state.agentId?.let { onOpenThread(it, item.threadId) }
        },
        onShare = viewModel::shareArtifact,
        onContinue = { item ->
            state.agentId?.let { agentId ->
                PendingChatStart.arm(
                    Handoff(
                        text = context.getString(
                            R.string.artifacts_continue_prompt,
                            item.artifact.filename,
                        ),
                        action = AppActions.REFINE_ARTIFACT,
                    ),
                )
                onOpenThread(agentId, item.threadId)
            }
        },
    )
}

@Composable
private fun TasksHeader(
    onOpenSettings: () -> Unit,
    showAdd: Boolean,
    onAdd: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = WorkbenchPageTitleTopPadding,
                bottom = 8.dp,
            ),
    ) {
        AssistantFloatingHeader(
            name = rememberAssistantName(),
            onClick = onOpenSettings,
            statusColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
        )
        if (showAdd) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 16.dp),
            ) {
                IconButton(onClick = onAdd) {
                    Icon(Icons.Filled.Add, stringResource(R.string.tasks_new))
                }
            }
        }
    }
}

@Composable
private fun TasksTabs(selected: TasksTab, onSelect: (TasksTab) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TasksTab.entries.forEach { tab ->
            val active = tab == selected
            Surface(
                modifier = Modifier.weight(1f).clickable { onSelect(tab) },
                shape = RoundedCornerShape(16.dp),
                color = if (active) MaterialTheme.colorScheme.surface else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                },
                shadowElevation = if (active) 2.dp else 0.dp,
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(
                            when (tab) {
                                TasksTab.RECOMMENDED -> R.string.tasks_tab_recommended
                                TasksTab.ACTIVE -> R.string.tasks_tab_active
                                TasksTab.PAUSED -> R.string.tasks_tab_paused
                                TasksTab.COMPLETED -> R.string.tasks_tab_completed
                                TasksTab.ARTIFACTS -> R.string.tasks_tab_artifacts
                            },
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
internal fun AutomationTaskGroupCard(
    tasks: List<AutomationTaskEntity>,
    showPausedLabel: Boolean,
    onOpen: (AutomationTaskEntity) -> Unit,
    onRetry: (AutomationTaskEntity) -> Unit = {},
    retryBusyIds: Set<String> = emptySet(),
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
    ) {
        Column {
            tasks.forEachIndexed { index, task ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
                    )
                }
                AutomationTaskRow(
                    task = task,
                    showPausedLabel = showPausedLabel,
                    onClick = { onOpen(task) },
                    onRetry = { onRetry(task) },
                    retryBusy = task.id in retryBusyIds,
                )
            }
        }
    }
}

@Composable
private fun AutomationTaskRow(
    task: AutomationTaskEntity,
    showPausedLabel: Boolean,
    onClick: () -> Unit,
    onRetry: () -> Unit,
    retryBusy: Boolean,
) {
    val paused = task.status == AutomationTaskStatus.PAUSED
    val failed = task.status == AutomationTaskStatus.BLOCKED || isRecentAutomationFailure(task)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = taskDisplayTitle(task),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (failed) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (task.status == AutomationTaskStatus.BLOCKED) {
                        stringResource(
                            R.string.tasks_failed_blocked,
                            task.consecutiveFailures,
                        )
                    } else {
                        stringResource(
                            R.string.tasks_failed_attempt,
                            task.consecutiveFailures,
                            (AUTOMATION_FAILURE_LIMIT - task.consecutiveFailures)
                                .coerceAtLeast(1),
                        )
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (paused && showPausedLabel) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.tasks_status_paused),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        if (failed) {
            TextButton(enabled = !retryBusy, onClick = onRetry) {
                Text(
                    if (retryBusy) {
                        stringResource(R.string.tasks_retrying)
                    } else {
                        stringResource(R.string.tasks_retry_now)
                    },
                )
            }
        } else {
            Surface(
                modifier = Modifier.size(8.dp),
                shape = CircleShape,
                color = when {
                    task.lastStatus == TASK_STATUS_ERROR -> MaterialTheme.colorScheme.error
                    paused -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.primary
                },
            ) {}
        }
    }
}

@Composable
private fun RecommendedTasks(
    tasks: List<AutomationTaskEntity>,
    connectors: List<ConnectorInstanceDto>,
    connectorsLoaded: Boolean,
    onCreate: () -> Unit,
    onAdd: (TaskRecommendation, List<ConnectorInstanceDto>) -> Unit,
) {
    var batch by rememberSaveable { mutableStateOf(0) }
    val available = TASK_RECOMMENDATIONS.mapNotNull { recommendation ->
        val matches = connectors.filter { it.kind in recommendation.connectorKinds }
        recommendation.takeIf { matches.isNotEmpty() }?.let { it to matches }
    }
    val visible = if (available.isEmpty()) {
        emptyList()
    } else {
        List(minOf(RECOMMENDATION_BATCH_SIZE, available.size)) { index ->
            available[(batch * RECOMMENDATION_BATCH_SIZE + index) % available.size]
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            FilledTonalButton(
                onClick = onCreate,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.tasks_recommended_create))
            }
        }
        when {
            !connectorsLoaded -> item {
                Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
            available.isEmpty() -> item {
                EmptyCard(
                    stringResource(R.string.tasks_recommended_empty_title),
                    stringResource(R.string.tasks_recommended_empty_body),
                )
            }
            else -> items(visible, key = { it.first.id }) { (recommendation, matches) ->
                val alreadyAdded = tasks.any { it.title == stringResource(recommendation.titleRes) }
                RecommendationCard(
                    recommendation = recommendation,
                    connectorNames = matches.map { it.displayName?.takeIf(String::isNotBlank) ?: it.kind },
                    alreadyAdded = alreadyAdded,
                    onAdd = { onAdd(recommendation, matches) },
                )
            }
        }
        if (connectorsLoaded && available.isNotEmpty()) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    TextButton(onClick = { batch++ }) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.tasks_recommended_shuffle))
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendationCard(
    recommendation: TaskRecommendation,
    connectorNames: List<String>,
    alreadyAdded: Boolean,
    onAdd: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
    ) {
        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(15.dp), color = recommendationColor(recommendation.kind)) {
                Icon(
                    recommendation.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp).size(24.dp),
                )
            }
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(recommendation.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(recommendation.descriptionRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    stringResource(R.string.tasks_recommended_via, connectorNames.joinToString(" / ")),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.size(10.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.clickable(enabled = !alreadyAdded, onClick = onAdd),
            ) {
                if (alreadyAdded) {
                    Icon(
                        Icons.Filled.TaskAlt,
                        stringResource(R.string.tasks_recommended_added),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(13.dp).size(22.dp),
                    )
                } else {
                    Icon(
                        Icons.Filled.Add,
                        stringResource(R.string.tasks_recommended_add),
                        modifier = Modifier.padding(13.dp).size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun recommendationColor(kind: RecommendationKind): Color = when (kind) {
    RecommendationKind.NEWS -> MaterialTheme.colorScheme.primaryContainer
    RecommendationKind.MAIL -> MaterialTheme.colorScheme.secondaryContainer
    RecommendationKind.READING -> MaterialTheme.colorScheme.tertiaryContainer
    RecommendationKind.WEATHER -> MaterialTheme.colorScheme.primaryContainer
}

@Composable
private fun NaturalTaskPage(
    initialDescription: String,
    target: AutomationTaskEntity?,
    processing: Boolean,
    deleting: Boolean,
    error: com.octopmobile.app.data.remote.ApiError?,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
    onDelete: (AutomationTaskEntity) -> Unit,
) {
    var description by rememberSaveable(initialDescription) { mutableStateOf(initialDescription) }
    var confirmDelete by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val examples = if (target == null) {
        listOf(
            Icons.Filled.AutoAwesome to stringResource(R.string.tasks_natural_example_mail),
            Icons.Filled.AutoAwesome to stringResource(R.string.tasks_natural_example_calendar),
            Icons.Filled.Celebration to stringResource(R.string.tasks_natural_example_weekend),
        )
    } else {
        listOf(
            Icons.Filled.AutoAwesome to stringResource(R.string.tasks_natural_edit_time),
            Icons.Filled.AutoAwesome to stringResource(
                if (target.status == AutomationTaskStatus.PAUSED) R.string.tasks_natural_edit_resume else R.string.tasks_natural_edit_pause,
            ),
            Icons.Filled.AutoAwesome to stringResource(R.string.tasks_natural_edit_delete),
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                        MaterialTheme.colorScheme.background,
                    ),
                ),
            )
            .imePadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.46f)) {
                IconButton(onClick = onDismiss, enabled = !processing) {
                    Icon(
                        Icons.Filled.Close,
                        stringResource(
                            if (target == null) R.string.tasks_natural_close else R.string.tasks_natural_edit_close,
                        ),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(if (target == null) R.string.tasks_natural_page_title else R.string.tasks_natural_edit_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.weight(1f))
            target?.let {
                IconButton(
                    onClick = { confirmDelete = true },
                    enabled = !processing && !deleting,
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        Column(
            modifier = if (target == null) {
                Modifier.align(Alignment.CenterStart).padding(horizontal = 18.dp)
            } else {
                Modifier
                    .fillMaxSize()
                    .padding(start = 18.dp, end = 18.dp, top = 92.dp, bottom = 132.dp)
                    .verticalScroll(rememberScrollState())
            },
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            target?.let {
                CurrentTaskCard(it)
            }
            examples.forEach { (icon, text) ->
                Surface(
                    modifier = Modifier.clickable(enabled = !processing) {
                        description = text
                        focusRequester.requestFocus()
                    },
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.74f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(icon, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(10.dp))
                        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Column(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.End,
        ) {
            if (processing || error != null) {
                Text(
                    stringResource(
                        when {
                            error != null && target != null -> R.string.tasks_natural_edit_failed
                            error != null -> R.string.tasks_natural_failed
                            target == null -> R.string.tasks_natural_creating
                            else -> R.string.tasks_natural_updating
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 5.dp,
            ) {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    enabled = !processing,
                    placeholder = {
                        Text(stringResource(if (target == null) R.string.tasks_natural_hint else R.string.tasks_natural_edit_hint))
                    },
                    minLines = 1,
                    maxLines = 3,
                    shape = RoundedCornerShape(28.dp),
                    trailingIcon = {
                        Surface(
                            shape = CircleShape,
                            color = if (description.isNotBlank() && !processing) {
                                MaterialTheme.colorScheme.onSurface
                            } else MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            IconButton(
                                onClick = { onSubmit(description) },
                                enabled = description.isNotBlank() && !processing,
                            ) {
                                if (processing) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        stringResource(if (target == null) R.string.tasks_natural_send else R.string.tasks_natural_edit_send),
                                        tint = if (description.isNotBlank()) MaterialTheme.colorScheme.surface else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                )
            }
        }
    }

    if (confirmDelete && target != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.action_delete)) },
            text = { Text(stringResource(R.string.tasks_delete_message, target.title)) },
            confirmButton = {
                TextButton(
                    enabled = !deleting,
                    onClick = {
                        confirmDelete = false
                        onDelete(target)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun CurrentTaskCard(task: AutomationTaskEntity) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.76f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.48f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 17.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                taskDisplayTitle(task),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                humanSchedule(task.scheduleRule),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                stringResource(R.string.tasks_prompt_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                cleanAutomationTaskText(task.prompt),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal enum class AutomationTaskBucket(val labelRes: Int) {
    FAILED(R.string.tasks_group_failed),
    TODAY(R.string.tasks_group_today),
    NEXT_SEVEN_DAYS(R.string.tasks_group_week),
    LATER(R.string.tasks_group_later),
    PAUSED(R.string.tasks_status_paused),
}

internal data class AutomationTaskGroup(
    val bucket: AutomationTaskBucket,
    val tasks: List<AutomationTaskEntity>,
)

internal fun groupAutomationTasks(
    tasks: List<AutomationTaskEntity>,
    nowMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): List<AutomationTaskGroup> {
    val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    val grouped = tasks.groupBy { task -> taskBucket(task, today, zoneId, nowMillis) }
    return AutomationTaskBucket.entries.mapNotNull { bucket ->
        grouped[bucket]?.takeIf(List<AutomationTaskEntity>::isNotEmpty)?.let { groupedTasks ->
            AutomationTaskGroup(bucket, groupedTasks)
        }
    }
}

private fun taskBucket(
    task: AutomationTaskEntity,
    today: LocalDate,
    zoneId: ZoneId,
    nowMillis: Long,
): AutomationTaskBucket {
    if (task.status == AutomationTaskStatus.PAUSED) return AutomationTaskBucket.PAUSED
    if (
        task.status == AutomationTaskStatus.BLOCKED ||
        isRecentAutomationFailure(task, nowMillis)
    ) {
        return AutomationTaskBucket.FAILED
    }
    val nextRun = task.nextRunAt ?: return AutomationTaskBucket.LATER
    val nextDate = Instant.ofEpochMilli(nextRun).atZone(zoneId).toLocalDate()
    val daysUntilRun = ChronoUnit.DAYS.between(today, nextDate)
    return when {
        daysUntilRun <= 0L -> AutomationTaskBucket.TODAY
        daysUntilRun <= 7L -> AutomationTaskBucket.NEXT_SEVEN_DAYS
        else -> AutomationTaskBucket.LATER
    }
}

internal fun isRecentAutomationFailure(
    task: AutomationTaskEntity,
    nowMillis: Long = System.currentTimeMillis(),
): Boolean =
    task.lastStatus == "error" &&
        task.lastRunAt != null &&
        task.lastRunAt!! >= nowMillis - FAILED_TASK_WINDOW_MILLIS

private const val FAILED_TASK_WINDOW_MILLIS = 24L * 60 * 60 * 1000
private const val AUTOMATION_FAILURE_LIMIT = 3

private fun taskDisplayTitle(task: AutomationTaskEntity): String = automationTaskDisplayTitle(
    name = task.title,
    prompt = task.prompt,
    id = task.id,
)

internal fun humanSchedule(raw: String): String = when (val rule = ScheduleRules.parse(raw)) {
    is ScheduleRule.Cron -> humanCron(rule.fields) ?: raw
    is ScheduleRule.Interval -> when {
        rule.seconds % 86_400L == 0L -> "每 ${rule.seconds / 86_400L} 天"
        rule.seconds % 3_600L == 0L -> "每 ${rule.seconds / 3_600L} 小时"
        rule.seconds % 60L == 0L -> "每 ${rule.seconds / 60L} 分钟"
        else -> "每 ${rule.seconds} 秒"
    }
    is ScheduleRule.Once -> rule.epochMillis?.let {
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(it))
    } ?: raw
    is ScheduleRule.Event -> "事件触发"
    is ScheduleRule.Unknown -> rule.raw
}

private fun humanCron(fields: List<String>): String? {
    val minute = fields[0].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
    val hour = fields[1].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
    val time = "%02d:%02d".format(hour, minute)
    return when {
        fields.drop(2).all { it == "*" } -> "每天 $time"
        fields[2] == "*" && fields[3] == "*" && fields[4].toIntOrNull() in 0..7 -> {
            val weekday = listOf("日", "一", "二", "三", "四", "五", "六")[fields[4].toInt() % 7]
            "每周$weekday $time"
        }
        fields[2].toIntOrNull() in 1..31 && fields[3] == "*" && fields[4] == "*" -> {
            "每月 ${fields[2]} 日 $time"
        }
        else -> null
    }
}

private const val TASK_STATUS_ERROR = "error"
private const val RECOMMENDATION_BATCH_SIZE = 3
