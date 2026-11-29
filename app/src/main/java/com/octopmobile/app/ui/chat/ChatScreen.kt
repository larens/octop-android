package com.octopmobile.app.ui.chat

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardVoice
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.MarkdownTypography
import com.mikepenz.markdown.model.State
import com.mikepenz.markdown.model.rememberMarkdownState
import com.octopmobile.app.OctopApp
import com.octopmobile.app.R
import com.octopmobile.app.data.attachments.AttachmentRefs
import com.octopmobile.app.data.db.AttachmentEntity
import com.octopmobile.app.data.db.CompactMarkerEntity
import com.octopmobile.app.data.db.MessageEntity
import com.octopmobile.app.data.db.MessageStatus
import com.octopmobile.app.data.db.ThreadEntity
import com.octopmobile.app.data.model.HitlPending
import com.octopmobile.app.data.model.ChatArtifact
import com.octopmobile.app.data.model.HitlQuestion
import com.octopmobile.app.data.model.HitlQuestionAnswer
import com.octopmobile.app.data.model.HitlQuestionOption
import com.octopmobile.app.data.model.Part
import com.octopmobile.app.data.model.PartType
import com.octopmobile.app.data.model.PartsCodec
import com.octopmobile.app.data.model.UploadedAttachment
import com.octopmobile.app.data.model.formatQuestionAnswers
import com.octopmobile.app.data.remote.dto.AgentDto
import com.octopmobile.app.data.remote.dto.DispatchPlanDto
import com.octopmobile.app.data.remote.dto.DispatchPlanItemDto
import com.octopmobile.app.data.remote.dto.TaskApprovalDto
import com.octopmobile.app.data.remote.dto.HitlDecision
import com.octopmobile.app.data.repo.ConversationTurn
import com.octopmobile.app.data.ws.ChatSocket
import com.octopmobile.app.service.TurnService
import com.octopmobile.app.ui.AppActions
import com.octopmobile.app.ui.PendingChatStart
import com.octopmobile.app.ui.asText
import com.octopmobile.app.ui.threads.ThreadsViewModel
import com.octopmobile.app.ui.workbench.WorkbenchBottomBar
import com.octopmobile.app.ui.workbench.WorkbenchTab
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import java.io.File
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 单会话页（docs/spec.md §18 M1–M3）。
 *
 * M1 做「看」：历史分页 + `token` / `reasoning` 流式渲染 + 连接状态。
 * M2 做「写」：输入栏发 `user_turn`、回合中置灰并可 `cancel`、附件上传、工具调用折叠卡、
 * HITL 确认卡（挂起期间输入栏同样禁用 —— 服务端会以 `hitl_paused` 拒绝新回合）。
 * M3 做「手感」：气泡骨架屏 + 顶部细进度条（去掉全屏转圈）、底部 32dp 死区的滚动跟随。
 *
 * 消息正文存在 Room 里，这里只负责把 `parts_json` 解析成气泡；解析结果按 `partsJson`
 * 记忆化，所以流式期间只有最后一条消息在重新解析（spec §12）。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    agentId: String,
    threadId: String,
    onOpenThread: (agentId: String, threadId: String) -> Unit,
    onOpenWorkbenchTab: (WorkbenchTab) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * 工作台里的主会话会一直组合着，只靠可见性切换；切到别的 Tab 时用它收掉
     * 输入法焦点，避免键盘跟着留在后台页面。
     */
    active: Boolean = true,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val container = remember(context) { (context.applicationContext as OctopApp).container }
    // 工作台内嵌时 ViewModelStore 是工作台入口共用的，必须把会话 id 放进 key；
    // 否则主会话指针变化后仍会拿到上一个 Thread 的 ViewModel。
    val viewModel: ChatViewModel = viewModel(
        key = "chat:$agentId:$threadId",
        factory = ChatViewModel.factory(agentId, threadId),
    )
    val threadsViewModel: ThreadsViewModel = viewModel(factory = ThreadsViewModel.Factory)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.reconnect()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            // 离开会话页就意味着连接要断（ViewModel 被清、socket 关掉），通知没有理由继续挂着。
            TurnService.stop(context)
            // onCleared 里 viewModelScope 已取消，空会话清理必须赶在它之前发出。
            viewModel.deleteUntouchedAutoConversation()
        }
    }

    val state = viewModel.uiState
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val thread by viewModel.thread.collectAsStateWithLifecycle()
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val turnActive by viewModel.turnActive.collectAsStateWithLifecycle()
    val pending by viewModel.hitl.collectAsStateWithLifecycle()
    val activeRouterTasks by viewModel.activeRouterTasks.collectAsStateWithLifecycle()
    val routerTaskResult by viewModel.routerTaskResult.collectAsStateWithLifecycle()
    val dispatchPlan by viewModel.dispatchPlan.collectAsStateWithLifecycle()
    val dispatchPlanBusy by viewModel.dispatchPlanBusy.collectAsStateWithLifecycle()
    val taskApprovals by viewModel.taskApprovals.collectAsStateWithLifecycle()
    val taskApprovalBusy by viewModel.taskApprovalBusy.collectAsStateWithLifecycle()
    val attachments by viewModel.attachments.collectAsStateWithLifecycle()
    val generatedArtifacts by viewModel.artifacts.collectAsStateWithLifecycle()
    val previewingArtifactKey by viewModel.previewingArtifactKey.collectAsStateWithLifecycle()
    val sharingArtifactKey by viewModel.sharingArtifactKey.collectAsStateWithLifecycle()
    val artifactShare by viewModel.artifactShare.collectAsStateWithLifecycle()
    val artifactPreview by viewModel.artifactPreview.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val deletingTurnIds by viewModel.deletingTurnIds.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val cachedAttachments by viewModel.cachedAttachments.collectAsStateWithLifecycle()
    val compactMarkers by viewModel.compactMarkers.collectAsStateWithLifecycle()
    val mentionable by viewModel.mentionable.collectAsStateWithLifecycle()
    val routerTaskBusy by viewModel.routerTaskBusy.collectAsStateWithLifecycle()
    val assignableAgents = remember(mentionable) {
        mentionable.filter { it.kind != "team" }
    }
    val threadListState = threadsViewModel.uiState
    val historyThreads by threadsViewModel.threads.collectAsStateWithLifecycle()
    val archivedThreads by threadsViewModel.archivedThreads.collectAsStateWithLifecycle()
    // 系统入口（快捷方式 / 分享）带进来的动作，见下面的 LaunchedEffect（spec §14）。
    val chatStart by PendingChatStart.pending.collectAsStateWithLifecycle()

    // 抽屉里的改名 / 置顶 / 删除失败走 `ThreadsUiState.notice`：会话页没有列表上的
    // 错误区域可看，得用一次性 Toast 接住（跟旧列表页的提示一致）。
    val threadNotice = threadListState.notice?.asText()
    LaunchedEffect(threadNotice) {
        if (threadNotice == null) return@LaunchedEffect
        threadsViewModel.consumeNotice()
        Toast.makeText(context, threadNotice, Toast.LENGTH_SHORT).show()
    }

    // 消息与压缩标记合成一条渲染序列，标记插在「第一条晚于它的消息」之前（spec §8.2）。
    val rows = remember(messages, compactMarkers) { buildChatRows(messages, compactMarkers) }
    val hasFeedContent = messages.isNotEmpty()
    var artifactsOpen by remember(threadId) { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ConversationTurn?>(null) }
    var messageDetail by remember(threadId) { mutableStateOf<String?>(null) }

    // 挂起期间服务端会拒绝新回合（`SteerRejectReason.HITL_PAUSED`），所以和「回合中」一样禁用输入。
    val blocked = shouldBlockChatInput(
        turnActive = turnActive,
        hasPendingHitl = pending != null,
        activeRouterTaskCount = activeRouterTasks.size,
    )

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.attach(context, uri)
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.attach(context, uri)
    }
    val voiceNoteRecorder = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        viewModel.attach(context, uri)
    }

    // 拍照快捷方式：`ACTION_IMAGE_CAPTURE` 需要一个可写的 content:// 目标，落在 cacheDir 里。
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = cameraUri
        cameraUri = null
        if (saved && uri != null) viewModel.attach(context, uri)
    }
    fun launchCamera() {
        val uri = runCatching { newCameraUri(context) }.getOrNull()
        if (uri == null) {
            Toast.makeText(context, R.string.err_camera_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        cameraUri = uri
        cameraLauncher.launch(uri)
    }

    fun launchVoiceNoteRecorder() {
        val intent = Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION)
        val available = intent.resolveActivity(context.packageManager) != null
        if (!available) {
            Toast.makeText(context, R.string.err_voice_note_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        voiceNoteRecorder.launch(intent)
    }

    // 清单里声明了 CAMERA，就得先拿到授权，否则 ACTION_IMAGE_CAPTURE 会被系统拒掉。
    val cameraPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) launchCamera() }

    var pendingArtifactDownload by remember { mutableStateOf<ChatArtifact?>(null) }
    val artifactStoragePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val artifact = pendingArtifactDownload
        pendingArtifactDownload = null
        if (granted && artifact != null) {
            viewModel.downloadArtifact(context, artifact)
        } else if (!granted) {
            Toast.makeText(context, R.string.err_storage_denied, Toast.LENGTH_SHORT).show()
        }
    }

    fun downloadArtifact(artifact: ChatArtifact) {
        val needsStorage = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            !hasPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE)
        if (needsStorage) {
            pendingArtifactDownload = artifact
            artifactStoragePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            viewModel.downloadArtifact(context, artifact)
        }
    }

    // 输入框文本：`@专家名` 直接写在正文里（spec §23.5），发送时再解析成 `target_agent_ids`。
    var input by remember { mutableStateOf(TextFieldValue("")) }
    var inputFocused by remember { mutableStateOf(false) }

    // `@专家` 的候选面板（spec §23.5）：内容全部由输入框的当前文本与光标位置推出来，
    // 不额外存一份「已选中」状态 —— 名字就写在正文里，删掉那几个字就等于取消。
    val mentionCandidates = remember(input, mentionable) {
        mentionSuggestions(input, mentionable)
    }

    // 选中一个候选：把光标前那个没写完的 `@查询词` 换成 `@专家名 `，光标落在空格之后。
    fun pickMention(agent: AgentDto) {
        input = insertMention(input, agent)
    }

    // 快捷方式 / 分享的最后一跳：会话已由列表页建好，这里把动作补上（spec §14）。
    // `ready` 是门槛：ViewModel 的仓库是异步就绪的，早于它执行会被 `share` 静默丢掉。
    val ready by viewModel.ready.collectAsStateWithLifecycle()
    LaunchedEffect(chatStart, ready, active) {
        if (!active || !ready) return@LaunchedEffect
        val start = PendingChatStart.take() ?: return@LaunchedEffect
        when (start.action) {
            AppActions.SHARE -> viewModel.share(context, start.text, start.uris, start.todayCardId)

            AppActions.TASK_REPLY -> viewModel.share(
                context,
                start.text,
                emptyList(),
                start.todayCardId,
            )

            AppActions.CAMERA -> if (hasPermission(context, Manifest.permission.CAMERA)) {
                launchCamera()
            } else {
                cameraPermission.launch(Manifest.permission.CAMERA)
            }

            AppActions.REFINE_ARTIFACT -> {
                val text = start.text.orEmpty()
                input = TextFieldValue(text = text, selection = TextRange(text.length))
            }

            // NEW_THREAD 到此为止：一条空会话就是终点，用户自己输入。
            else -> Unit
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val density = LocalDensity.current
    val imeInsetPx = WindowInsets.ime.getBottom(density)
    val navBarsInsetPx = WindowInsets.navigationBars.getBottom(density)
    // 键盘弹出期间导航高度随键盘高度连续收缩（不用布尔切换、避免 0↔全高瞬间跳变的
    // “闪现”）：键盘全开时高度为 0、落在键盘下方，输入区仍由 imePadding 贴住键盘。
    // 高度含导航栏 inset（与 workbench 页的底部栏一致）；「键盘收起 → 输入框回落」不再
    // 叠加第二份 inset，退出编辑态后输入框的高度就是它的默认高度，进入/退出前后一致。
    val navHeightDp = with(density) {
        val full = 80.dp.roundToPx() + navBarsInsetPx
        (full - imeInsetPx).coerceAtLeast(0).toDp()
    }

    fun hideKeyboard() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    LaunchedEffect(active) {
        if (!active) hideKeyboard()
    }

    LaunchedEffect(threadListState.createdThreadId, active) {
        if (!active) return@LaunchedEffect
        val created = threadListState.createdThreadId ?: return@LaunchedEffect
        val selectedAgentId = threadListState.selectedAgentId ?: return@LaunchedEffect
        threadsViewModel.consumeCreated()
        drawerState.close()
        onOpenThread(selectedAgentId, created)
    }

    // 回到前台立刻重连一次（spec §10）：退避等待对「刚恢复网络」这种情况没有意义，
    // 而用户从后台切回来正是最可能刚刚恢复网络的时候。
    // 回合进行中挂一条前台通知，切到后台不会被系统顺手杀掉（spec §14、§19 第 20 条）。
    // 跟着 turnActive 起停，而不是自己判断存活 —— 服务本身不持有连接，只负责让进程活着。
    val turnTitle = thread?.title?.takeIf { it.isNotBlank() } ?: threadId
    LaunchedEffect(turnActive, turnTitle) {
        if (turnActive) {
            TurnService.start(context, threadId, turnTitle)
        } else {
            TurnService.stop(context)
        }
    }

    // 「用户是否还在底部」是唯一的跟随开关（spec §12）：只认离底 32dp 的死区，
    // 不在死区内就不再自动贴底，并浮出「回到最新」按钮。
    val deadZone = with(LocalDensity.current) { SCROLL_DEAD_ZONE.toPx() }
    val atBottom by remember(deadZone) {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf true
            // 长回复本身就是一个很高的 item：只看见它的顶部时，最后一项虽然“可见”，
            // 用户离真正的最新内容还很远。这里要求末项的底边进入死区，才继续自动跟随。
            if (!listState.canScrollForward) return@derivedStateOf true
            val remaining = info.viewportEndOffset - (last.offset + last.size)
            last.index == info.totalItemsCount - 1 &&
                remaining >= 0 &&
                remaining <= deadZone
        }
    }

    // 「load-older」也是 LazyColumn 里的独立一项；算绝对下标时必须带上它。
    val lastItemIndex = rows.lastIndex + if (state.hasMore || state.loadingOlder) 1 else 0

    // 新内容到达时才滚动，且只在用户仍处于死区内时。这里读 atBottom 的当前值（不是在
    // 组合期捕获）—— 用 snapshotFlow 监听它会变成「用户滑到底就强制贴底」，反而抢滚动。
    val stickKey = messages.size to (messages.lastOrNull()?.partsJson?.length ?: 0)
    var positionedOnEntry by remember(threadId) { mutableStateOf(false) }

    // 首次进入必须主动落到最新：LazyColumn 默认从第 0 项开始，历史页一长就会停在旧消息。
    LaunchedEffect(lastItemIndex, hasFeedContent, active) {
        if (positionedOnEntry || !hasFeedContent) return@LaunchedEffect
        if (!active) {
            // 工作台里页面还没显示时先把滚动位置记到最新，第一次真正测量时就不会
            // 先闪一下历史页顶部再跳到底部。
            listState.requestScrollToItem(lastItemIndex)
            positionedOnEntry = true
            return@LaunchedEffect
        }
        snapshotFlow { listState.layoutInfo.totalItemsCount }
            .first { it > lastItemIndex }
        listState.scrollToLatest(lastItemIndex, animate = false)
        positionedOnEntry = true
    }

    // 自己发送时强制落到最新，不依赖“发送前是否在底部”：新行插入的瞬间布局还没更新，
    // atBottom 可能先暂时为 false，等它恢复时用户已经看不到刚发出的内容了。
    var sendScrollRequest by remember(threadId) { mutableStateOf<Pair<Int, String?>?>(null) }
    var sendScrollSeq by remember(threadId) { mutableStateOf(0) }
    LaunchedEffect(sendScrollRequest, active) {
        val request = sendScrollRequest ?: return@LaunchedEffect
        if (!active) return@LaunchedEffect
        val previousId = request.second
        val sentMessages = snapshotFlow { messages }
            .first { list ->
                val previousIndex = previousId?.let { id -> list.indexOfLast { it.id == id } } ?: -1
                list.drop(previousIndex + 1).any { it.role == ROLE_USER }
            }
        val expectedTotal = snapshotFlow {
            val extra = if (viewModel.uiState.hasMore || viewModel.uiState.loadingOlder) 1 else 0
            listState.layoutInfo.totalItemsCount to (sentMessages.size + extra)
        }.first { (actual, expected) -> actual >= expected }
        listState.scrollToLatest(expectedTotal.first - 1, animate = false)
        if (sendScrollRequest == request) sendScrollRequest = null
    }

    LaunchedEffect(stickKey, positionedOnEntry, active) {
        if (active && positionedOnEntry && atBottom && hasFeedContent) {
            listState.scrollToLatest(lastItemIndex, animate = false)
        }
    }

    // 滑到顶部自动续拉更早的一页。这里读 viewModel.uiState 而不是捕获的 state ——
    // LaunchedEffect 的闭包只在首次组合时创建，捕获值会过期。
    LaunchedEffect(listState, active) {
        if (!active) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }
            .collect { index ->
                val current = viewModel.uiState
                if (index <= 1 && current.hasMore && !current.loadingOlder) viewModel.loadOlder()
            }
    }

    val currentModelRef = state.selectedModelRef ?: thread?.modelRef
    val selectedModel = remember(state.modelOptions, currentModelRef) {
        state.modelOptions.firstOrNull { it.modelRef == currentModelRef }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        modifier = modifier,
        gesturesEnabled = active,
        drawerContent = {
            ModalDrawerSheet {
                // 新会话是草稿：首条消息后服务端 id 才定，当前标记要跟绑定后的真实 id 走。
                val currentThreadId = thread?.threadId ?: threadId
                HistoryDrawerContent(
                    threads = historyThreads,
                    archivedThreads = archivedThreads,
                    currentThreadId = currentThreadId,
                    syncing = threadListState.syncing,
                    creating = threadListState.creating,
                    onNewConversation = {
                        if (!threadListState.creating) threadsViewModel.createThread()
                    },
                    onOpenSettings = onOpenSettings,
                    onDeleteThreads = { ids -> ids.forEach(threadsViewModel::delete) },
                    onTogglePin = threadsViewModel::togglePin,
                    onRenameThread = threadsViewModel::rename,
                    onArchiveThread = threadsViewModel::archive,
                    onUnarchiveThread = threadsViewModel::unarchive,
                    onSelectThread = { item ->
                        scope.launch {
                            drawerState.close()
                            // 点当前行只收抽屉；切到别的会话才导航（chat 路由共享同一个
                            // destination id，导航层没法靠 launchSingleTop 区分换会话）。
                            if (item.threadId != currentThreadId) {
                                onOpenThread(item.agentId, item.threadId)
                            }
                        }
                    },
                )
            }
        },
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                ChatHeader(
                    title = thread?.title?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.chat_new_title),
                    turnActive = turnActive,
                    artifactCount = generatedArtifacts.size,
                    connectionColor = connectionColor(connection),
                    onOpenArtifacts = { artifactsOpen = true },
                    onOpenDrawer = {
                        hideKeyboard()
                        scope.launch { drawerState.open() }
                    },
                )
            },
            bottomBar = {
                Column {
                    ChatBottomBar(
                        blocked = blocked,
                        pending = pending,
                        activeRouterTasks = activeRouterTasks,
                        routerTaskResult = routerTaskResult,
                        routerTaskBusy = routerTaskBusy,
                        dispatchPlan = dispatchPlan,
                        dispatchPlanBusy = dispatchPlanBusy,
                        assignableAgents = assignableAgents,
                        onApproveDispatchPlan = viewModel::approveDispatchPlan,
                        onRejectDispatchPlan = viewModel::rejectDispatchPlan,
                        onContinueDispatchPlanBudget = viewModel::continueDispatchPlanBudget,
                        onCancelDispatchPlan = viewModel::cancelDispatchPlan,
                        onDismissDispatchPlan = viewModel::dismissDispatchPlan,
                        onVerifyPlanItem = viewModel::verifyPlanItem,
                        onAcceptPlanHandoff = viewModel::acceptPlanHandoff,
                        onRejectPlanHandoff = viewModel::rejectPlanHandoff,
                        taskApprovals = taskApprovals,
                        taskApprovalBusy = taskApprovalBusy,
                        onApproveTaskApproval = viewModel::approveTaskApproval,
                        onRejectTaskApproval = viewModel::rejectTaskApproval,
                        onDismissRouterTaskResult = viewModel::dismissRouterTaskResult,
                        onContinueRouterTask = viewModel::continueRouterTask,
                        onAssignPlanItem = viewModel::assignPlanItem,
                        attachments = attachments,
                        busy = busy,
                        mentionSuggestions = mentionCandidates,
                        onPickMention = { agent -> pickMention(agent) },
                        canMention = mentionable.isNotEmpty(),
                        modelOptions = state.modelOptions,
                        selectedModel = selectedModel,
                        modelsLoading = state.modelsLoading,
                        onSelectModel = viewModel::selectModel,
                        onSend = { text ->
                            sendScrollSeq += 1
                            sendScrollRequest = sendScrollSeq to messages.lastOrNull()?.id
                            viewModel.send(text)
                        },
                        onCancel = viewModel::cancel,
                        onUploadFile = { filePicker.launch(arrayOf("*/*")) },
                        onUploadImage = {
                            imagePicker.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly,
                                ),
                            )
                        },
                        onTakePhoto = {
                            if (hasPermission(context, Manifest.permission.CAMERA)) {
                                launchCamera()
                            } else {
                                cameraPermission.launch(Manifest.permission.CAMERA)
                            }
                        },
                        onRecordVoiceNote = { launchVoiceNoteRecorder() },
                        input = input,
                        onInputChange = { input = it },
                        inputFocused = inputFocused,
                        onInputFocusChange = { inputFocused = it },
                        onRemove = viewModel::removeAttachment,
                        onResolve = viewModel::resolveHitl,
                    )
                    // 底部导航常驻组合、不随输入态晚出现：键盘弹出时它高度收为 0、落在键盘
                    // 下方被盖住，输入区仍由 imePadding 贴住键盘；键盘收起后导航恢复原高，
                    // 输入框回到底部栏上方的初始位置。
                    WorkbenchBottomBar(
                        current = WorkbenchTab.CHATS,
                        // 从历史会话等独立 chat 路由点回「会话」时也要回到主会话；
                        // 常驻工作台里重复点当前栏只会再走一次同样的栏切换，不会弹新页。
                        onSelect = onOpenWorkbenchTab,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(navHeightDp),
                    )
                }
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .pointerInput(Unit) {
                        detectTapGestures { hideKeyboard() }
                    },
            ) {
            when {
                // 首屏没有本地内容时给气泡骨架屏，不是全屏转圈（spec §12、§19 第 15 条）。
                !hasFeedContent && state.historyLoading -> ChatSkeleton()

                !hasFeedContent && state.error != null -> CenteredNotice(
                    text = state.error!!.asText(),
                    onRetry = viewModel::retry,
                )

                !hasFeedContent -> CenteredNotice(
                    text = stringResource(R.string.chat_no_messages),
                )

                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.hasMore || state.loadingOlder) {
                        item(key = "load-older") {
                            OlderRow(loading = state.loadingOlder, onLoad = viewModel::loadOlder)
                        }
                    }
                    items(rows, key = { it.key }) { row ->
                        when (row) {
                            is ChatRow.Message -> MessageBubble(
                                entities = row.entities,
                                json = container.json,
                                threadId = threadId,
                                cachedAttachments = cachedAttachments,
                                onEnsureAttachment = viewModel::ensureAttachment,
                                // 「重新拉取该轮」= 以服务端为准重取最新一页：本地那半截行会在
                                // 历史占位清理里退场（见 ChatRepository.loadHistory）。
                                onRefetch = viewModel::retry,
                                onMessageTap = ::hideKeyboard,
                                onOpenMessageDetail = { text ->
                                    hideKeyboard()
                                    messageDetail = text
                                },
                                deleting = row.entities.any { it.id in deletingTurnIds },
                                onMessageLongPress = {
                                    if (!blocked) deleteTarget = viewModel.conversationTurn(row.entities.first().id)
                                },
                            )

                            is ChatRow.Compact -> CompactDivider()
                        }
                    }
                }
            }

            // 同步中只给顶部一条细进度条，全页唯一的「忙」提示就是它（spec §12）。
            if (state.historyLoading || state.loadingOlder) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(TOP_PROGRESS_HEIGHT),
                    trackColor = Color.Transparent,
                )
            }

            // 用户上滑离开死区后就不再自动贴底，这时给出回到最新的入口。
            if (!atBottom && hasFeedContent) {
                FilledTonalIconButton(
                    onClick = {
                        scope.launch {
                            listState.scrollToLatest(lastItemIndex, animate = true)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowDownward,
                        contentDescription = stringResource(R.string.chat_back_to_bottom),
                    )
                }
            }

            // 一次性提示排在错误之上：它通常是用户刚做的动作的回执，更需要被看到。
            val noticeText = when (val current = notice) {
                null -> null
                ChatNotice.Queued -> stringResource(R.string.chat_queued)
                ChatNotice.AttachFailed -> stringResource(R.string.chat_attach_failed)
                ChatNotice.TurnDeleted -> stringResource(R.string.chat_turn_deleted)
                ChatNotice.DownloadStarted -> stringResource(R.string.chat_download_started)
                ChatNotice.DownloadFailed -> stringResource(R.string.err_download_failed)
                ChatNotice.PreviewFailed -> stringResource(R.string.chat_artifact_preview_failed)
                ChatNotice.ShareFailed -> stringResource(R.string.chat_artifact_share_failed)
                ChatNotice.ArtifactMissing -> stringResource(R.string.chat_artifact_missing)
                is ChatNotice.Failure -> current.error.asText()
            }
            if (noticeText != null) {
                OverlayNotice(
                    text = noticeText,
                    onDismiss = viewModel::clearNotice,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }

            val streamError = state.streamError
            if (streamError != null) {
                OverlayNotice(
                    text = streamError,
                    error = true,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }
        }
    }

    if (artifactsOpen) {
        ModalBottomSheet(onDismissRequest = { artifactsOpen = false }) {
            ArtifactSheet(
                artifacts = generatedArtifacts,
                previewingKey = previewingArtifactKey,
                sharingKey = sharingArtifactKey,
                onPreview = { artifact ->
                    hideKeyboard()
                    viewModel.previewArtifact(context, artifact)
                },
                onDownload = ::downloadArtifact,
                onShare = { artifact ->
                    if (artifact.isHtml) {
                        viewModel.shareArtifact(artifact)
                    } else {
                        viewModel.shareArtifactFile(context, artifact)
                    }
                },
            )
        }
    }

    artifactPreview?.let { preview ->
        ArtifactPreviewDialog(
            preview = preview,
            onClose = viewModel::closeArtifactPreview,
        )
    }

    messageDetail?.let { text ->
        ChatMessageDetailDialog(
            markdown = text,
            onClose = { messageDetail = null },
        )
    }

    deleteTarget?.let { turn ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.chat_delete_turn_title)) },
            text = { Text(stringResource(R.string.chat_delete_turn_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteTarget = null
                        viewModel.deleteConversationTurn(turn)
                    },
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    artifactShare?.let { link ->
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

// ------------------------------------------------------------------ 输入区

@Composable
private fun ChatHeader(
    title: String,
    turnActive: Boolean,
    artifactCount: Int,
    connectionColor: Color,
    onOpenArtifacts: () -> Unit,
    onOpenDrawer: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 4.dp, top = 4.dp, end = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onOpenDrawer) {
            Icon(
                imageVector = Icons.Filled.Menu,
                contentDescription = stringResource(R.string.chat_more_actions),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
        ) {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Medium,
                ),
            )
            if (turnActive) {
                Text(
                    text = stringResource(R.string.chat_turn_active),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        IconButton(onClick = onOpenArtifacts) {
            Icon(
                imageVector = Icons.Filled.Folder,
                contentDescription = stringResource(
                    R.string.chat_artifacts_open,
                    artifactCount,
                ),
                tint = if (artifactCount > 0) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                },
            )
        }
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(connectionColor),
        )
    }
}

@Composable
private fun HistoryDrawerContent(
    threads: List<ThreadEntity>,
    archivedThreads: List<ThreadEntity>,
    currentThreadId: String,
    syncing: Boolean,
    creating: Boolean,
    onNewConversation: () -> Unit,
    onOpenSettings: () -> Unit,
    onDeleteThreads: (Collection<String>) -> Unit,
    onTogglePin: (ThreadEntity) -> Unit,
    onRenameThread: (String, String) -> Unit,
    onArchiveThread: (String) -> Unit,
    onUnarchiveThread: (String) -> Unit,
    onSelectThread: (ThreadEntity) -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var menuThread by remember { mutableStateOf<ThreadEntity?>(null) }
    var renameThread by remember { mutableStateOf<ThreadEntity?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var archiveThread by remember { mutableStateOf<ThreadEntity?>(null) }
    var deleteThread by remember { mutableStateOf<ThreadEntity?>(null) }
    var restoreThread by remember { mutableStateOf<ThreadEntity?>(null) }
    var showArchived by remember { mutableStateOf(false) }
    val visibleThreads = if (showArchived) archivedThreads else threads
    val groups = remember(visibleThreads) {
        visibleThreads.groupBy { thread ->
            historyGroupFor(thread.pinned, thread.lastActiveAt)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 360.dp)
            .padding(horizontal = 12.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.settings_title),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onNewConversation,
            enabled = !creating,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.threads_new))
        }
        Spacer(Modifier.height(16.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.chat_history_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                modifier = Modifier.weight(1f),
            )
            if (editing) {
                if (selected.isNotEmpty()) {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(
                                R.string.chat_delete_selected,
                                selected.size,
                            ),
                        )
                    }
                }
                IconButton(
                    onClick = {
                        editing = false
                        selected = emptySet()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.chat_history_manage_done),
                    )
                }
            } else {
                IconButton(onClick = { editing = true }) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.chat_history_manage),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (syncing) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                trackColor = Color.Transparent,
            )
            Spacer(Modifier.height(8.dp))
        }
        if (visibleThreads.isEmpty() && showArchived) {
            Text(
                text = stringResource(R.string.chat_history_archived_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        } else if (visibleThreads.isEmpty()) {
            Text(
                text = stringResource(R.string.chat_history_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(HistoryGroup.Pinned, HistoryGroup.Today, HistoryGroup.Yesterday)
                    .plus(groups.keys.filterIsInstance<HistoryGroup.Date>().sortedByDescending { it.dayKey })
                    .distinct()
                    .forEach { group ->
                        val groupThreads = groups[group].orEmpty()
                        if (groupThreads.isEmpty()) return@forEach
                        item(key = "header:${group.key()}") {
                            Text(
                                text = historyGroupTitle(group),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.padding(
                                    horizontal = 12.dp,
                                    vertical = 6.dp,
                                ),
                            )
                        }
                        items(groupThreads, key = { it.threadId }) { item ->
                            val isCurrent = item.threadId == currentThreadId
                            Box {
                                HistoryDrawerRow(
                                    thread = item,
                                    isCurrent = isCurrent,
                                    editing = editing,
                                    checked = selected.contains(item.threadId),
                                    onLongPress = {
                                        if (!editing && !showArchived) menuThread = item
                                    },
                                    onClick = {
                                        if (editing && !isCurrent) {
                                            selected = if (item.threadId in selected) {
                                                selected - item.threadId
                                            } else {
                                                selected + item.threadId
                                            }
                                        } else if (showArchived) {
                                            restoreThread = item
                                        } else if (!editing) {
                                            onSelectThread(item)
                                        }
                                    },
                                )
                                if (menuThread?.threadId == item.threadId) {
                                    HistoryThreadMenu(
                                        thread = item,
                                        onDismiss = { menuThread = null },
                                        onTogglePin = {
                                            menuThread = null
                                            onTogglePin(item)
                                        },
                                        onRename = {
                                            menuThread = null
                                            renameDraft = item.title.orEmpty()
                                            renameThread = item
                                        },
                                        onArchive = {
                                            menuThread = null
                                            archiveThread = item
                                        },
                                        onDelete = {
                                            menuThread = null
                                            deleteThread = item
                                        },
                                    )
                                }
                            }
                        }
                    }
            }
        }
        Spacer(Modifier.height(4.dp))
        TextButton(
            onClick = {
                if (!showArchived) {
                    showArchived = true
                } else {
                    editing = false
                    selected = emptySet()
                    showArchived = false
                }
            },
            enabled = archivedThreads.isNotEmpty() || showArchived,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Icon(
                imageVector = Icons.Filled.Archive,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(
                    if (showArchived) R.string.chat_history_archive_done
                    else R.string.chat_history_show_archived,
                ),
            )
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.chat_history_title)) },
            text = {
                Text(stringResource(R.string.chat_delete_selected_confirm, selected.size))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDeleteThreads(selected)
                        selected = emptySet()
                        editing = false
                    },
                ) {
                    Text(stringResource(R.string.threads_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    renameThread?.let { thread ->
        AlertDialog(
            onDismissRequest = { renameThread = null },
            title = { Text(stringResource(R.string.threads_rename)) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text(stringResource(R.string.threads_rename_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = renameDraft.isNotBlank(),
                    onClick = {
                        val threadId = thread.threadId
                        val title = renameDraft.trim()
                        renameThread = null
                        onRenameThread(threadId, title)
                    },
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameThread = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    archiveThread?.let { thread ->
        AlertDialog(
            onDismissRequest = { archiveThread = null },
            title = { Text(stringResource(R.string.chat_history_archive_title)) },
            text = { Text(stringResource(R.string.chat_history_archive_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        archiveThread = null
                        onArchiveThread(thread.threadId)
                    },
                ) {
                    Text(stringResource(R.string.threads_archive))
                }
            },
            dismissButton = {
                TextButton(onClick = { archiveThread = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    deleteThread?.let { thread ->
        AlertDialog(
            onDismissRequest = { deleteThread = null },
            title = { Text(stringResource(R.string.chat_history_delete_title)) },
            text = { Text(stringResource(R.string.threads_delete_message, thread.title.orEmpty())) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteThread = null
                        onDeleteThreads(setOf(thread.threadId))
                    },
                ) {
                    Text(stringResource(R.string.threads_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteThread = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    restoreThread?.let { thread ->
        AlertDialog(
            onDismissRequest = { restoreThread = null },
            title = { Text(stringResource(R.string.chat_unarchive_title)) },
            text = { Text(stringResource(R.string.chat_unarchive_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        restoreThread = null
                        onUnarchiveThread(thread.threadId)
                    },
                ) {
                    Text(stringResource(R.string.chat_history_unarchive))
                }
            },
            dismissButton = {
                TextButton(onClick = { restoreThread = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun HistoryThreadMenu(
    thread: ThreadEntity,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
) {
    DropdownMenu(
        expanded = true,
        onDismissRequest = onDismiss,
    ) {
        DropdownMenuItem(
            text = {
                Text(stringResource(if (thread.pinned) R.string.threads_unpin else R.string.threads_pin))
            },
            leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
            onClick = onTogglePin,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.threads_rename)) },
            leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
            onClick = onRename,
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(stringResource(R.string.threads_archive)) },
            leadingIcon = { Icon(Icons.Filled.Archive, contentDescription = null) },
            onClick = onArchive,
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(R.string.threads_delete),
                    color = MaterialTheme.colorScheme.error,
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            onClick = onDelete,
        )
    }
}

@Composable
private fun HistoryDrawerRow(
    thread: ThreadEntity,
    isCurrent: Boolean,
    editing: Boolean,
    checked: Boolean,
    onLongPress: () -> Unit,
    onClick: () -> Unit,
) {
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    Box(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = if (checked || isCurrent) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                Color.Transparent
            },
            onClick = onClick,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                if (editing) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onClick() },
                        enabled = !isCurrent,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = thread.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.chat_new_title),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    thread.lastMessage?.takeIf { it.isNotBlank() }?.let { subtitle ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (editing && isCurrent) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.threads_current),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (!editing) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .combinedClickable(
                        onClick = currentOnClick,
                        onLongClick = currentOnLongPress,
                    ),
            )
        }
    }
}

internal const val DAY_IN_MILLIS = 24 * 60 * 60 * 1000L

private fun startOfLocalDay(timestamp: Long): Long =
    Calendar.getInstance().apply {
        timeInMillis = timestamp
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

private fun previousLocalDayStart(dayStart: Long): Long =
    Calendar.getInstance().apply {
        timeInMillis = dayStart
        add(Calendar.DAY_OF_YEAR, -1)
    }.timeInMillis

internal fun historyGroupFor(
    pinned: Boolean,
    lastActiveAt: Long,
    now: Long = System.currentTimeMillis(),
): HistoryGroup {
    if (pinned) return HistoryGroup.Pinned

    val todayStart = startOfLocalDay(now)
    val yesterdayStart = previousLocalDayStart(todayStart)
    return when {
        lastActiveAt >= todayStart -> HistoryGroup.Today
        lastActiveAt >= yesterdayStart -> HistoryGroup.Yesterday
        else -> HistoryGroup.Date(startOfLocalDay(lastActiveAt))
    }
}

internal sealed interface HistoryGroup {
    data object Pinned : HistoryGroup
    data object Today : HistoryGroup
    data object Yesterday : HistoryGroup
    data class Date(val dayKey: Long) : HistoryGroup

    fun key(): String = when (this) {
        Pinned -> "pinned"
        Today -> "today"
        Yesterday -> "yesterday"
        is Date -> "date:$dayKey"
    }
}

@Composable
private fun historyGroupTitle(group: HistoryGroup): String =
    when (group) {
        HistoryGroup.Pinned -> stringResource(R.string.threads_pinned)
        HistoryGroup.Today -> stringResource(R.string.chat_history_today)
        HistoryGroup.Yesterday -> stringResource(R.string.chat_history_yesterday)
        is HistoryGroup.Date -> DateUtils.formatDateTime(
            LocalContext.current,
            group.dayKey + DAY_IN_MILLIS / 2,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_NO_YEAR,
        )
    }

/**
 * 底部输入栏。
 *
 * [blocked]（回合进行中或 HITL 挂起）时输入框与附件按钮置灰、发送键换成中止
 * —— M2 不做 steer，等 `turn.ended` 后才允许再发（docs/spec.md §18.1）。
 */
@Composable
private fun ChatBottomBar(
    blocked: Boolean,
    pending: HitlPending?,
    activeRouterTasks: List<ActiveRouterTask>,
    routerTaskResult: RouterTaskResult?,
    routerTaskBusy: Boolean,
    dispatchPlan: DispatchPlanDto?,
    dispatchPlanBusy: Boolean,
    assignableAgents: List<AgentDto>,
    taskApprovals: List<TaskApprovalDto>,
    taskApprovalBusy: Set<String>,
    onApproveDispatchPlan: () -> Unit,
    onRejectDispatchPlan: () -> Unit,
    onContinueDispatchPlanBudget: () -> Unit,
    onCancelDispatchPlan: () -> Unit,
    onDismissDispatchPlan: () -> Unit,
    onVerifyPlanItem: (String, String, String, List<String>) -> Unit,
    onAcceptPlanHandoff: (String) -> Unit,
    onRejectPlanHandoff: (String) -> Unit,
    onApproveTaskApproval: (TaskApprovalDto) -> Unit,
    onRejectTaskApproval: (TaskApprovalDto) -> Unit,
    onDismissRouterTaskResult: () -> Unit,
    onContinueRouterTask: (String) -> Unit,
    onAssignPlanItem: (String, String) -> Unit,
    attachments: List<UploadedAttachment>,
    busy: Boolean,
    mentionSuggestions: List<AgentDto>,
    onPickMention: (AgentDto) -> Unit,
    canMention: Boolean,
    modelOptions: List<ChatModelOption>,
    selectedModel: ChatModelOption?,
    modelsLoading: Boolean,
    onSelectModel: (String?) -> Unit,
    onSend: (String) -> Unit,
    onCancel: () -> Unit,
    onUploadFile: () -> Unit,
    onUploadImage: () -> Unit,
    onTakePhoto: () -> Unit,
    onRecordVoiceNote: () -> Unit,
    input: TextFieldValue,
    onInputChange: (TextFieldValue) -> Unit,
    inputFocused: Boolean,
    onInputFocusChange: (Boolean) -> Unit,
    onRemove: (UploadedAttachment) -> Unit,
    onResolve: (String, String?) -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // 底部导航的高度已含导航栏 inset（navHeightDp），这里只贴键盘，不再叠一层
                // 导航栏 padding —— 否则键盘收起、imeVisible 翻转的那一拍输入框会再跳高一段，
                // 退出编辑态后回不到“第一次的好位置”。
                .imePadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            taskApprovals.forEach { approval ->
                TaskApprovalCard(
                    approval = approval,
                    busy = approval.approvalId in taskApprovalBusy,
                    onApprove = { onApproveTaskApproval(approval) },
                    onReject = { onRejectTaskApproval(approval) },
                )
                Spacer(Modifier.height(6.dp))
            }
            if (dispatchPlan != null) {
                DispatchPlanCard(
                    plan = dispatchPlan,
                    busy = dispatchPlanBusy,
                    assignableAgents = assignableAgents,
                    onAssign = onAssignPlanItem,
                    onApprove = onApproveDispatchPlan,
                    onReject = onRejectDispatchPlan,
                    onContinueBudget = onContinueDispatchPlanBudget,
                    onCancel = onCancelDispatchPlan,
                    onDismiss = onDismissDispatchPlan,
                    onVerifyItem = onVerifyPlanItem,
                    onAcceptHandoff = onAcceptPlanHandoff,
                    onRejectHandoff = onRejectPlanHandoff,
                )
                Spacer(Modifier.height(6.dp))
            }
            if (activeRouterTasks.isNotEmpty()) {
                ActiveRouterTasksCard(tasks = activeRouterTasks)
                Spacer(Modifier.height(6.dp))
            }
            if (routerTaskResult != null) {
                RouterTaskResultCard(
                    result = routerTaskResult,
                    busy = routerTaskBusy,
                    onDismiss = onDismissRouterTaskResult,
                    onContinue = onContinueRouterTask,
                )
                Spacer(Modifier.height(6.dp))
            }
            if (pending != null) {
                HitlCard(pending = pending, onResolve = onResolve)
            } else {
                // 候选面板紧贴输入框上方：它认的是「正在打的那个 `@`」，弹窗会把它和输入框隔开一屏。
                if (mentionSuggestions.isNotEmpty()) {
                    MentionSuggestions(agents = mentionSuggestions, onPick = onPickMention)
                    Spacer(Modifier.height(6.dp))
                }

                if (busy || attachments.isNotEmpty()) {
                    AttachmentRow(
                        attachments = attachments,
                        busy = busy,
                        onRemove = onRemove,
                    )
                    Spacer(Modifier.height(6.dp))
                }

                InputRow(
                    blocked = blocked,
                    canSend = attachments.isNotEmpty(),
                    canMention = canMention,
                    modelOptions = modelOptions,
                    selectedModel = selectedModel,
                    modelsLoading = modelsLoading,
                    onSelectModel = onSelectModel,
                    onSend = onSend,
                    onCancel = onCancel,
                    onUploadFile = onUploadFile,
                    onUploadImage = onUploadImage,
                    onTakePhoto = onTakePhoto,
                    onRecordVoiceNote = onRecordVoiceNote,
                    onMention = { onInputChange(input.withMentionTrigger()) },
                    input = input,
                    onInputChange = onInputChange,
                    onInputFocusChange = onInputFocusChange,
                )
            }
        }
    }
}

@Composable
private fun RouterTaskResultCard(
    result: RouterTaskResult,
    busy: Boolean,
    onDismiss: () -> Unit,
    onContinue: (String) -> Unit,
) {
    var followUpOpen by remember(result.taskId) { mutableStateOf(false) }
    var followUpText by remember(result.taskId) { mutableStateOf("") }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (result.failed) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.58f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 9.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(
                        if (result.failed) {
                            R.string.chat_router_task_result_failed
                        } else {
                            R.string.chat_router_task_result_done
                        },
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { followUpOpen = true },
                    enabled = !busy,
                ) {
                    Text(stringResource(R.string.chat_router_task_follow_up))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.chat_router_task_result_dismiss))
                }
            }
            Text(
                text = result.title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            result.assignee?.takeIf { it.isNotBlank() }?.let { assignee ->
                Text(
                    text = stringResource(R.string.chat_router_task_assignee, assignee),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = result.summary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
    }
    if (followUpOpen) {
        AlertDialog(
            onDismissRequest = { if (!busy) followUpOpen = false },
            title = { Text(stringResource(R.string.chat_router_task_follow_up)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.chat_router_task_follow_up_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = followUpText,
                        onValueChange = { followUpText = it },
                        minLines = 2,
                        placeholder = {
                            Text(stringResource(R.string.chat_router_task_follow_up_placeholder))
                        },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onContinue(followUpText)
                        followUpOpen = false
                        followUpText = ""
                    },
                    enabled = !busy && followUpText.isNotBlank(),
                ) {
                    Text(stringResource(R.string.chat_router_task_follow_up_send))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { followUpOpen = false },
                    enabled = !busy,
                ) {
                    Text(stringResource(R.string.chat_dispatch_plan_reassign_cancel))
                }
            },
        )
    }
}

@Composable
internal fun TaskApprovalCard(
    approval: TaskApprovalDto,
    busy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    val actionPreview = approval.action.toString().take(360)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.chat_task_approval_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.chat_task_approval_once),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = approval.taskTitle,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = approval.taskObjective,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(
                    R.string.chat_task_approval_action,
                    approval.actionName,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (actionPreview.isNotBlank()) {
                Text(
                    text = actionPreview,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = stringResource(
                    R.string.chat_task_approval_budget,
                    formatPlanTokens(approval.tokenLimit),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.chat_task_approval_guard),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = onReject,
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.chat_task_approval_reject))
                }
                Button(
                    onClick = onApprove,
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(stringResource(R.string.chat_task_approval_approve))
                    }
                }
            }
        }
    }
}

@Composable
private fun DispatchPlanCard(
    plan: DispatchPlanDto,
    busy: Boolean,
    assignableAgents: List<AgentDto>,
    onAssign: (String, String) -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onContinueBudget: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onVerifyItem: (String, String, String, List<String>) -> Unit,
    onAcceptHandoff: (String) -> Unit,
    onRejectHandoff: (String) -> Unit,
) {
    val budgetRequest = plan.budgetRequest
    var assignTarget by remember(plan.planId) { mutableStateOf<DispatchPlanItemDto?>(null) }
    var verifyTarget by remember(plan.planId) { mutableStateOf<DispatchPlanItemDto?>(null) }
    var expanded by remember(plan.planId, budgetRequest?.requestId) {
        mutableStateOf(false)
    }
    val terminal = plan.status in setOf(
        "rejected",
        "completed",
        "partial",
        "failed",
        "cancelled",
    )
    val succeeded = plan.items.count { it.status == "succeeded" }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f),
        border = BorderStroke(
            1.dp,
            if (plan.status == "awaiting_approval") {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.chat_dispatch_plan_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(
                        if (budgetRequest != null) {
                            R.string.chat_dispatch_plan_budget_waiting
                        } else {
                            planStatusLabel(plan.status)
                        },
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = plan.objective,
                style = MaterialTheme.typography.bodySmall,
                maxLines = if (expanded) 4 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(
                    R.string.chat_dispatch_plan_summary,
                    plan.items.size,
                    formatPlanTokens(plan.hardTokenLimit),
                    formatPlanCost(plan.hardCostLimitMicros),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    R.string.chat_dispatch_plan_rules,
                    plan.maxConcurrency,
                    plan.budgetPreview?.maxAttemptsPerWorker ?: 1,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (plan.status == "awaiting_approval" && plan.budgetPreview != null) {
                Text(
                    text = stringResource(
                        R.string.chat_dispatch_plan_remaining,
                        formatPlanTokens(plan.budgetPreview.userRemainingTokens),
                        formatPlanTokens(plan.budgetPreview.agentRemainingTokens),
                        formatPlanTokens(plan.budgetPreview.globalRemainingTokens),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (plan.budgetExtensionCount > 0) {
                Text(
                    text = stringResource(
                        R.string.chat_dispatch_plan_budget_extended,
                        formatPlanTokens(plan.budgetExtendedTokens),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (budgetRequest != null) {
                Text(
                    text = stringResource(
                        R.string.chat_dispatch_plan_budget_request,
                        budgetRequest.title,
                        formatPlanTokens(budgetRequest.usedTokens),
                        formatPlanTokens(budgetRequest.oldTokenLimit),
                        formatPlanTokens(budgetRequest.requestedTokens),
                        formatPlanTokens(budgetRequest.proposedTokenLimit),
                        formatPlanCost(budgetRequest.requestedCostMicros),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = stringResource(
                        R.string.chat_dispatch_plan_budget_available,
                        formatPlanTokens(budgetRequest.remainingUserTokens),
                        formatPlanTokens(budgetRequest.remainingAgentTokens),
                        formatPlanTokens(budgetRequest.remainingGlobalTokens),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!budgetRequest.canContinue) {
                    Text(
                        text = stringResource(R.string.chat_dispatch_plan_budget_unavailable),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            if (plan.status in setOf("executing", "approved")) {
                LinearProgressIndicator(
                    progress = {
                        if (plan.items.isEmpty()) 0f else succeeded.toFloat() / plan.items.size
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                )
                Text(
                    text = stringResource(
                        R.string.chat_dispatch_plan_progress,
                        succeeded,
                        plan.items.size,
                        formatPlanTokens(plan.actualTokens),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (plan.succeededItemCount > 0) {
                Text(
                    text = stringResource(
                        R.string.chat_dispatch_plan_acceptance_summary,
                        plan.verifiedItemCount,
                        plan.succeededItemCount,
                        plan.pendingAcceptanceCount,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (plan.acceptanceStatus == "verified") {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            if (plan.resultSummary.isUserFacingPlanSummary() && terminal) {
                Text(
                    text = plan.resultSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (plan.status in setOf("failed", "partial")) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
            if (plan.items.isNotEmpty()) {
                TextButton(
                    onClick = { expanded = !expanded },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(
                            if (expanded) {
                                R.string.chat_dispatch_plan_collapse
                            } else {
                                R.string.chat_dispatch_plan_expand
                            },
                        ),
                    )
                }
            }
            if (expanded) {
                Column(
                    modifier = Modifier
                        .heightIn(max = 180.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    plan.items.forEach { item ->
                        DispatchPlanItemRow(
                            item = item,
                            waitingForBudget = budgetRequest?.planItemId == item.planItemId,
                            canAssign = plan.status == "awaiting_approval" && !busy,
                            onAssign = { assignTarget = item },
                            onVerify = { verifyTarget = item },
                            onAcceptHandoff = { onAcceptHandoff(item.planItemId) },
                            onRejectHandoff = { onRejectHandoff(item.planItemId) },
                        )
                    }
                }
            }
            when {
                budgetRequest != null -> Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.chat_dispatch_plan_budget_abandon))
                    }
                    Button(
                        onClick = onContinueBudget,
                        enabled = !busy && budgetRequest.canContinue,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(stringResource(R.string.chat_dispatch_plan_budget_continue))
                        }
                    }
                }

                plan.status == "awaiting_approval" -> Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.chat_dispatch_plan_reject))
                    }
                    Button(
                        onClick = onApprove,
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(stringResource(R.string.chat_dispatch_plan_approve))
                        }
                    }
                }

                plan.status in setOf("executing", "approved") -> TextButton(
                    onClick = onCancel,
                    enabled = !busy,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(stringResource(R.string.chat_dispatch_plan_cancel))
                }

                terminal -> TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(stringResource(R.string.chat_dispatch_plan_dismiss))
                }
            }
        }
    }
    assignTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { assignTarget = null },
            title = { Text(stringResource(R.string.chat_dispatch_plan_reassign_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (assignableAgents.isEmpty()) {
                        Text(
                            text = stringResource(R.string.chat_dispatch_plan_reassign_empty),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else {
                        assignableAgents.forEach { agent ->
                            TextButton(
                                onClick = {
                                    onAssign(item.key, agent.agentId)
                                    assignTarget = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = agent.name?.takeIf { it.isNotBlank() }
                                        ?: agent.agentId,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { assignTarget = null }) {
                    Text(stringResource(R.string.chat_dispatch_plan_reassign_cancel))
                }
            },
        )
    }
    verifyTarget?.let { item ->
        PlanItemVerificationDialog(
            item = item,
            onDismiss = { verifyTarget = null },
            onDecision = { decision, note, refs ->
                onVerifyItem(item.planItemId, decision, note, refs)
                verifyTarget = null
            },
        )
    }
}

@Composable
private fun DispatchPlanItemRow(
    item: DispatchPlanItemDto,
    waitingForBudget: Boolean,
    canAssign: Boolean,
    onAssign: () -> Unit,
    onVerify: () -> Unit,
    onAcceptHandoff: () -> Unit,
    onRejectHandoff: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(7.dp)
                .clip(CircleShape)
                .background(
                    when (item.status) {
                        "succeeded" -> MaterialTheme.colorScheme.primary
                        "failed", "cancelled" -> MaterialTheme.colorScheme.error
                        "running", "retrying" -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.outline
                    },
                ),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(
                        if (waitingForBudget) {
                            R.string.chat_dispatch_plan_budget_waiting
                        } else {
                            planItemStatusLabel(item.status)
                        },
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val dependencyText = item.dependsOn.takeIf { it.isNotEmpty() }?.joinToString(" + ")
            val assignee = item.workerAgentName?.takeIf { it.isNotBlank() }
                ?: item.workerAgentId?.takeIf { it.isNotBlank() }
            Text(
                text = buildString {
                    append(
                        stringResource(
                            R.string.chat_dispatch_plan_item_usage,
                            formatPlanTokens(item.actualTokens),
                            formatPlanTokens(item.tokenLimit),
                        ),
                    )
                    if (item.attemptCount > 0) {
                        append(" · ")
                        append(
                            stringResource(
                                R.string.chat_dispatch_plan_item_attempts,
                                item.attemptCount,
                            ),
                        )
                    }
                    if (!dependencyText.isNullOrBlank()) {
                        append(" · ")
                        append(
                            stringResource(
                                R.string.chat_dispatch_plan_item_after,
                                dependencyText,
                            ),
                        )
                    }
                    if (!assignee.isNullOrBlank()) {
                        append(" · ")
                        append(
                            stringResource(
                                R.string.chat_router_task_assignee,
                                assignee,
                            ),
                        )
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val roleName = item.roleCard.displayName.takeIf { it.isNotBlank() }
            if (!roleName.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.chat_dispatch_plan_role, roleName),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (item.acceptanceCriteria.isNotBlank()) {
                Text(
                    text = stringResource(
                        R.string.chat_dispatch_plan_acceptance,
                        item.acceptanceCriteria,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            when (item.acceptanceStatus) {
                "submitted", "pending" -> if (
                    item.status == "succeeded" &&
                    (item.acceptanceCriteria.isNotBlank() ||
                        item.evidenceRequired.isNotEmpty())
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.chat_dispatch_plan_acceptance_pending),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onVerify,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.height(26.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.chat_dispatch_plan_acceptance_review),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }

                "verified" -> Text(
                    text = stringResource(R.string.chat_dispatch_plan_acceptance_verified),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )

                "rejected" -> Text(
                    text = stringResource(R.string.chat_dispatch_plan_acceptance_rejected),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (item.evidenceRefs.isNotEmpty()) {
                Text(
                    text = stringResource(
                        R.string.chat_dispatch_plan_evidence,
                        item.evidenceRefs.joinToString(" · "),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.handoffStatus == "proposed") {
                Text(
                    text = stringResource(
                        R.string.chat_dispatch_plan_handoff,
                        item.handoffRole,
                        item.handoffReason,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = onRejectHandoff,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.height(26.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.chat_dispatch_plan_handoff_reject),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    TextButton(
                        onClick = onAcceptHandoff,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.height(26.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.chat_dispatch_plan_handoff_accept),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            } else if (item.handoffStatus == "accepted") {
                Text(
                    text = stringResource(
                        R.string.chat_dispatch_plan_handoff_done,
                        item.handoffRole,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (canAssign) {
                TextButton(
                    onClick = onAssign,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.height(26.dp),
                ) {
                    Text(
                        text = stringResource(R.string.chat_dispatch_plan_reassign),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            if (item.resultSummary.isNotBlank()) {
                Text(
                    text = item.resultSummary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            when (item.workerOutcome) {
                "pass" -> Text(
                    text = stringResource(R.string.chat_dispatch_plan_outcome_pass),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                "need_peer" -> Text(
                    text = stringResource(R.string.chat_dispatch_plan_outcome_need_peer),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

@Composable
private fun PlanItemVerificationDialog(
    item: DispatchPlanItemDto,
    onDismiss: () -> Unit,
    onDecision: (String, String, List<String>) -> Unit,
) {
    var note by remember(item.planItemId) { mutableStateOf("") }
    var evidence by remember(item.planItemId) {
        mutableStateOf(item.evidenceRefs.joinToString("\n"))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chat_dispatch_plan_verify_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.acceptanceCriteria.isNotBlank()) {
                    Text(
                        text = stringResource(
                            R.string.chat_dispatch_plan_acceptance,
                            item.acceptanceCriteria,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedTextField(
                    value = evidence,
                    onValueChange = { evidence = it },
                    label = {
                        Text(stringResource(R.string.chat_dispatch_plan_verify_evidence))
                    },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = {
                        Text(stringResource(R.string.chat_dispatch_plan_verify_note))
                    },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDecision("verified", note, parseEvidenceLines(evidence))
                },
            ) {
                Text(stringResource(R.string.chat_dispatch_plan_verify_pass))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.chat_dispatch_plan_verify_cancel))
                }
                TextButton(
                    onClick = {
                        onDecision("rejected", note, parseEvidenceLines(evidence))
                    },
                ) {
                    Text(
                        text = stringResource(R.string.chat_dispatch_plan_verify_fail),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
    )
}

private fun parseEvidenceLines(text: String): List<String> =
    text.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(20)
        .toList()

private fun planStatusLabel(status: String): Int = when (status) {
    "awaiting_approval" -> R.string.chat_dispatch_plan_awaiting
    "executing", "approved" -> R.string.chat_dispatch_plan_executing
    "completed" -> R.string.chat_dispatch_plan_completed
    "partial" -> R.string.chat_dispatch_plan_partial
    "failed" -> R.string.chat_dispatch_plan_failed
    "rejected" -> R.string.chat_dispatch_plan_rejected
    "cancelled" -> R.string.chat_dispatch_plan_cancelled
    else -> R.string.chat_dispatch_plan_awaiting
}

private fun planItemStatusLabel(status: String): Int = when (status) {
    "waiting_dependency" -> R.string.chat_dispatch_item_waiting
    "ready" -> R.string.chat_dispatch_item_ready
    "queued" -> R.string.chat_router_task_queued
    "running" -> R.string.chat_router_task_running
    "retrying" -> R.string.chat_router_task_retrying
    "succeeded" -> R.string.chat_dispatch_item_done
    "failed" -> R.string.chat_dispatch_item_failed
    "cancelled" -> R.string.chat_dispatch_plan_cancelled
    else -> R.string.chat_dispatch_item_ready
}

private fun formatPlanTokens(tokens: Long): String = when {
    tokens >= 1_000_000 -> String.format(Locale.US, "%.1fM", tokens / 1_000_000.0)
    tokens >= 1_000 -> String.format(Locale.US, "%.1fk", tokens / 1_000.0)
    else -> tokens.toString()
}

private fun formatPlanCost(micros: Long): String =
    if (micros <= 0) {
        "n/a"
    } else {
        String.format(Locale.US, "¥%.4f", micros / 1_000_000.0)
    }

private fun String.isUserFacingPlanSummary(): Boolean {
    if (isBlank()) return false
    if (this in setOf("All Worker steps completed", "No Worker step completed")) return false
    if (this in setOf("Cancelled by the user", "Rejected by the user")) return false
    return !endsWith("Worker steps completed")
}

@Composable
private fun ActiveRouterTasksCard(tasks: List<ActiveRouterTask>) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = stringResource(R.string.chat_background_tasks),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = tasks.size.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            tasks.take(2).forEach { task ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildString {
                                append(stringResource(task.progress.labelRes()))
                                task.assignee?.takeIf { it.isNotBlank() }?.let {
                                    append(" · ")
                                    append(
                                        stringResource(
                                            R.string.chat_router_task_assignee,
                                            it,
                                        ),
                                    )
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (tasks.size > 2) {
                Text(
                    text = stringResource(R.string.chat_more_background_tasks, tasks.size - 2),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun RouterTaskProgress.labelRes(): Int = when (this) {
    RouterTaskProgress.QUEUED -> R.string.chat_router_task_queued
    RouterTaskProgress.RUNNING -> R.string.chat_router_task_running
    RouterTaskProgress.GATHERING -> R.string.chat_router_task_gathering
    RouterTaskProgress.RETRYING -> R.string.chat_router_task_retrying
}

@Composable
private fun InputRow(
    blocked: Boolean,
    canSend: Boolean,
    canMention: Boolean,
    modelOptions: List<ChatModelOption>,
    selectedModel: ChatModelOption?,
    modelsLoading: Boolean,
    onSelectModel: (String?) -> Unit,
    onSend: (String) -> Unit,
    onCancel: () -> Unit,
    onUploadFile: () -> Unit,
    onUploadImage: () -> Unit,
    onTakePhoto: () -> Unit,
    onRecordVoiceNote: () -> Unit,
    onMention: () -> Unit,
    input: TextFieldValue,
    onInputChange: (TextFieldValue) -> Unit,
    onInputFocusChange: (Boolean) -> Unit,
) {
    val sendable = !blocked && (input.text.isNotBlank() || canSend)
    var menuExpanded by remember { mutableStateOf(false) }
    var modelExpanded by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    // 弹层定位要避开键盘：键盘弹出时菜单翻到输入区上方，而不是开到键盘后面。
    val imeBottomPx = WindowInsets.ime.getBottom(LocalDensity.current)

    // 自定义弹层不抢窗口焦点，back 不会自动关菜单，这里显式兜底。
    BackHandler(enabled = menuExpanded || modelExpanded) {
        menuExpanded = false
        modelExpanded = false
    }

    fun submit() {
        if (!sendable) return
        val text = input.text
        onInputChange(TextFieldValue(""))
        onSend(text)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // 输入字段必须保持同一个组合节点：激活/收起只切换配置、不切结构，
        // 否则字段被重建会丢焦点、输入法跟着缩回去。
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = if (focused) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                Color.Transparent
            },
            border = if (focused) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            } else {
                null
            },
        ) {
            Column {
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = onInputChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { state ->
                                focused = state.isFocused
                                if (!state.isFocused) modelExpanded = false
                                onInputFocusChange(state.isFocused)
                            },
                        enabled = !blocked,
                        placeholder = { Text(stringResource(R.string.chat_input_hint_new)) },
                        // 激活后「+」和发送都沉到第二行，输入行只留纯文字、可自适应增高。
                        leadingIcon = if (focused) null else {
                            {
                                IconButton(
                                    onClick = { menuExpanded = true },
                                    enabled = !blocked,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = stringResource(R.string.chat_more_actions),
                                    )
                                }
                            }
                        },
                        trailingIcon = if (focused) null else {
                            {
                                if (blocked) {
                                    IconButton(onClick = onCancel, modifier = Modifier.size(36.dp)) {
                                        Icon(
                                            imageVector = Icons.Filled.Stop,
                                            contentDescription = stringResource(R.string.chat_stop),
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = { submit() },
                                        enabled = sendable,
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = stringResource(R.string.chat_send),
                                            tint = if (sendable) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                LocalContentColor.current
                                            },
                                        )
                                    }
                                }
                            }
                        },
                        minLines = 1,
                        maxLines = 3,
                        shape = RoundedCornerShape(24.dp),
                        // 激活态的外框由外层 Surface 承担，字段自己透明、去边框。
                        colors = if (focused) {
                            OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                            )
                        } else {
                            OutlinedTextFieldDefaults.colors()
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submit() }),
                    )

                    if (!focused) {
                        KeepFocusMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            imeBottomInsetPx = imeBottomPx,
                        ) {
                            AttachmentMenuItems(
                                canMention = canMention,
                                onUploadFile = { menuExpanded = false; onUploadFile() },
                                onUploadImage = { menuExpanded = false; onUploadImage() },
                                onTakePhoto = { menuExpanded = false; onTakePhoto() },
                                onRecordVoiceNote = { menuExpanded = false; onRecordVoiceNote() },
                                onMention = { menuExpanded = false; onMention() },
                            )
                        }
                    }
                }

                if (focused) {
                    // 第二行：附件 + 模型 + 发送/停止，模型直接内置在输入框里。
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 8.dp, bottom = 6.dp),
                    ) {
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                enabled = !blocked,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = stringResource(R.string.chat_more_actions),
                                )
                            }
                            KeepFocusMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                imeBottomInsetPx = imeBottomPx,
                            ) {
                                AttachmentMenuItems(
                                    canMention = canMention,
                                    onUploadFile = { menuExpanded = false; onUploadFile() },
                                    onUploadImage = { menuExpanded = false; onUploadImage() },
                                    onTakePhoto = { menuExpanded = false; onTakePhoto() },
                                    onRecordVoiceNote = { menuExpanded = false; onRecordVoiceNote() },
                                    onMention = { menuExpanded = false; onMention() },
                                )
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                        Box {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(enabled = modelOptions.isNotEmpty() && !blocked) {
                                        modelExpanded = true
                                    },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = when {
                                            modelsLoading -> stringResource(R.string.chat_model_loading)
                                            selectedModel != null -> selectedModel.label
                                            else -> stringResource(R.string.chat_model_auto)
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            KeepFocusMenu(
                                expanded = modelExpanded,
                                onDismissRequest = { modelExpanded = false },
                                imeBottomInsetPx = imeBottomPx,
                            ) {
                                if (selectedModel != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.chat_model_auto)) },
                                        onClick = {
                                            modelExpanded = false
                                            onSelectModel(null)
                                        },
                                    )
                                }
                                modelOptions.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    text = option.providerName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        },
                                        onClick = {
                                            modelExpanded = false
                                            onSelectModel(option.modelRef)
                                        },
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (blocked) {
                            IconButton(onClick = onCancel, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = stringResource(R.string.chat_stop),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { submit() },
                                enabled = sendable,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = stringResource(R.string.chat_send),
                                    tint = if (sendable) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        LocalContentColor.current
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 输入框激活状态下用的“不抢焦点”菜单弹层：DropdownMenu 的 Popup 是 focusable=true，
 *  打开时会拿走窗口焦点、把输入法收起。这里用 focusable=false 的 Popup 渲染同一份菜单内容，
 *  窗口焦点保持在输入框上，键盘不会收起，操作完还能继续编辑。 */
@Composable
private fun KeepFocusMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    imeBottomInsetPx: Int,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!expanded) return
    val density = LocalDensity.current
    Popup(
        popupPositionProvider = object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                // 与 DropdownMenu 相同的弹出习惯：锚点左缘略微左移、优先向下展开，
                // 下方放不下时翻到上方。
                val horizontalMargin = with(density) { 8.dp.roundToPx() }
                val verticalMargin = with(density) { 8.dp.roundToPx() }
                val x = (anchorBounds.left - horizontalMargin)
                    .coerceAtLeast(horizontalMargin)
                    .coerceAtMost(
                        (windowSize.width - horizontalMargin - popupContentSize.width)
                            .coerceAtLeast(horizontalMargin),
                    )
                // 键盘占用的底部区域不可用：放不下就翻到锚点上方。
                val usableBottom = windowSize.height - imeBottomInsetPx.coerceAtLeast(0)
                val belowY = anchorBounds.bottom + verticalMargin
                val fitsBelow = belowY + popupContentSize.height <= usableBottom
                val y = if (fitsBelow) {
                    belowY
                } else {
                    (anchorBounds.top - verticalMargin - popupContentSize.height)
                        .coerceAtLeast(verticalMargin)
                }
                return IntOffset(x, y)
            }
        },
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = false),
    ) {
        Surface(
            shape = MenuDefaults.shape,
            color = MenuDefaults.containerColor,
            shadowElevation = 8.dp,
            tonalElevation = 0.dp,
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                content()
            }
        }
    }
}

/** 附件菜单的五个固定项；激活/收起两个输入布局共用（菜单内容保持一致）。 */
@Composable
private fun AttachmentMenuItems(
    canMention: Boolean,
    onUploadFile: () -> Unit,
    onUploadImage: () -> Unit,
    onTakePhoto: () -> Unit,
    onRecordVoiceNote: () -> Unit,
    onMention: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(R.string.chat_upload_file)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Description,
                contentDescription = null,
            )
        },
        onClick = onUploadFile,
    )
    DropdownMenuItem(
        text = { Text(stringResource(R.string.chat_take_photo)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.PhotoCamera,
                contentDescription = null,
            )
        },
        onClick = onTakePhoto,
    )
    DropdownMenuItem(
        text = { Text(stringResource(R.string.chat_upload_image)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Image,
                contentDescription = null,
            )
        },
        onClick = onUploadImage,
    )
    DropdownMenuItem(
        text = { Text(stringResource(R.string.chat_record_voice_note)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.KeyboardVoice,
                contentDescription = null,
            )
        },
        onClick = onRecordVoiceNote,
    )
    if (canMention) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.chat_mention)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.AlternateEmail,
                    contentDescription = null,
                )
            },
            onClick = onMention,
        )
    }
}

@Composable
private fun AttachmentRow(
    attachments: List<UploadedAttachment>,
    busy: Boolean,
    onRemove: (UploadedAttachment) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
            Text(
                text = stringResource(R.string.chat_uploading),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        attachments.forEach { attachment ->
            AttachmentChip(
                filename = attachment.filename,
                onRemove = { onRemove(attachment) },
            )
        }
    }
}

@Composable
private fun AttachmentChip(filename: String, onRemove: (() -> Unit)?) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                start = 8.dp,
                end = if (onRemove == null) 8.dp else 0.dp,
                top = 3.dp,
                bottom = 3.dp,
            ),
        ) {
            Text(
                text = filename,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 180.dp),
            )
            if (onRemove != null) {
                IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

/** 产物清单放在标题栏入口里，不再占据消息流或输入框上方的固定空间。 */
@Composable
private fun ArtifactSheet(
    artifacts: List<ChatArtifact>,
    previewingKey: String?,
    sharingKey: String?,
    onPreview: (ChatArtifact) -> Unit,
    onDownload: (ChatArtifact) -> Unit,
    onShare: (ChatArtifact) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
    ) {
        Text(
            text = stringResource(R.string.chat_artifacts_title, artifacts.size),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(12.dp))
        if (artifacts.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.chat_artifacts_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.heightIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(artifacts, key = ChatArtifact::key) { artifact ->
                    ArtifactRow(
                        artifact = artifact,
                        previewing = previewingKey == artifact.key,
                        sharing = sharingKey == artifact.key,
                        onPreview = { onPreview(artifact) },
                        onDownload = { onDownload(artifact) },
                        onShare = { onShare(artifact) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtifactRow(
    artifact: ChatArtifact,
    previewing: Boolean,
    sharing: Boolean,
    onPreview: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = artifact.formatLabel.take(4),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artifact.filename,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            if (artifact.isHtml) {
                                R.string.chat_artifact_html_hint
                            } else {
                                R.string.chat_artifact_download_hint
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onPreview,
                    enabled = !previewing,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    if (previewing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.chat_artifact_preview))
                }
                TextButton(
                    onClick = onDownload,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.chat_artifact_download))
                }
                TextButton(
                    onClick = onShare,
                    enabled = !sharing,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    if (sharing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.chat_artifact_share))
                }
            }
        }
    }
}

/**
 * `@专家` 候选列表（spec §23.5）。
 *
 * 摆在输入框正上方而不是弹一个对话框：面板跟着「正在打的那个 `@`」走，弹窗会把它和输入框
 * 隔开一屏，选完还得再关一次。选中后名字落进正文（`@名字`），提交时由 ViewModel 按正文
 * 还原 `target_agent_ids` —— 所以这里不做勾选态，删掉正文里的那几个字就等于取消。
 */
@Composable
private fun MentionSuggestions(agents: List<AgentDto>, onPick: (AgentDto) -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(12.dp),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 200.dp),
        ) {
            items(agents, key = { it.agentId }) { agent ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(agent) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AlternateEmail,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = agent.displayName(),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = agent.description?.takeIf { it.isNotBlank() }
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 光标前是否正处在一次 `@` 提及里 —— 是的话返回查询词（`@` 之后、光标之前的文本）。
 *
 * 只在 `@` 位于词首、且它之后没敲过空白时才成立：敲了空格就说明这句提及已经写完，面板
 * 该收起来，而不是继续拿后面的正文去匹配。有选区时不猜（`@` 与光标的关系不唯一）。
 */
private fun mentionQuery(value: TextFieldValue, candidates: List<AgentDto>): String? {
    if (candidates.isEmpty() || !value.selection.collapsed) return null
    val before = value.text.substring(0, value.selection.end)
    val at = before.lastIndexOf(MENTION_PREFIX)
    if (at < 0) return null
    if (at > 0 && !before[at - 1].isWhitespace()) return null
    val query = before.substring(at + 1)
    return query.takeIf { q -> q.none { it.isWhitespace() } }
}

/** [mentionQuery] 有结果时按名字过滤出的候选，最多 [MAX_MENTION_SUGGESTIONS] 个。 */
private fun mentionSuggestions(
    value: TextFieldValue,
    candidates: List<AgentDto>,
): List<AgentDto> {
    val query = mentionQuery(value, candidates) ?: return emptyList()
    return candidates
        .filter { it.displayName().contains(query, ignoreCase = true) }
        .take(MAX_MENTION_SUGGESTIONS)
}

/** 把光标（或选区）前那个没写完的 `@查询词` 换成 `@专家名 `，光标落在空格之后。 */
private fun insertMention(value: TextFieldValue, agent: AgentDto): TextFieldValue {
    val at = value.text.substring(0, value.selection.min).lastIndexOf(MENTION_PREFIX)
    if (at < 0) return value
    val token = MENTION_PREFIX + agent.displayName() + " "
    val text = value.text.substring(0, at) + token + value.text.substring(value.selection.max)
    return TextFieldValue(text = text, selection = TextRange(at + token.length))
}

/** 在光标（或选区）处打一个 `@` —— `+` 菜单里那个入口就是用它把面板唤出来的。 */
private fun TextFieldValue.withMentionTrigger(): TextFieldValue {
    val start = selection.min
    val end = selection.max
    val text = this.text.substring(0, start) + MENTION_PREFIX + this.text.substring(end)
    return TextFieldValue(text = text, selection = TextRange(start + MENTION_PREFIX.length))
}

/** 候选面板最多列这么多条 —— 超出部分靠继续打字收窄，不做滚动大战。 */
private const val MAX_MENTION_SUGGESTIONS = 6

/**
 * 消息里的附件（spec §13）。
 *
 * 图片在本地有文件时直接内联渲染，否则退回文件名卡片，并在渲染时**按需**去拉一次
 * —— 所以第一次打开是文件名、拉完自动变成图，第二次打开直接命中本地缓存
 * （spec §19 第 18 条）。
 *
 * 刻意不做「先显示网络图、后台再落盘」：那要求把带鉴权的 OkHttp 客户端接进 Coil 的
 * 网络层，而这里的下载本来就要走一遍自己的落盘 + 容量控制，两条路只会互相打架。
 */
@Composable
private fun AttachmentBubble(
    part: Part,
    threadId: String,
    cachedAttachments: Map<String, AttachmentEntity>,
    onEnsure: suspend (String?, String?) -> Unit,
) {
    val ref = part.url
    val id = ref?.let { AttachmentRefs.idOf(threadId, it) }
    val localPath = id?.let { cachedAttachments[it]?.localPath }
    val filename = part.filename.orEmpty()
        .ifBlank { stringResource(R.string.chat_attachment_generic) }
    val isImage = AttachmentRefs.isImage(part.mime)

    if (!isImage || localPath == null) {
        // 只有图片值得下载：非图片在这条界面上本来就只显示文件名，拉下来也无处可用。
        // 没有引用时（刚发出的本地附件、内联帧）同样无从下载。
        if (isImage && localPath == null && ref != null) {
            LaunchedEffect(id) { onEnsure(ref, part.mime) }
        }
        AttachmentChip(filename = filename, onRemove = null)
        return
    }

    AsyncImage(
        model = File(localPath),
        contentDescription = filename,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .widthIn(max = 260.dp)
            .heightIn(max = 240.dp)
            .clip(RoundedCornerShape(8.dp)),
    )
}

// ------------------------------------------------------------------ HITL

/**
 * 人工确认卡。
 *
 * 上游要求**决定条数与动作数严格相等**（`hitl/coordinator.py:197-198`），所以这里用同一个
 * 决定类型覆盖卡片里的全部动作（[ChatViewModel.resolveHitl] 已按此展开）。
 *
 * 拒绝与回答都会被原样注入模型上下文，服务端校验非空 —— 输入框为空时按钮不可点。
 */
@Composable
private fun HitlCard(pending: HitlPending, onResolve: (String, String?) -> Unit) {
    if (pending.isQuestion && pending.questions.isNotEmpty()) {
        QuestionHitlCard(questions = pending.questions, onResolve = onResolve)
    } else {
        ApprovalHitlCard(pending = pending, onResolve = onResolve)
    }
}

/**
 * `ask_user_question` 的结构化选择卡。
 *
 * 手机屏幕不适合把问题、选项说明和自由输入堆成一坨 JSON。这里一次只呈现一道题，
 * 选项是整行可点的大触控目标；多题时用「上一题 / 下一题」组织，最后统一提交。
 */
@Composable
private fun QuestionHitlCard(
    questions: List<HitlQuestion>,
    onResolve: (String, String?) -> Unit,
) {
    var currentIndex by remember(questions) { mutableStateOf(0) }
    var answers by remember(questions) {
        mutableStateOf<Map<String, HitlQuestionAnswer>>(emptyMap())
    }
    val index = currentIndex.coerceIn(questions.indices)
    val question = questions[index]
    val answer = answers[question.id] ?: HitlQuestionAnswer()
    val answerPrefix = stringResource(R.string.chat_hitl_answer_prefix)
    val isLast = index == questions.lastIndex
    val canContinue = !answer.isEmpty

    fun updateAnswer(updated: HitlQuestionAnswer) {
        answers = answers + (question.id to updated)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(28.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = (index + 1).toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.chat_hitl_question_title),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                if (questions.size > 1) {
                    Text(
                        text = stringResource(
                            R.string.chat_hitl_question_progress,
                            index + 1,
                            questions.size,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                question.header?.takeIf { it.isNotBlank() }?.let { header ->
                    Text(
                        text = header,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = question.question,
                    style = MaterialTheme.typography.titleMedium,
                )

                if (question.options.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            if (question.multiSelect) {
                                R.string.chat_hitl_question_multi_hint
                            } else {
                                R.string.chat_hitl_question_single_hint
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(
                        modifier = Modifier.selectableGroup(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        question.options.forEach { option ->
                            QuestionOptionRow(
                                option = option,
                                selected = option.label in answer.selectedLabels,
                                multiSelect = question.multiSelect,
                                onClick = {
                                    val selected = if (question.multiSelect) {
                                        if (option.label in answer.selectedLabels) {
                                            answer.selectedLabels - option.label
                                        } else {
                                            answer.selectedLabels + option.label
                                        }
                                    } else {
                                        listOf(option.label)
                                    }
                                    updateAnswer(answer.copy(selectedLabels = selected))
                                },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = answer.custom,
                    onValueChange = { updateAnswer(answer.copy(custom = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            stringResource(
                                if (question.options.isEmpty()) {
                                    R.string.chat_hitl_question_answer_hint
                                } else {
                                    R.string.chat_hitl_question_note_hint
                                },
                            ),
                        )
                    },
                    minLines = if (question.options.isEmpty()) 3 else 1,
                    maxLines = 4,
                )
            }

            Spacer(Modifier.height(12.dp))
            if (index == 0) {
                Button(
                    onClick = {
                        if (isLast) {
                            val formatted = formatQuestionAnswers(questions, answers)
                            if (formatted.isNotBlank()) {
                                onResolve(
                                    HitlDecision.RESPOND,
                                    answerPrefix + "\n" + formatted,
                                )
                            }
                        } else {
                            currentIndex = index + 1
                        }
                    },
                    enabled = canContinue,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            if (isLast) {
                                R.string.chat_hitl_question_submit
                            } else {
                                R.string.chat_hitl_question_next
                            },
                        ),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { currentIndex = index - 1 },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.chat_hitl_question_back))
                    }
                    Button(
                        onClick = {
                            if (isLast) {
                                val formatted = formatQuestionAnswers(questions, answers)
                                if (formatted.isNotBlank()) {
                                    onResolve(
                                        HitlDecision.RESPOND,
                                        answerPrefix + "\n" + formatted,
                                    )
                                }
                            } else {
                                currentIndex = index + 1
                            }
                        },
                        enabled = canContinue,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            stringResource(
                                if (isLast) {
                                    R.string.chat_hitl_question_submit
                                } else {
                                    R.string.chat_hitl_question_next
                                },
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestionOptionRow(
    option: HitlQuestionOption,
    selected: Boolean,
    multiSelect: Boolean,
    onClick: () -> Unit,
) {
    val display = remember(option.label) { displayOptionLabel(option.label) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                role = if (multiSelect) Role.Checkbox else Role.RadioButton,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            if (multiSelect) {
                Checkbox(checked = selected, onCheckedChange = null)
            } else {
                RadioButton(selected = selected, onClick = null)
            }
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = display.text,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (display.recommended) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.chat_hitl_option_recommended),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                option.description?.takeIf { it.isNotBlank() }?.let { description ->
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ApprovalHitlCard(
    pending: HitlPending,
    onResolve: (String, String?) -> Unit,
) {
    var text by remember(pending) { mutableStateOf("") }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = stringResource(
                    if (pending.isQuestion) R.string.chat_hitl_question_title else R.string.chat_hitl_title,
                ),
                style = MaterialTheme.typography.titleSmall,
            )

            Column(
                modifier = Modifier
                    .heightIn(max = 160.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                pending.actions.forEach { action ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = action.description?.takeIf { it.isNotBlank() } ?: action.name,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    val args = action.args
                    if (!args.isNullOrBlank()) {
                        Text(
                            text = args,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.chat_hitl_reason_hint)) },
                maxLines = 4,
            )

            Spacer(Modifier.height(8.dp))
            if (pending.isQuestion) {
                Button(
                    onClick = { onResolve(HitlDecision.RESPOND, text.trim()) },
                    enabled = text.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.chat_hitl_reply))
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onResolve(HitlDecision.REJECT, text.trim()) },
                        enabled = text.isNotBlank(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.chat_hitl_reject))
                    }
                    if (pending.canApprove) {
                        Button(
                            onClick = { onResolve(HitlDecision.APPROVE, null) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.chat_hitl_approve))
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 消息

@Composable
private fun OlderRow(loading: Boolean, onLoad: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        } else {
            TextButton(onClick = onLoad) {
                Text(stringResource(R.string.chat_load_older))
            }
        }
    }
}

/**
 * 居中占位文案。**故意不带任何进度指示**：忙态一律走顶部细进度条或骨架屏
 * （spec §12、§19 第 15 条「全程不存在全屏转圈」）。
 */
@Composable
private fun CenteredNotice(text: String, onRetry: (() -> Unit)? = null) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (onRetry != null) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onRetry) {
                Text(stringResource(R.string.main_retry))
            }
        }
    }
}

/**
 * 会话骨架屏（spec §12「会话用气泡占位」）。
 *
 * 首次进入会话时本地还没有任何一行可渲染，这里先给出「消息正在到达」的形状 ——
 * 形状与 [MessageBubble] 对齐，左右交错，让首屏就有方向感。
 */
@Composable
private fun ChatSkeleton() {
    val pulse = rememberInfiniteTransition(label = "chat-skeleton")
    val alpha by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "chat-skeleton-alpha",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(SKELETON_BUBBLES) { index ->
            // 每三条有一个「用户」气泡靠右，其余靠左，和真实消息的排布一致
            val isUser = index % 3 == 0
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 340.dp)
                        .fillMaxWidth(if (isUser) 0.45f else 0.7f)
                        .alpha(alpha)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SkeletonLine(fraction = 1f)
                    SkeletonLine(fraction = if (index % 2 == 0) 0.7f else 0.5f)
                }
            }
        }
    }
}

@Composable
private fun SkeletonLine(fraction: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth(fraction)
            .height(12.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.onSurfaceVariant),
    )
}

/** 浮在内容顶部的短提示。比 Snackbar 更适合这里：不需要额外的作用域，也不会盖住输入栏。 */
@Composable
private fun OverlayNotice(
    text: String,
    error: Boolean = false,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (error) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.inverseSurface
        },
        contentColor = if (error) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.inverseOnSurface
        },
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = if (onDismiss == null) 12.dp else 0.dp, top = 6.dp, bottom = 6.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (onDismiss != null) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    entities: List<MessageEntity>,
    json: Json,
    threadId: String,
    cachedAttachments: Map<String, AttachmentEntity>,
    onEnsureAttachment: suspend (String?, String?) -> Unit,
    onRefetch: () -> Unit,
    onMessageTap: () -> Unit,
    onOpenMessageDetail: (String) -> Unit,
    deleting: Boolean,
    onMessageLongPress: () -> Unit,
) {
    // 一个气泡可能由多条本地行合成（见 [buildChatRows]）。按 partsJson 记忆化：流式期间每 ~50ms
    //（spec §12 的合帧间隔）只有最后一条消息的内容变化，其余历史块直接命中缓存，不重新解析。
    val parts = remember(entities) {
        entities.flatMap { PartsCodec.decode(json, it.partsJson) }
    }
    val isUser = entities.first().role == ROLE_USER
    val streaming = entities.any { it.status == MessageStatus.STREAMING }
    // 失败 / 中断按「组里有没有」判断 —— 这一轮被拆成多条行，状态可能落在其中任意一条上。
    val failed = entities.firstOrNull { it.status == MessageStatus.FAILED }
    val interrupted = entities.any { it.status == MessageStatus.INTERRUPTED }
    // parts → 渲染块：把 reasoning 与工具调用并进同一个「思考过程」（见 [toBlocks]）。
    val blocks = remember(parts, streaming) { parts.toBlocks(streaming) }
    val detailText = remember(blocks) {
        blocks.filterIsInstance<MessageBlock.Text>()
            .map { it.text.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n\n")
    }
    val offerDetail = shouldOfferMessageDetails(
        isUser = isUser,
        text = detailText,
        streaming = streaming,
    )
    val pickupCode = remember(parts) { if (isUser) null else pickupCodeFrom(parts) }
    val payment = remember(parts) { if (isUser) null else coffeePaymentFrom(parts) }
    // 这一轮「思考 + 工具」的耗时：见 [thinkingDurationMs]。
    val thinkingDuration = remember(entities) { entities.thinkingDurationMs() }
    val processStartedAt = remember(entities) { entities.minOf(MessageEntity::sortOrder) }

    // 气泡宽度上限跟着系统字号走（spec §12「大字体」、§19 第 22 条）：默认字号下仍是 340dp，
    // 字号放大后要是不放宽，一条正文会被挤成又窄又高的一列。最终宽度仍受所在行的屏宽约束。
    val bubbleMaxWidth = BUBBLE_MAX_WIDTH * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val bubbleColor = if (isUser) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (deleting) 0.45f else 1f)
            .combinedClickable(
                enabled = !deleting && !streaming,
                onClick = {
                    if (offerDetail) onOpenMessageDetail(detailText) else onMessageTap()
                },
                onLongClick = onMessageLongPress,
            ),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = bubbleColor,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.widthIn(max = bubbleMaxWidth),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (parts.isEmpty() && isUser) {
                    // 服务端只给了非正文块（或历史还在投影）时，不留一个完全空白的气泡
                    Text(text = "…", style = MaterialTheme.typography.bodyMedium)
                }

                if (!isUser) {
                    RoundOverview(
                        parts = parts.filter {
                            it.type == PartType.REASONING ||
                                it.type == PartType.TOOL_CALL ||
                                it.type == PartType.TOOL_RESULT
                        },
                        streaming = streaming,
                        startedAt = processStartedAt,
                        durationMs = thinkingDuration,
                    )
                    if (parts.isNotEmpty()) Spacer(Modifier.height(4.dp))
                }

                pickupCode?.let { code ->
                    PickupCodeBanner(code)
                    Spacer(Modifier.height(8.dp))
                }

                payment?.let { checkout ->
                    CoffeePaymentCard(checkout)
                    Spacer(Modifier.height(8.dp))
                }

                blocks.forEach { block ->
                    when (block) {
                        // 整轮过程已由气泡顶部的 [RoundOverview] 统一展示。
                        is MessageBlock.Thinking -> Unit

                        is MessageBlock.Text -> MessageText(
                            text = block.text,
                            caret = block.isTail,
                            streaming = streaming,
                            collapsed = offerDetail,
                            fadeColor = bubbleColor,
                        )

                        is MessageBlock.Attachment -> AttachmentBubble(
                            part = block.part,
                            threadId = threadId,
                            cachedAttachments = cachedAttachments,
                            onEnsure = onEnsureAttachment,
                        )

                        is MessageBlock.Error -> ToolCard(
                            title = block.part.text.orEmpty(),
                            body = null,
                            bodyLabel = stringResource(R.string.chat_tool_result),
                            isError = true,
                        )
                    }
                }

                if (offerDetail) {
                    MessageDetailAction(
                        onClick = { onOpenMessageDetail(detailText) },
                    )
                }

                if (!streaming && failed != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = failed.errorInfo.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                // 半截消息（spec §10、§19 第 11 条）：明确说出「这轮是断的」，并给一个以服务端
                // 为准重取的入口。不自动重取 —— 断流时用户最需要的是先看清眼前这一截。
                if (interrupted) {
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.chat_interrupted),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = stringResource(R.string.chat_refetch_turn),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable(onClick = onRefetch)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageDetailAction(onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        TextButton(
            onClick = onClick,
            contentPadding = PaddingValues(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
        ) {
            Text(
                text = stringResource(R.string.chat_message_detail_action),
                style = MaterialTheme.typography.labelLarge,
            )
            Icon(
                imageVector = Icons.Filled.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun PickupCodeBanner(code: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = stringResource(R.string.chat_pickup_code_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = code,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = stringResource(R.string.chat_pickup_code_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

/**
 * 消息正文，带 spec §12 的两条「长内容保护」：
 *
 * 1. 已落定的长回复默认只露出约 [COLLAPSED_MESSAGE_LINES] 行，完整内容进
 *    [ChatMessageDetailDialog]；极端超长正文仍会先截到 [COLLAPSED_TEXT_CHARS] 字，
 *    避免一条两万字正文的全量布局拖慢滚动（§19 第 17 条）。
 * 2. 超长行交给 Markdown 渲染器：代码块自带横向滚动（`MarkdownCode` 内部就是
 *    `horizontalScroll`），表格自己处理溢出 —— 不再需要按行宽做近似判断。
 *
 * **流式中的那条不折叠**：用户此刻盯着看的就是它；而且合帧后长度每 50ms 都在变，
 * 折叠态会在「够长 / 不够长」之间来回跳。
 */
@Composable
private fun MessageText(
    text: String,
    caret: Boolean,
    streaming: Boolean,
    collapsed: Boolean = false,
    fadeColor: Color = Color.Transparent,
) {
    val collapsible = !collapsed && !streaming && text.length > LONG_TEXT_CHARS
    var expanded by remember { mutableStateOf(false) }
    val shown = if (collapsible && !expanded) text.take(COLLAPSED_TEXT_CHARS) else text
    val body = shown + if (caret) CARET else ""

    val content: @Composable () -> Unit = {
        ChatMarkdownText(
            markdown = body,
            contentColor = LocalContentColor.current,
            bodyStyle = chatMessageBodyStyle(),
        )
    }
    if (collapsed) {
        CollapsedMessageBody(fadeColor = fadeColor, content = content)
    } else {
        content()
    }

    if (collapsible) {
        Text(
            text = if (expanded) {
                stringResource(R.string.chat_text_collapse)
            } else {
                stringResource(R.string.chat_text_expand, text.length)
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clickable { expanded = !expanded }
                .padding(top = 4.dp),
        )
    }
}

/**
 * 长回复在会话流里只占大约十行。外层直接给 Markdown 一个高度上限并裁剪，
 * 底部用气泡底色做渐隐，避免文字在行中间被硬切。
 */
@Composable
private fun CollapsedMessageBody(
    fadeColor: Color,
    content: @Composable () -> Unit,
) {
    val maxHeight = with(LocalDensity.current) {
        (CHAT_MESSAGE_LINE_HEIGHT * COLLAPSED_MESSAGE_LINES.toFloat()).toDp()
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .clipToBounds(),
    ) {
        content()
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(COLLAPSED_MESSAGE_FADE_HEIGHT)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, fadeColor),
                    ),
                ),
        )
    }
}

/**
 * 正文的 Markdown 渲染（spec §7 选型 `multiplatform-markdown-renderer-m3`）。
 *
 * 解析交给 [rememberMarkdownState]：它按内容 `remember` 并在 `Dispatchers.Default` 上异步解析 ——
 * 历史块的内容不变就命中缓存，只有最后那条还在流式的消息会重新解析（spec §12）。
 *
 * 异步解析有个副作用：内容一变，新 state 会先回到 `Loading`。若把 Loading 渲染成空白，
 * 流式期间每 50ms 一次的内容更新都会让气泡塌一下（代码块、表格尤其明显）。所以这里记住
 * 最近一次解析成功的节点，解析没回来时继续渲染它；一次都还没解析出来（首帧）就退回纯文本，
 * 保证任何一帧气泡里都有内容。
 *
 * `modifier` 显式传 `Modifier`：渲染器默认是 `fillMaxSize()`，那会让每条消息的气泡都被撑到宽度上限。
 */
@Composable
internal fun ChatMarkdownText(
    markdown: String,
    contentColor: Color,
    bodyStyle: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    val markdownState = rememberMarkdownState(markdown)
    val parsed by markdownState.state.collectAsState()

    var lastParsed by remember { mutableStateOf<State.Success?>(null) }
    val success = parsed as? State.Success
    SideEffect { if (success != null) lastParsed = success }

    val rendered = success ?: lastParsed
    if (rendered == null) {
        Text(text = markdown, style = bodyStyle, color = contentColor)
        return
    }

    Markdown(
        state = rendered,
        colors = markdownColor(
            text = contentColor,
            // 气泡底色是 `primaryContainer` / `surfaceVariant`，渲染器默认的 `onBackground`
            // 系列在这里对比度不够，一律从气泡的内容色派生。
            codeBackground = contentColor.copy(alpha = 0.10f),
            inlineCodeBackground = contentColor.copy(alpha = 0.10f),
            dividerColor = contentColor.copy(alpha = 0.24f),
            tableBackground = contentColor.copy(alpha = 0.05f),
        ),
        typography = chatMarkdownTypography(bodyStyle),
        modifier = Modifier,
    )
}

/** 主会话正文比通用 `bodyMedium` 大一档，长段主动消息在手机上更好读。 */
@Composable
private fun chatMessageBodyStyle(): TextStyle =
    MaterialTheme.typography.bodyLarge.copy(
        fontSize = 16.sp,
        lineHeight = CHAT_MESSAGE_LINE_HEIGHT,
    )

/**
 * 聊天气泡里的 Markdown 排版：正文尺寸对齐传入的正文样式，各级标题收敛到
 * `title*` 档 —— 渲染器默认把 h1/h2 映射到 `displayLarge`/`displayMedium`，在气泡里会大得离谱。
 */
@Composable
private fun chatMarkdownTypography(body: TextStyle): MarkdownTypography {
    val mono = body.copy(fontFamily = FontFamily.Monospace)
    return markdownTypography(
        h1 = MaterialTheme.typography.titleLarge,
        h2 = MaterialTheme.typography.titleMedium,
        h3 = MaterialTheme.typography.titleSmall,
        h4 = MaterialTheme.typography.titleSmall,
        h5 = MaterialTheme.typography.labelLarge,
        h6 = MaterialTheme.typography.labelLarge,
        text = body,
        paragraph = body,
        ordered = body,
        bullet = body,
        list = body,
        table = body,
        quote = body.copy(fontStyle = FontStyle.Italic),
        code = mono,
        inlineCode = mono,
        link = body.copy(fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline),
    )
}

/**
 * 一条消息的渲染块。[MessageBubble] 先把线性的 parts 归并成块再渲染。
 *
 * 归并的目的是让会话流默认只剩「思考过程（收起的一行）+ 回复正文」：`reasoning` 与工具调用 /
 * 结果并进同一个 [Thinking]，不再让每个工具调用各占一张顶层卡片（spec §11）。
 */
private sealed interface MessageBlock {
    data class Thinking(val parts: List<Part>) : MessageBlock
    data class Text(val text: String, val isTail: Boolean) : MessageBlock
    data class Attachment(val part: Part) : MessageBlock
    data class Error(val part: Part) : MessageBlock
}

/**
 * 把线性的 parts 归并成渲染块：整条消息的 `reasoning` / `tool_call` / `tool_result` 全部收敛进
 * 同一个 [MessageBlock.Thinking]（落在首次出现的位置），`text` / 附件 / 错误各自成块。
 */
private fun List<Part>.toBlocks(streaming: Boolean): List<MessageBlock> {
    // 整条消息的思考与工具收敛成**一块**：不管它们原本是否被正文打断，界面上都只出一个「思考过程」。
    val thinking = filter {
        it.type == PartType.REASONING || it.type == PartType.TOOL_CALL || it.type == PartType.TOOL_RESULT
    }

    val out = mutableListOf<MessageBlock>()
    var thinkingEmitted = false
    forEachIndexed { index, part ->
        when (part.type) {
            // 只在首次遇到思考 / 工具时插入这一块，后续同类片段都归进它里面。
            PartType.REASONING, PartType.TOOL_CALL, PartType.TOOL_RESULT ->
                if (!thinkingEmitted) {
                    out += MessageBlock.Thinking(thinking)
                    thinkingEmitted = true
                }

            PartType.TEXT -> out += MessageBlock.Text(part.text.orEmpty(), streaming && index == lastIndex)

            PartType.ATTACHMENT -> out += MessageBlock.Attachment(part)

            PartType.ERROR -> out += MessageBlock.Error(part)

            else -> Unit
        }
    }
    return out
}

/**
 * 「思考过程」展开后的一条内容：一段思考正文，或一次工具调用（参数 + 结果）。
 *
 * 工具调用的参数 / 结果**不一次铺开**（spec §11）：折叠时只显示工具名，点开这一条才看详情。
 */
private sealed interface ThinkingEntry {
    data class Reasoning(val text: String) : ThinkingEntry
    data class Tool(val name: String, val args: String?, val output: String?, val isError: Boolean) : ThinkingEntry
}

/**
 * 把「思考过程」里的 parts 排成条目：`reasoning` 各成一条；`tool_call` 与其结果合成**一条** ——
 * 上游没把调用 id 带到 part 上，只能按「出现顺序 + 同名」配对。
 *
 * 配不到调用的结果单独成条（历史被截断时会出现），信息不丢。
 */
private fun List<Part>.toThinkingEntries(): List<ThinkingEntry> {
    val results = filter { it.type == PartType.TOOL_RESULT }.toMutableList()
    val out = mutableListOf<ThinkingEntry>()
    forEach { part ->
        when (part.type) {
            PartType.REASONING -> part.text?.takeIf(String::isNotBlank)
                ?.let { out += ThinkingEntry.Reasoning(it) }

            PartType.TOOL_CALL -> {
                val name = part.name.orEmpty()
                val at = results.indexOfFirst { it.name.orEmpty() == name }
                val result = if (at >= 0) results.removeAt(at) else null
                out += ThinkingEntry.Tool(name, part.args, result?.output, result?.errorCode != null)
            }

            else -> Unit
        }
    }
    results.forEach { out += ThinkingEntry.Tool(it.name.orEmpty(), null, it.output, it.errorCode != null) }
    return out
}

/**
 * 这一轮「思考 + 工具」的耗时。
 *
 * 服务端把一轮回复拆成多条消息下发，每条都带毫秒级的 `timestamp`，落到本地的 `sortOrder` 与
 * 实时行（`System.currentTimeMillis()`）同一量纲（见 `ChatRepository.toEntity`）。所以：
 *
 * - **多条**：首末两行的时间差就是从开始思考到正文落定的时长；
 * - **单条**：只有刚刚流完、还没被历史替换掉的那一轮会这样（本地实时行），拿不到分阶段时间戳，
 *   改用「行建立时刻 → 最后一次落库」的差（`updatedAt`）。历史行的 `updatedAt` 等于行自身时间，
 *   差为 0，自然落到 `null`，不会被误算成一条跨越几天的耗时。
 *
 * 不足 [MIN_THINKING_DURATION_MS] 不值得显示，返回 null。
 */
private fun List<MessageEntity>.thinkingDurationMs(): Long? {
    val span = if (size >= 2) {
        last().sortOrder - first().sortOrder
    } else {
        first().updatedAt - first().sortOrder
    }
    return span.takeIf { it >= MIN_THINKING_DURATION_MS }
}

/** 折叠着的思考过程里显示的耗时（`45s` / `1m 20s`；秒级，四舍五入）。 */
@Composable
private fun thinkingDurationLabel(ms: Long): String {
    val total = (ms + 500) / 1000
    val minutes = total / 60
    val seconds = total % 60
    return if (minutes <= 0) {
        stringResource(R.string.chat_duration_seconds, seconds)
    } else {
        stringResource(R.string.chat_duration_minutes, minutes, seconds)
    }
}

/**
 * 「思考过程」折叠区：把一轮里的 `reasoning` 与工具调用 / 结果**并成一块**（spec §11），
 * 默认收起、点标题行展开。
 *
 * 之所以合并：会话流里用户想一眼看到的只有回复正文，模型在想什么属于过程细节 —— 让每个思考 /
 * 工具片段各占一块会把正文挤散。收起时标题给出**整轮思考耗时**（拿不到时只留「思考过程」）；
 * 展开后是思考正文 + 各次工具调用（每次只占一行工具名，各自再点开才看参数 / 结果）。
 */
@Composable
private fun RoundOverview(
    parts: List<Part>,
    streaming: Boolean,
    startedAt: Long,
    durationMs: Long?,
) {
    var expanded by remember { mutableStateOf(false) }
    val entries = remember(parts) { parts.toThinkingEntries() }
    var now by remember(streaming, startedAt) { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(streaming, startedAt) {
        while (streaming) {
            delay(1_000L)
            now = System.currentTimeMillis()
        }
    }
    val elapsed = if (streaming) (now - startedAt).coerceAtLeast(0L) else durationMs
    val status = stringResource(
        if (streaming) R.string.chat_round_running else R.string.chat_round_completed,
    )
    val title = elapsed?.let { "$status · ${thinkingDurationLabel(it)}" } ?: status

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { expanded = !expanded }
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (streaming) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }

        // 正文只在展开时渲染（不预先摆一份）：`reasoning` 与 `tool_call` 的 `args` 都是**流式片段**，
        // 预渲染会让块高随每帧变化（spec §12）。
        if (expanded) {
            if (entries.isEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.chat_round_preparing),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val lastRunningTool = if (streaming) {
                entries.indexOfLast { it is ThinkingEntry.Tool && it.output.isNullOrBlank() }
            } else {
                -1
            }
            entries.forEachIndexed { index, entry ->
                when (entry) {
                    is ThinkingEntry.Reasoning -> {
                        Spacer(Modifier.height(4.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.chat_round_deep_thinking),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = entry.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    is ThinkingEntry.Tool -> ToolEntry(
                        name = entry.name,
                        args = entry.args,
                        output = entry.output,
                        isError = entry.isError,
                        running = index == lastRunningTool,
                    )
                }
            }
        }
    }
}

/**
 * 「思考过程」里的一次工具调用：默认只占一行（工具名），点开才看参数 / 结果 ——
 * 折叠时不再把整段代码记录铺开（spec §11）。
 */
@Composable
private fun ToolEntry(
    name: String,
    args: String?,
    output: String?,
    isError: Boolean,
    running: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    val accent = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    val hasArgs = !args.isNullOrBlank()
    val hasOutput = !output.isNullOrBlank()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(enabled = hasArgs || hasOutput || isError) { expanded = !expanded }
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (running) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = accent,
                )
            } else {
                Icon(
                    imageVector = if (isError) Icons.Filled.Close else Icons.Filled.Check,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = name.ifBlank { stringResource(R.string.chat_tool_call) },
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (hasArgs || hasOutput || isError) {
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        if (isError) {
            Text(
                text = stringResource(R.string.chat_tool_failed),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (expanded) {
            if (hasArgs) {
                Text(
                    text = stringResource(R.string.chat_tool_args),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = args,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = accent,
                )
            }
            if (hasOutput) {
                Text(
                    text = stringResource(R.string.chat_tool_result),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = output,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = accent,
                )
            }
        }
    }
}

/**
 * 消息级错误的折叠卡（`PartType.ERROR`）。
 *
 * 工具调用 / 结果已经并进 [RoundOverview]，不再走这里。错误仍单独成块 —— 它不是「过程细节」，
 * 而是一条需要在会话流里被看见的结果，所以留在顶层：收起时一行、点开看详情。
 */
@Composable
private fun ToolCard(
    title: String,
    body: String?,
    bodyLabel: String,
    isError: Boolean,
) {
    var expanded by remember { mutableStateOf(false) }
    val accent = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    val hasBody = !body.isNullOrBlank()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(enabled = hasBody) { expanded = !expanded }
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Build,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (hasBody) {
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        if (hasBody && expanded) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = bodyLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = body.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = accent,
            )
        }

        if (isError) {
            Text(
                text = stringResource(R.string.chat_tool_failed),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun connectionColor(state: ChatSocket.State) = when (state) {
    is ChatSocket.State.Open -> MaterialTheme.colorScheme.primary
    is ChatSocket.State.Connecting -> MaterialTheme.colorScheme.tertiary
    is ChatSocket.State.Closed -> MaterialTheme.colorScheme.error
    ChatSocket.State.Idle -> MaterialTheme.colorScheme.outline
}

/**
 * 上下文压缩分隔线（docs/spec.md §8.2）。
 *
 * 只说明「这里发生过压缩」，不展开服务端给的摘要：摘要是一段完整叙述，摊在消息流中间会把
 * 对话本身挤散，而它真正的用处是提示用户更早的内容已经不是原文了。
 */
@Composable
private fun CompactDivider() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f))
        Text(
            text = stringResource(R.string.chat_compacted),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        HorizontalDivider(modifier = Modifier.weight(1f))
    }
}

/**
 * 消息流里的一行。
 *
 * 压缩标记与消息混在同一条序列里，LazyColumn 才能统一编号 —— 「回到最新」要滚到的绝对
 * 下标就依赖这个编号（spec §12）。
 */
private sealed interface ChatRow {
    val key: String

    /**
     * 一个气泡。[entities] 是该气泡包含的本地消息行 —— 用户消息恒为单条；服务端把一轮回复拆成
     * 多条下发（`assistant` 的思考 / 工具调用、`tool` 的工具结果、`assistant` 的正文各占一条），
     * 这些连续的非用户行在界面上属于同一个气泡，合并后一轮只出一个「思考过程」折叠区（spec §11）。
     */
    data class Message(val entities: List<MessageEntity>) : ChatRow {
        override val key: String get() = entities.first().id
    }

    /** 同一个毫秒不会被压缩两次，所以时间戳本身足够当稳定 key。 */
    data class Compact(val createdAt: Long) : ChatRow {
        override val key: String get() = "compact-$createdAt"
    }
}

/**
 * 把压缩标记插进消息流（docs/spec.md §8.2）。
 *
 * 标记只带时间戳，而消息的 `sortOrder` 与它同一量纲（历史消息是 `created_at * 1000`，
 * 本地实时行是毫秒时间戳），所以「第一条晚于标记的消息」就是它该出现的位置。
 * 比所有消息都新的标记排在队尾：压缩本来就发生在回合之间，那时确实还没有下一条消息。
 *
 * [markers] 必须按时间正序（`CompactMarkerDao.observeByThread` 已经保证了）。
 *
 * 连续的非用户消息归并成同一个 [ChatRow.Message]：服务端把一轮回复拆成多条行下发，它们共用
 * 一个气泡，合并后一轮只出一个「思考过程」折叠区，不会在会话流里出现连续的多段思考过程（spec §11）。
 * 用户消息与压缩标记都会打断分组。
 */
private fun buildChatRows(
    messages: List<MessageEntity>,
    markers: List<CompactMarkerEntity>,
): List<ChatRow> {
    val rows = ArrayList<ChatRow>(messages.size + markers.size)
    var group = ArrayList<MessageEntity>()

    fun flush() {
        if (group.isNotEmpty()) {
            rows += ChatRow.Message(group)
            group = ArrayList()
        }
    }

    var next = 0
    messages.forEach { message ->
        while (next < markers.size && markers[next].createdAt <= message.sortOrder) {
            flush()
            rows += ChatRow.Compact(markers[next++].createdAt)
        }
        if (message.role == ROLE_USER) {
            flush()
            rows += ChatRow.Message(listOf(message))
        } else {
            group += message
        }
    }
    flush()
    while (next < markers.size) rows += ChatRow.Compact(markers[next++].createdAt)
    return rows
}

/**
 * 滚到最后一项的底部，而不是最后一项的顶部。
 *
 * 一轮回复在界面上是一个合并后的高 item；`scrollToItem(last)` 只把气泡开头对齐到顶部，
 * 长回复的最终正文仍在屏幕下方。先定位末项，再补上它超出视口的高度。
 */
private suspend fun LazyListState.scrollToLatest(itemIndex: Int, animate: Boolean) {
    if (itemIndex < 0) return
    if (animate) animateScrollToItem(itemIndex) else scrollToItem(itemIndex)

    val info = layoutInfo
    val last = info.visibleItemsInfo.lastOrNull { it.index == itemIndex } ?: return
    val overflow = last.offset + last.size - info.viewportEndOffset
    if (overflow > 0) {
        if (animate) animateScrollBy(overflow.toFloat()) else scrollBy(overflow.toFloat())
    }
}

private data class DisplayOptionLabel(
    val text: String,
    val recommended: Boolean,
)

private val RECOMMENDED_SUFFIX =
    Regex("""\s*[（(]\s*(?:recommended|推荐)\s*[）)]\s*$""", RegexOption.IGNORE_CASE)

private fun displayOptionLabel(label: String): DisplayOptionLabel {
    val recommended = RECOMMENDED_SUFFIX.containsMatchIn(label)
    return DisplayOptionLabel(
        text = label.replace(RECOMMENDED_SUFFIX, "").trim().ifBlank { label },
        recommended = recommended,
    )
}

private const val ROLE_USER = "user"
private const val CARET = "▍"

/**
 * 拍照要写的临时文件（spec §14）。authority 必须与 `AndroidManifest.xml` 里那个
 * FileProvider 的 `android:authorities`（`${applicationId}.fileprovider`）一致，
 * 路径也要落在 `res/xml/file_paths.xml` 开出来的 `camera/` 里，否则会抛 IllegalArgumentException。
 */
private fun newCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        File(dir, "shot-${System.currentTimeMillis()}.jpg"),
    )
}

private fun hasPermission(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

/** 短于这个耗时不值得在「思考过程」标题上显示（spec §11）。 */
private const val MIN_THINKING_DURATION_MS = 1_000L

/** 正文超过这个字符数就默认折叠（spec §12「长内容保护」、§19 第 17 条）。 */
private const val LONG_TEXT_CHARS = 20_000

/** 折叠时先露出的字符数：够看清开头，又不至于让文本布局拖慢滚动。 */
private const val COLLAPSED_TEXT_CHARS = 2_000

/** 已落定的长回复在会话流里默认露出的行数。 */
private const val COLLAPSED_MESSAGE_LINES = 10

private val CHAT_MESSAGE_LINE_HEIGHT = 26.sp
private val COLLAPSED_MESSAGE_FADE_HEIGHT = 28.dp

/** 超过这个长度的已落定助手消息，额外给出稳定的全屏详情入口。 */
private const val MESSAGE_DETAIL_MIN_CHARS = 240

internal fun shouldOfferMessageDetails(
    isUser: Boolean,
    text: String,
    streaming: Boolean,
): Boolean = !isUser && !streaming && text.trim().length >= MESSAGE_DETAIL_MIN_CHARS

/** 气泡宽度上限（spec §12「大字体」：这个上限随系统字号放宽，见 `MessageBubble`）。 */
private val BUBBLE_MAX_WIDTH = 340.dp

/** 底部死区：用户落在离底 32dp 以内才继续自动跟随（spec §12）。 */
private val SCROLL_DEAD_ZONE = 32.dp

/** 同步中的顶部细进度条高度（spec §12「顶部 1px 不定进度条」）。 */
private val TOP_PROGRESS_HEIGHT = 2.dp

/** 骨架屏气泡条数：够铺满一屏即可，不做无限占位。 */
private const val SKELETON_BUBBLES = 4
