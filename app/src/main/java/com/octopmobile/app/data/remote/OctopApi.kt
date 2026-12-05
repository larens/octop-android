package com.octopmobile.app.data.remote

import com.octopmobile.app.data.remote.dto.AgentDto
import com.octopmobile.app.data.remote.dto.ApiErrorEnvelope
import com.octopmobile.app.data.remote.dto.ArtifactShareBody
import com.octopmobile.app.data.remote.dto.ArtifactShareDto
import com.octopmobile.app.data.remote.dto.AssignDispatchPlanBody
import com.octopmobile.app.data.remote.dto.ConversationMode
import com.octopmobile.app.data.remote.dto.CreateThreadResponse
import com.octopmobile.app.data.remote.dto.CronJobCreateBody
import com.octopmobile.app.data.remote.dto.CronJobDto
import com.octopmobile.app.data.remote.dto.CronJobPatchBody
import com.octopmobile.app.data.remote.dto.ConnectorInstanceDto
import com.octopmobile.app.data.remote.dto.ConversationEventDto
import com.octopmobile.app.data.remote.dto.ConversationTaskDto
import com.octopmobile.app.data.remote.dto.ConversationTaskActionBody
import com.octopmobile.app.data.remote.dto.ConversationTraceDto
import com.octopmobile.app.data.remote.dto.DispatchPlanBudgetContinueBody
import com.octopmobile.app.data.remote.dto.DispatchPlanDecisionBody
import com.octopmobile.app.data.remote.dto.DispatchPlanDto
import com.octopmobile.app.data.remote.dto.HistoryResponse
import com.octopmobile.app.data.remote.dto.HitlResumeBody
import com.octopmobile.app.data.remote.dto.LoginRequest
import com.octopmobile.app.data.remote.dto.LoginResponse
import com.octopmobile.app.data.remote.dto.InterestMonitorCreateBody
import com.octopmobile.app.data.remote.dto.InterestMonitorDto
import com.octopmobile.app.data.remote.dto.InterestMonitorPatchBody
import com.octopmobile.app.data.remote.dto.InterestMonitorRunResponse
import com.octopmobile.app.data.remote.dto.KnowledgeBaseDto
import com.octopmobile.app.data.remote.dto.KnowledgeDocumentDto
import com.octopmobile.app.data.remote.dto.KnowledgePreviewDto
import com.octopmobile.app.data.remote.dto.MobileIngestBatchBody
import com.octopmobile.app.data.remote.dto.MobileIngestBatchResponse
import com.octopmobile.app.data.remote.dto.PlanAssignmentBody
import com.octopmobile.app.data.remote.dto.VerifyPlanItemBody
import com.octopmobile.app.data.remote.dto.MainConversationDto
import com.octopmobile.app.data.remote.dto.RenameThreadBody
import com.octopmobile.app.data.remote.dto.ResolvedModelDto
import com.octopmobile.app.data.remote.dto.RouterRoleDto
import com.octopmobile.app.data.remote.dto.ThreadDto
import com.octopmobile.app.data.remote.dto.TaskContinueBody
import com.octopmobile.app.data.remote.dto.TeamRosterDto
import com.octopmobile.app.data.remote.dto.TodayCardDto
import com.octopmobile.app.data.remote.dto.TodayCardActionBody
import com.octopmobile.app.data.remote.dto.TodayCardPatchBody
import com.octopmobile.app.data.remote.dto.TodayCardFeedbackBody
import com.octopmobile.app.data.remote.dto.TodayCoverageDto
import com.octopmobile.app.data.remote.dto.TodayGoalCreateBody
import com.octopmobile.app.data.remote.dto.TodayGoalDto
import com.octopmobile.app.data.remote.dto.TodayGoalPatchBody
import com.octopmobile.app.data.remote.dto.TrajectoryHistoryDto
import com.octopmobile.app.data.remote.dto.UsageSummaryDto
import com.octopmobile.app.data.remote.dto.TaskApprovalDecisionBody
import com.octopmobile.app.data.remote.dto.TaskApprovalDto
import com.octopmobile.app.data.remote.dto.TaskApprovalDecisionDto
import com.octopmobile.app.data.remote.dto.UploadResponse
import com.octopmobile.app.data.remote.dto.UserDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Octop REST 客户端（docs/protocol.md §5）。
 *
 * 只包 M1 需要的路由。路径前缀与上游 `_RouterMount` 注册表一致：鉴权在 `/api/auth`，
 * agent / thread / history 都在 `/api/agents`（注意是 `/api/agents/{agent_id}/threads`，
 * 不是 `/api/threads`）。
 *
 * 一个 [OctopApi] 绑定一台实例 —— baseUrl 变了就换实例（spec §20：不做多实例并行管理）。
 */
class OctopApi(
    val baseUrl: String,
    private val client: OkHttpClient,
    private val json: Json,
) {

    private val root: HttpUrl = baseUrl.toHttpUrl()

    suspend fun login(username: String, password: String): ApiResult<LoginResponse> =
        execute(
            request = Request.Builder()
                .url(url(API, AUTH, LOGIN))
                .post(
                    json.encodeToString(
                        LoginRequest.serializer(),
                        LoginRequest(username = username, password = password),
                    ).toRequestBody(JSON_MEDIA_TYPE),
                )
                .build(),
            deserializer = LoginResponse.serializer(),
        )

    /** 自省：拿当前令牌换用户信息，用来判断本地令牌是否还有效（spec §19 第 7 条）。 */
    suspend fun me(): ApiResult<UserDto> =
        execute(
            request = Request.Builder().url(url(API, AUTH, ME)).build(),
            deserializer = UserDto.serializer(),
        )

    /**
     * 登出。服务端只记审计（204），JWT 无状态、不会立即失效 —— 真正让你登出的是本地清令牌，
     * 所以这里失败也不影响结果，调用方可以忽略返回值。
     */
    suspend fun logout(): ApiResult<Unit> =
        executeUnit(
            Request.Builder()
                .url(url(API, AUTH, LOGOUT))
                .post(EMPTY_BODY)
                .build(),
        )

    /** 返回**裸数组**（docs/protocol.md §5.1），不是 `{"items":[...]}`。 */
    suspend fun agents(): ApiResult<List<AgentDto>> =
        execute(
            request = Request.Builder().url(url(API, AGENTS)).build(),
            deserializer = ListSerializer(AgentDto.serializer()),
        )

    /** 当前用户可见的可选模型（`GET /api/providers/resolved`）。 */
    suspend fun resolvedModels(): ApiResult<List<ResolvedModelDto>> =
        execute(
            request = Request.Builder().url(url(API, PROVIDERS, RESOLVED)).build(),
            deserializer = ListSerializer(ResolvedModelDto.serializer()),
        )

    /** 当前用户在服务端已经安装且可见的连接器实例。 */
    suspend fun connectorInstances(): ApiResult<List<ConnectorInstanceDto>> =
        execute(
            request = Request.Builder().url(url(API, CONNECTOR_INSTANCES)).build(),
            deserializer = ListSerializer(ConnectorInstanceDto.serializer()),
        )

    /** 当前用户指定时间范围内的 Token 用量；[granularity] 决定 buckets 的分组方式。 */
    suspend fun usageSummary(
        window: String,
        granularity: String,
    ): ApiResult<UsageSummaryDto> =
        execute(
            request = Request.Builder()
                .url(
                    url(API, USAGE, SUMMARY)
                        .newBuilder()
                        .addQueryParameter("window", window)
                        .addQueryParameter("granularity", granularity)
                        .build(),
                )
                .build(),
            deserializer = UsageSummaryDto.serializer(),
        )

    /** 当前用户可见的知识库。 */
    suspend fun knowledgeBases(): ApiResult<List<KnowledgeBaseDto>> =
        execute(
            request = Request.Builder().url(url(API, KNOWLEDGE_BASES)).build(),
            deserializer = ListSerializer(KnowledgeBaseDto.serializer()),
        )

    /** 指定目录下的直接子项；[prefix] 为空时返回知识库根目录。 */
    suspend fun knowledgeDocuments(
        kbId: String,
        prefix: String? = null,
    ): ApiResult<List<KnowledgeDocumentDto>> =
        execute(
            request = Request.Builder()
                .url(
                    url(API, KNOWLEDGE_BASES, kbId, DOCUMENTS)
                        .newBuilder()
                        .apply {
                            if (!prefix.isNullOrBlank()) addQueryParameter("prefix", prefix)
                        }
                        .build(),
                )
                .build(),
            deserializer = ListSerializer(KnowledgeDocumentDto.serializer()),
        )

    /** 读取文档抽取后的文本，用于移动端只读预览。 */
    suspend fun knowledgeDocumentPreview(
        kbId: String,
        docId: String,
    ): ApiResult<KnowledgePreviewDto> =
        execute(
            request = Request.Builder()
                .url(url(API, KNOWLEDGE_BASES, kbId, DOCUMENTS, docId, PREVIEW))
                .build(),
            deserializer = KnowledgePreviewDto.serializer(),
        )

    suspend fun threads(agentId: String, limit: Int = DEFAULT_PAGE_SIZE): ApiResult<List<ThreadDto>> =
        execute(
            request = Request.Builder()
                .url(
                    url(API, AGENTS, agentId, THREADS)
                        .newBuilder()
                        .addQueryParameter("limit", limit.toString())
                        .build(),
                )
                .build(),
            deserializer = ListSerializer(ThreadDto.serializer()),
        )

    /** Router Phase 0: 用户在一个 agent 下的稳定主会话。 */
    suspend fun mainConversation(agentId: String): ApiResult<MainConversationDto> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, MAIN_CONVERSATION))
                .build(),
            deserializer = MainConversationDto.serializer(),
        )

    /** 主会话事件是投影后的有界时间线，不包含 Worker 原始工具日志。 */
    suspend fun mainConversationEvents(
        agentId: String,
        afterSeq: Long = 0,
        limit: Int = DEFAULT_PAGE_SIZE,
    ): ApiResult<List<ConversationEventDto>> =
        execute(
            request = Request.Builder()
                .url(
                    url(API, AGENTS, agentId, MAIN_CONVERSATION, EVENTS)
                        .newBuilder()
                        .addQueryParameter("after_seq", afterSeq.toString())
                        .addQueryParameter("limit", limit.toString())
                        .build(),
                )
                .build(),
            deserializer = ListSerializer(ConversationEventDto.serializer()),
        )

    suspend fun conversationTasks(
        agentId: String,
        status: String? = null,
        limit: Int = DEFAULT_PAGE_SIZE,
    ): ApiResult<List<ConversationTaskDto>> =
        execute(
            request = Request.Builder()
                .url(
                    url(API, AGENTS, agentId, TASKS)
                        .newBuilder()
                        .addQueryParameter("limit", limit.toString())
                        .apply {
                            if (!status.isNullOrBlank()) addQueryParameter("status", status)
                        }
                        .build(),
                )
                .build(),
            deserializer = ListSerializer(ConversationTaskDto.serializer()),
        )

    suspend fun conversationTask(
        agentId: String,
        taskId: String,
    ): ApiResult<ConversationTaskDto> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, TASKS, taskId))
                .build(),
            deserializer = ConversationTaskDto.serializer(),
        )

    /** 用户闭环：完成、忽略或延后一个任务。 */
    suspend fun conversationTaskAction(
        agentId: String,
        taskId: String,
        body: ConversationTaskActionBody,
    ): ApiResult<ConversationTaskDto> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, TASKS, taskId, ACTION))
                .post(
                    json.encodeToString(ConversationTaskActionBody.serializer(), body)
                        .toRequestBody(JSON_MEDIA_TYPE),
                )
                .build(),
            deserializer = ConversationTaskDto.serializer(),
        )

    /** 追问：交给同一个 Worker，并复用它的隐藏线程上下文。 */
    suspend fun continueConversationTask(
        agentId: String,
        taskId: String,
        message: String,
    ): ApiResult<ConversationTaskDto> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, TASKS, taskId, CONTINUE))
                .post(
                    json.encodeToString(TaskContinueBody.serializer(), TaskContinueBody(message))
                        .toRequestBody(JSON_MEDIA_TYPE),
                )
                .build(),
            deserializer = ConversationTaskDto.serializer(),
        )

    /** 角色 → 专家 Agent 的绑定（`GET /api/agents/{agent_id}/router/team-roster`）。 */
    suspend fun routerTeamRoster(agentId: String): ApiResult<TeamRosterDto> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, ROUTER, TEAM_ROSTER))
                .build(),
            deserializer = TeamRosterDto.serializer(),
        )

    /** 整组替换角色卡；服务端同时把 role → agent 同步到 Router experts。 */
    suspend fun updateRouterTeamRoster(
        agentId: String,
        roles: List<RouterRoleDto>,
    ): ApiResult<TeamRosterDto> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, ROUTER, TEAM_ROSTER))
                .put(
                    json.encodeToString(TeamRosterDto.serializer(), TeamRosterDto(roles))
                        .toRequestBody(JSON_MEDIA_TYPE),
                )
                .build(),
            deserializer = TeamRosterDto.serializer(),
        )

    suspend fun dispatchPlan(
        agentId: String,
        planId: String,
    ): ApiResult<DispatchPlanDto> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, DISPATCH_PLANS, planId))
                .build(),
            deserializer = DispatchPlanDto.serializer(),
        )

    suspend fun approveDispatchPlan(
        agentId: String,
        planId: String,
        planVersion: Int,
        planHash: String,
    ): ApiResult<DispatchPlanDto> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, DISPATCH_PLANS, planId, APPROVE))
                .post(
                    json.encodeToString(
                        DispatchPlanDecisionBody.serializer(),
                        DispatchPlanDecisionBody(planVersion, planHash),
                    ).toRequestBody(JSON_MEDIA_TYPE),
                )
                .build(),
            deserializer = DispatchPlanDto.serializer(),
        )

    suspend fun rejectDispatchPlan(
        agentId: String,
        planId: String,
        planVersion: Int,
        planHash: String,
    ): ApiResult<DispatchPlanDto> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, DISPATCH_PLANS, planId, REJECT))
                .post(
                    json.encodeToString(
                        DispatchPlanDecisionBody.serializer(),
                        DispatchPlanDecisionBody(planVersion, planHash),
                    ).toRequestBody(JSON_MEDIA_TYPE),
                )
                .build(),
            deserializer = DispatchPlanDto.serializer(),
        )

    suspend fun cancelDispatchPlan(
        agentId: String,
        planId: String,
    ): ApiResult<DispatchPlanDto> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, DISPATCH_PLANS, planId, CANCEL))
                .post(EMPTY_BODY)
                .build(),
            deserializer = DispatchPlanDto.serializer(),
        )

    /** 批准前改派：版本 + 哈希必须匹配，服务端会刷新版本和哈希。 */
    suspend fun assignDispatchPlan(
        agentId: String,
        planId: String,
        planVersion: Int,
        planHash: String,
        assignments: List<PlanAssignmentBody>,
    ): ApiResult<DispatchPlanDto> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, DISPATCH_PLANS, planId, ASSIGN))
                .post(
                    json.encodeToString(
                        AssignDispatchPlanBody.serializer(),
                        AssignDispatchPlanBody(planVersion, planHash, assignments),
                    ).toRequestBody(JSON_MEDIA_TYPE),
                )
                .build(),
            deserializer = DispatchPlanDto.serializer(),
        )

    suspend fun continueDispatchPlanBudget(
        agentId: String,
        planId: String,
        planVersion: Int,
        planHash: String,
        budgetRequestId: String,
    ): ApiResult<DispatchPlanDto> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, DISPATCH_PLANS, planId, BUDGET, CONTINUE))
                .post(
                    json.encodeToString(
                        DispatchPlanBudgetContinueBody.serializer(),
                        DispatchPlanBudgetContinueBody(
                            planVersion = planVersion,
                            planHash = planHash,
                            budgetRequestId = budgetRequestId,
                        ),
                    ).toRequestBody(JSON_MEDIA_TYPE),
                )
                .build(),
            deserializer = DispatchPlanDto.serializer(),
        )

    suspend fun verifyDispatchPlanItem(
        agentId: String,
        planId: String,
        planItemId: String,
        decision: String,
        note: String,
        evidenceRefs: List<String>,
    ): ApiResult<DispatchPlanDto> =
        execute(
            request = Request.Builder()
                .url(
                    url(
                        API,
                        AGENTS,
                        agentId,
                        DISPATCH_PLANS,
                        planId,
                        ITEMS,
                        planItemId,
                        VERIFY,
                    ),
                )
                .post(
                    json.encodeToString(
                        VerifyPlanItemBody.serializer(),
                        VerifyPlanItemBody(decision, note, evidenceRefs),
                    ).toRequestBody(JSON_MEDIA_TYPE),
                )
                .build(),
            deserializer = DispatchPlanDto.serializer(),
        )

    suspend fun acceptDispatchPlanHandoff(
        agentId: String,
        planId: String,
        planItemId: String,
    ): ApiResult<DispatchPlanDto> =
        execute(
            request = Request.Builder()
                .url(
                    url(
                        API,
                        AGENTS,
                        agentId,
                        DISPATCH_PLANS,
                        planId,
                        ITEMS,
                        planItemId,
                        HANDOFF,
                        ACCEPT,
                    ),
                )
                .post(EMPTY_BODY)
                .build(),
            deserializer = DispatchPlanDto.serializer(),
        )

    suspend fun rejectDispatchPlanHandoff(
        agentId: String,
        planId: String,
        planItemId: String,
    ): ApiResult<DispatchPlanDto> =
        execute(
            request = Request.Builder()
                .url(
                    url(
                        API,
                        AGENTS,
                        agentId,
                        DISPATCH_PLANS,
                        planId,
                        ITEMS,
                        planItemId,
                        HANDOFF,
                        REJECT,
                    ),
                )
                .post(EMPTY_BODY)
                .build(),
            deserializer = DispatchPlanDto.serializer(),
        )

    suspend fun approveTaskApproval(
        agentId: String,
        approval: TaskApprovalDto,
    ): ApiResult<TaskApprovalDecisionDto> =
        decideTaskApproval(agentId, approval, approve = true)

    suspend fun rejectTaskApproval(
        agentId: String,
        approval: TaskApprovalDto,
    ): ApiResult<TaskApprovalDecisionDto> =
        decideTaskApproval(agentId, approval, approve = false)

    private suspend fun decideTaskApproval(
        agentId: String,
        approval: TaskApprovalDto,
        approve: Boolean,
    ): ApiResult<TaskApprovalDecisionDto> =
        execute(
            request = Request.Builder()
                .url(
                    url(
                        API,
                        AGENTS,
                        agentId,
                        TASKS,
                        approval.taskId,
                        APPROVALS,
                        approval.approvalId,
                        if (approve) APPROVE else REJECT,
                    ),
                )
                .post(
                    json.encodeToString(
                        TaskApprovalDecisionBody.serializer(),
                        TaskApprovalDecisionBody(
                            actionHash = approval.actionHash,
                            version = approval.version,
                        ),
                    ).toRequestBody(JSON_MEDIA_TYPE),
                )
                .build(),
            deserializer = TaskApprovalDecisionDto.serializer(),
        )

    /** Trace 默认只返回摘要和引用；payload 详情仅管理员可请求。 */
    suspend fun conversationTrace(
        agentId: String,
        traceId: String,
        includePayload: Boolean = false,
        limit: Int = 500,
    ): ApiResult<ConversationTraceDto> =
        execute(
            request = Request.Builder()
                .url(
                    url(API, AGENTS, agentId, TRACES, traceId)
                        .newBuilder()
                        .addQueryParameter("include_payload", includePayload.toString())
                        .addQueryParameter("limit", limit.toString())
                        .build(),
                )
                .build(),
            deserializer = ConversationTraceDto.serializer(),
        )

    suspend fun history(
        agentId: String,
        threadId: String,
        limit: Int = DEFAULT_PAGE_SIZE,
        offset: Int = 0,
    ): ApiResult<HistoryResponse> =
        execute(
            request = Request.Builder()
                .url(
                    url(API, AGENTS, agentId, THREADS, threadId, HISTORY)
                        .newBuilder()
                        .addQueryParameter("limit", limit.toString())
                        .addQueryParameter("offset", offset.toString())
                        .build(),
                )
                .build(),
            deserializer = HistoryResponse.serializer(),
        )

    /**
     * 为会话里已经登记的 HTML 产物创建限时公开链接。
     *
     * 服务端只接受该 thread 已记录的 `artifact_refs`，不是任意 workspace 路径；公开页
     * 无需登录，因此客户端必须把“任何人拿到链接都能查看”明确展示给用户。
     */
    suspend fun createArtifactShare(
        agentId: String,
        threadId: String,
        body: ArtifactShareBody,
    ): ApiResult<ArtifactShareDto> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, THREADS, threadId, ARTIFACT_SHARES))
                .post(
                    json.encodeToString(ArtifactShareBody.serializer(), body)
                        .toRequestBody(JSON_MEDIA_TYPE),
                )
                .build(),
            deserializer = ArtifactShareDto.serializer(),
        )

    /**
     * 会话轨迹（`GET /api/agents/{agent_id}/threads/{thread_id}/trajectory`，
     * `routers/chat/trajectory.py:239-283`）。
     *
     * 客户端只用到 `kinds=compacted` 这一种事件，拿它画消息流里的压缩分隔线
     * （docs/spec.md §8.2）。**压缩不推 WS**（`infra/gateway/ws/` 里没有任何 `compacted`
     * 事件），所以这是该信息的唯一来源。
     *
     * [beforeSeq] 是向更早翻页的游标，来自上一页的 `next_before_seq`。
     */
    suspend fun trajectory(
        agentId: String,
        threadId: String,
        kinds: String? = null,
        limit: Int = DEFAULT_PAGE_SIZE,
        beforeSeq: Int? = null,
    ): ApiResult<TrajectoryHistoryDto> =
        execute(
            request = Request.Builder()
                .url(
                    url(API, AGENTS, agentId, THREADS, threadId, TRAJECTORY)
                        .newBuilder()
                        .addQueryParameter("limit", limit.toString())
                        .apply {
                            if (!kinds.isNullOrBlank()) addQueryParameter("kinds", kinds)
                            if (beforeSeq != null) addQueryParameter("before_seq", beforeSeq.toString())
                        }
                        .build(),
                )
                .build(),
            deserializer = TrajectoryHistoryDto.serializer(),
        )

    /**
     * 新建会话（`POST /api/agents/{agent_id}/threads`，201）。
     *
     * 服务端语义是 `ThreadRegistry.reset()`：**新建 thread + 把 dashboard 会话重绑到它**。
     * 旧会话不删，但同一账号的网页端会被切到新会话（docs/protocol.md §5.2）。
     */
    suspend fun createThread(agentId: String): ApiResult<CreateThreadResponse> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, THREADS))
                .post(EMPTY_BODY)
                .build(),
            deserializer = CreateThreadResponse.serializer(),
        )

    /**
     * 改名 / 置顶（`PATCH /api/agents/{agent_id}/threads/{thread_id}`，200）。
     *
     * 上游返回更新后的 thread 对象（`chat/history.py:546-560`），这里**不解析** —— 本地那份自己写，
     * 下次列表刷新再和服务端对齐。`null` 字段不会进请求体（`Json.explicitNulls = false`），
     * 所以「只改 pinned」的请求不会顺带把 `title` 置空（docs/protocol.md §5.2）。
     */
    suspend fun patchThread(
        agentId: String,
        threadId: String,
        body: RenameThreadBody,
    ): ApiResult<Unit> =
        executeUnit(
            Request.Builder()
                .url(url(API, AGENTS, agentId, THREADS, threadId))
                .patch(
                    json.encodeToString(RenameThreadBody.serializer(), body)
                        .toRequestBody(JSON_MEDIA_TYPE),
                )
                .build(),
        )

    /** 删除会话（`DELETE /api/agents/{agent_id}/threads/{thread_id}`，204）。 */
    suspend fun deleteThread(agentId: String, threadId: String): ApiResult<Unit> =
        executeUnit(
            Request.Builder()
                .url(url(API, AGENTS, agentId, THREADS, threadId))
                .delete()
                .build(),
        )

    /** 删除选中消息所属的整轮问答，并同步从服务端模型上下文中移除。 */
    suspend fun deleteConversationTurn(
        agentId: String,
        threadId: String,
        messageId: String,
    ): ApiResult<Unit> =
        executeUnit(
            Request.Builder()
                .url(url(API, AGENTS, agentId, THREADS, threadId, TURNS, messageId))
                .delete()
                .build(),
        )

    /**
     * 标记会话已读（`POST /api/agents/{agent_id}/threads/{thread_id}/read`，204）。
     *
     * 上游每个会话都有自己的 `unread_count`，但**只有 agent 级聚合**会随 `GET /api/agents` 返回，
     * thread 列表里没有这个字段（docs/protocol.md §5.2）。所以客户端的未读是自己攒的，
     * 这个接口只负责把服务端那一份一起清掉，免得下次刷新又翻出来。
     */
    suspend fun markThreadRead(agentId: String, threadId: String): ApiResult<Unit> =
        executeUnit(
            Request.Builder()
                .url(url(API, AGENTS, agentId, THREADS, threadId, READ))
                .post(EMPTY_BODY)
                .build(),
        )

    /**
     * 记忆页顶部「用户画像」：服务端已经整理好的终端视图（`GET .../memory/terminal/about_me`）。
     *
     * 这类 endpoint 直接把 JSON-RPC 的结果原样透出来，结构可能随 `octop-memory` 版本演进；
     * 因此这里先收成 [JsonElement]，由上层按需宽松解析，而不是在网络层强绑一套易碎 DTO。
     */
    suspend fun memoryTerminalAboutMe(agentId: String, limit: Int = DEFAULT_MEMORY_LIMIT): ApiResult<JsonElement> =
        execute(
            request = Request.Builder()
                .url(
                    url(API, AGENTS, agentId, MEMORY, TERMINAL, ABOUT_ME)
                        .newBuilder()
                        .addQueryParameter("limit", limit.toString())
                        .build(),
                )
                .build(),
            deserializer = JsonElement.serializer(),
            readTimeoutSeconds = PROFILE_TIMEOUT_SECONDS,
        )

    /** 终端视图：当前关注。 */
    suspend fun memoryTerminalCurrentFocus(agentId: String): ApiResult<JsonElement> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, MEMORY, TERMINAL, CURRENT_FOCUS))
                .build(),
            deserializer = JsonElement.serializer(),
        )

    /** 终端视图：你告诉过我的事。 */
    suspend fun memoryTerminalThingsYouToldMe(agentId: String): ApiResult<JsonElement> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, MEMORY, TERMINAL, THINGS_YOU_TOLD_ME))
                .build(),
            deserializer = JsonElement.serializer(),
        )

    /** 终端视图：实体概览。 */
    suspend fun memoryTerminalEntities(agentId: String): ApiResult<JsonElement> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, MEMORY, TERMINAL, ENTITIES))
                .build(),
            deserializer = JsonElement.serializer(),
        )

    /**
     * 情绪日记 / Episode 列表（`POST .../memory/episodes/list`）。
     *
     * 与服务端保持最小协议：这里只带 `limit`，不替客户端预先加情绪或时间过滤，让记忆页先把
     * 最近沉淀出来的情绪片段完整呈现。
     */
    suspend fun memoryEpisodes(agentId: String, limit: Int = DEFAULT_DIARY_LIMIT): ApiResult<JsonElement> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, MEMORY, EPISODES, LIST))
                .post(
                    buildJsonObject {
                        put("limit", limit)
                    }.toString().toRequestBody(JSON_MEDIA_TYPE),
                )
                .build(),
            deserializer = JsonElement.serializer(),
        )

    /**
     * 按自然日生成的工作、学习与智能体成长日记。
     *
     * 旧版服务端没有这条路由；调用失败时仓库会回退到 Episode，避免记忆页整体不可用。
     */
    suspend fun memoryDiaries(
        agentId: String,
        days: Int = DEFAULT_DIARY_DAYS,
        limit: Int = DEFAULT_DIARY_LIMIT,
        refresh: Boolean = false,
    ): ApiResult<JsonElement> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, MEMORY, DIARIES, LIST))
                .post(
                    buildJsonObject {
                        put("days", days)
                        put("limit", limit)
                        put("refresh", refresh)
                    }.toString().toRequestBody(JSON_MEDIA_TYPE),
                )
                .build(),
            deserializer = JsonElement.serializer(),
            readTimeoutSeconds = DIARY_TIMEOUT_SECONDS,
        )

    /**
     * 结构化原子记忆（事实 / 偏好 / 决策等）列表，用来填「记忆沉淀」。
     *
     * 取最近更新的少量条目即可；完整检索留给后续做独立详情页。
     */
    suspend fun memoryAtoms(agentId: String, limit: Int = DEFAULT_MEMORY_LIMIT): ApiResult<JsonElement> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, MEMORY, ATOMS, LIST))
                .post(
                    buildJsonObject {
                        put("limit", limit)
                        put("order_by", "created_at")
                        put("order", "desc")
                        put("include_deprecated", false)
                    }.toString().toRequestBody(JSON_MEDIA_TYPE),
                )
                .build(),
            deserializer = JsonElement.serializer(),
        )

    // ------------------------------------------------------------ 定时任务（cron）

    /**
     * 列出该 agent 的定时任务（`GET /api/agents/{agent_id}/cron`，裸数组）。
     *
     * 没有权限的用户拿到的是**空数组**而不是 403（`routers/cron.py:117-122`），
     * 所以「任务页是空的」既可能是真没有、也可能是没权限，客户端不做区分。
     */
    suspend fun cronJobs(agentId: String): ApiResult<List<CronJobDto>> =
        execute(
            request = Request.Builder().url(url(API, AGENTS, agentId, CRON)).build(),
            deserializer = ListSerializer(CronJobDto.serializer()),
        )

    /** 新建定时任务（`POST /api/agents/{agent_id}/cron`，201）。返回服务端生成的完整对象。 */
    suspend fun createCronJob(agentId: String, body: CronJobCreateBody): ApiResult<CronJobDto> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, CRON))
                .post(json.encodeToString(CronJobCreateBody.serializer(), body).toRequestBody(JSON_MEDIA_TYPE))
                .build(),
            deserializer = CronJobDto.serializer(),
        )

    /** 更新定时任务（`PATCH …/cron/{cron_id}`）。上游返回更新后的对象，这里解析出来直接回写本地。 */
    suspend fun patchCronJob(
        agentId: String,
        cronId: String,
        body: CronJobPatchBody,
    ): ApiResult<CronJobDto> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, CRON, cronId))
                .patch(json.encodeToString(CronJobPatchBody.serializer(), body).toRequestBody(JSON_MEDIA_TYPE))
                .build(),
            deserializer = CronJobDto.serializer(),
        )

    /** 删除定时任务（`DELETE …/cron/{cron_id}`，204）。 */
    suspend fun deleteCronJob(agentId: String, cronId: String): ApiResult<Unit> =
        executeUnit(
            Request.Builder()
                .url(url(API, AGENTS, agentId, CRON, cronId))
                .delete()
                .build(),
        )

    /**
     * 立刻跑一次（`POST …/cron/{cron_id}/run-now`，204）。
     *
     * 不影响原有排期：服务端在 APScheduler 之外单独触发一次投递。
     */
    suspend fun runCronNow(agentId: String, cronId: String): ApiResult<Unit> =
        executeUnit(
            Request.Builder()
                .url(url(API, AGENTS, agentId, CRON, cronId, RUN_NOW))
                .post(EMPTY_BODY)
                .build(),
        )

    /** 手机事件批量入仓。只有响应中逐条确认的 id 才能从本地 outbox 删除。 */
    suspend fun ingestMobileEvents(
        agentId: String,
        body: MobileIngestBatchBody,
    ): ApiResult<MobileIngestBatchResponse> = execute(
        request = Request.Builder()
            .url(url(API, AGENTS, agentId, MOBILE, INGEST))
            .post(json.encodeToString(MobileIngestBatchBody.serializer(), body).toRequestBody(JSON_MEDIA_TYPE))
            .build(),
        deserializer = MobileIngestBatchResponse.serializer(),
    )

    suspend fun todayCards(agentId: String): ApiResult<List<TodayCardDto>> = execute(
        request = Request.Builder().url(url(API, AGENTS, agentId, TODAY, CARDS)).build(),
        deserializer = ListSerializer(TodayCardDto.serializer()),
    )

    suspend fun todayCoverage(agentId: String): ApiResult<TodayCoverageDto> = execute(
        request = Request.Builder().url(url(API, AGENTS, agentId, TODAY, "sources")).build(),
        deserializer = TodayCoverageDto.serializer(),
    )

    suspend fun patchTodayCard(
        agentId: String,
        cardId: String,
        body: TodayCardPatchBody,
    ): ApiResult<TodayCardDto> = execute(
        request = Request.Builder()
            .url(url(API, AGENTS, agentId, TODAY, CARDS, cardId))
            .patch(json.encodeToString(TodayCardPatchBody.serializer(), body).toRequestBody(JSON_MEDIA_TYPE))
            .build(),
        deserializer = TodayCardDto.serializer(),
    )

    suspend fun sendTodayCardFeedback(
        agentId: String,
        cardId: String,
        body: TodayCardFeedbackBody,
    ): ApiResult<TodayCardDto> = execute(
        request = Request.Builder()
            .url(url(API, AGENTS, agentId, TODAY, CARDS, cardId, "feedback"))
            .post(json.encodeToString(TodayCardFeedbackBody.serializer(), body).toRequestBody(JSON_MEDIA_TYPE))
            .build(),
        deserializer = TodayCardDto.serializer(),
    )

    suspend fun patchTodayCardAction(
        agentId: String,
        cardId: String,
        body: TodayCardActionBody,
    ): ApiResult<TodayCardDto> = execute(
        request = Request.Builder()
            .url(url(API, AGENTS, agentId, TODAY, CARDS, cardId, "action"))
            .patch(json.encodeToString(TodayCardActionBody.serializer(), body).toRequestBody(JSON_MEDIA_TYPE))
            .build(),
        deserializer = TodayCardDto.serializer(),
    )

    suspend fun todayGoals(agentId: String): ApiResult<List<TodayGoalDto>> = execute(
        request = Request.Builder().url(url(API, AGENTS, agentId, TODAY, "goals")).build(),
        deserializer = ListSerializer(TodayGoalDto.serializer()),
    )

    suspend fun createTodayGoal(agentId: String, body: TodayGoalCreateBody): ApiResult<TodayGoalDto> = execute(
        request = Request.Builder()
            .url(url(API, AGENTS, agentId, TODAY, "goals"))
            .post(json.encodeToString(TodayGoalCreateBody.serializer(), body).toRequestBody(JSON_MEDIA_TYPE))
            .build(),
        deserializer = TodayGoalDto.serializer(),
    )

    suspend fun patchTodayGoal(
        agentId: String,
        goalId: String,
        body: TodayGoalPatchBody,
    ): ApiResult<TodayGoalDto> = execute(
        request = Request.Builder()
            .url(url(API, AGENTS, agentId, TODAY, "goals", goalId))
            .patch(json.encodeToString(TodayGoalPatchBody.serializer(), body).toRequestBody(JSON_MEDIA_TYPE))
            .build(),
        deserializer = TodayGoalDto.serializer(),
    )

    suspend fun interestMonitors(agentId: String): ApiResult<List<InterestMonitorDto>> = execute(
        request = Request.Builder().url(url(API, AGENTS, agentId, INTEREST_MONITORS)).build(),
        deserializer = ListSerializer(InterestMonitorDto.serializer()),
    )

    suspend fun createInterestMonitor(
        agentId: String,
        body: InterestMonitorCreateBody,
    ): ApiResult<InterestMonitorDto> = execute(
        request = Request.Builder()
            .url(url(API, AGENTS, agentId, INTEREST_MONITORS))
            .post(json.encodeToString(InterestMonitorCreateBody.serializer(), body).toRequestBody(JSON_MEDIA_TYPE))
            .build(),
        deserializer = InterestMonitorDto.serializer(),
    )

    suspend fun patchInterestMonitor(
        agentId: String,
        monitorId: String,
        body: InterestMonitorPatchBody,
    ): ApiResult<InterestMonitorDto> = execute(
        request = Request.Builder()
            .url(url(API, AGENTS, agentId, INTEREST_MONITORS, monitorId))
            .patch(json.encodeToString(InterestMonitorPatchBody.serializer(), body).toRequestBody(JSON_MEDIA_TYPE))
            .build(),
        deserializer = InterestMonitorDto.serializer(),
    )

    suspend fun runInterestMonitor(agentId: String, monitorId: String): ApiResult<InterestMonitorRunResponse> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, INTEREST_MONITORS, monitorId, RUN))
                .post(EMPTY_BODY)
                .build(),
            deserializer = InterestMonitorRunResponse.serializer(),
        )

    suspend fun deleteInterestMonitor(agentId: String, monitorId: String): ApiResult<Unit> = executeUnit(
        Request.Builder().url(url(API, AGENTS, agentId, INTEREST_MONITORS, monitorId)).delete().build(),
    )

    /**
     * 附件上传（`POST /api/agents/{agent_id}/upload`）。
     * multipart 字段名固定 `file`（`routers/uploads.py:59-83`）。返回的
     * `workspace_path` / `filename` / `media_type` 是发送时要放进 content block 的那三个。
     */
    suspend fun upload(
        agentId: String,
        filename: String,
        mediaType: String,
        bytes: ByteArray,
    ): ApiResult<UploadResponse> =
        execute(
            request = Request.Builder()
                .url(url(API, AGENTS, agentId, UPLOAD))
                .post(
                    MultipartBody.Builder()
                        .setType(MultipartBody.FORM)
                        .addFormDataPart("file", filename, bytes.toRequestBody(mediaType.toMediaType()))
                        .build(),
                )
                .build(),
            deserializer = UploadResponse.serializer(),
            // 上传可能包含图片，读超时放宽（默认 30s 对大图偏紧）
            readTimeoutSeconds = UPLOAD_TIMEOUT_SECONDS,
        )

    /**
     * 下载一个附件（docs/spec.md §13）。
     *
     * [absoluteUrl] **必须是绝对地址** —— 上游给的是相对引用（`workspace/download?path=…`），
     * 归一化在 `data/attachments/AttachmentRefs` 里做。这些路由要求 `Authorization: Bearer`
     * （`routers/workspace.py:339` 的 `Depends(current_user)`），而本客户端正是带鉴权的那一个。
     */
    suspend fun download(absoluteUrl: String): ApiResult<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(absoluteUrl.toHttpUrl()).build()
            val call = client.newBuilder()
                .readTimeout(DOWNLOAD_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build()
                .newCall(request)
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext ApiResult.Failure(
                        parseError(response.code, response.body?.string().orEmpty()),
                    )
                }
                val bytes = response.body?.bytes()
                if (bytes == null || bytes.isEmpty()) {
                    ApiResult.Failure(ApiError.Parse("empty attachment body"))
                } else {
                    ApiResult.Ok(bytes)
                }
            }
        } catch (e: IOException) {
            ApiResult.Failure(ApiError.Network(e.message ?: e.javaClass.simpleName))
        }
    }

    /**
     * HITL 人工确认续跑（`POST /api/agents/{agent_id}/chat/hitl/resume`，SSE）。
     *
     * 发出的每条 `data:` 原文（与 WS 帧同构的 JSON）—— 由调用方解成
     * [com.octopmobile.app.data.ws.ServerEvent] 后喂进同一条事件管线。
     *
     * **续跑的增量只在这条流上，WS hub 不推**（docs/protocol.md §6.1），所以挂了 WS 也收不到
     * 确认之后的输出，必须消费这条流。
     *
     * 读超时设为 0（不超时）：模型思考期间 SSE 可能长时间没有任何帧。
     */
    fun hitlResume(agentId: String, body: HitlResumeBody): Flow<String> = callbackFlow {
        val request = Request.Builder()
            .url(url(API, AGENTS, agentId, CHAT, HITL, RESUME))
            .post(
                json.encodeToString(HitlResumeBody.serializer(), body).toRequestBody(JSON_MEDIA_TYPE),
            )
            .build()

        val streaming = client.newBuilder().readTimeout(0, TimeUnit.SECONDS).build()
        val call = streaming.newCall(request)
        launch(Dispatchers.IO) {
            try {
                call.execute().use { response ->
                    val payload = response.body ?: throw IOException("empty response body")
                    if (!response.isSuccessful) {
                        throw IOException("HTTP ${response.code}: ${payload.string().take(ERROR_BODY_LIMIT)}")
                    }
                    val source = payload.source()
                    while (true) {
                        // 只取 `data:` 行；`event: chunk` 与空行都只是分隔（`chat/sse.py:24-32`）。
                        val line = source.readUtf8Line() ?: break
                        if (line.startsWith(SSE_DATA)) send(line.removePrefix(SSE_DATA).trim())
                    }
                }
                close()
            } catch (e: IOException) {
                close(e)
            }
        }
        // execute() 是阻塞读，协程取消不会自动中断 socket；关流时主动 cancel 才能释放连接。
        awaitClose { call.cancel() }
    }

    // ------------------------------------------------------------ 内部

    /**
     * 按**逐段拼接**构造 URL。每个参数是一个独立的路径段，会被正确百分号编码，所以
     * 参数里**不能带 `/`** —— `addPathSegment("api/agents")` 会产出 `/api%2Fagents`，
     * 反代不重写这条路径时就是 404。要拼多级路径就传多个参数（见 [API]、[AGENTS]）。
     */
    private fun url(vararg segments: String): HttpUrl =
        root.newBuilder().apply { segments.forEach { addPathSegment(it) } }.build()

    private suspend fun <T> execute(
        request: Request,
        deserializer: DeserializationStrategy<T>,
        readTimeoutSeconds: Long? = null,
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        try {
            // newBuilder() 派生的客户端共享连接池与线程池，所以这里只是按需覆盖超时，不产生额外开销。
            val call = (if (readTimeoutSeconds != null) {
                client.newBuilder().readTimeout(readTimeoutSeconds, TimeUnit.SECONDS).build()
            } else {
                client
            }).newCall(request)
            call.execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext ApiResult.Failure(parseError(response.code, body))
                }
                val value = try {
                    json.decodeFromString(deserializer, body)
                } catch (e: Exception) {
                    return@withContext ApiResult.Failure(ApiError.Parse(e.message.orEmpty()))
                }
                ApiResult.Ok(value)
            }
        } catch (e: IOException) {
            ApiResult.Failure(ApiError.Network(e.message ?: e.javaClass.simpleName))
        }
    }

    /**
     * 只关心成功/失败、不需要响应体的一类请求（`logout` / `PATCH` / `DELETE` / `read`）。
     *
     * 这些路由有的返回 204 空体、有的返回 JSON —— [execute] 必须解码，对空体没法用；
     * 而这里两个都当「成功」处理，需要的内容由调用方自己写本地。
     */
    private suspend fun executeUnit(request: Request): ApiResult<Unit> = withContext(Dispatchers.IO) {
        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    ApiResult.Ok(Unit)
                } else {
                    ApiResult.Failure(parseError(response.code, response.body?.string().orEmpty()))
                }
            }
        } catch (e: IOException) {
            ApiResult.Failure(ApiError.Network(e.message ?: e.javaClass.simpleName))
        }
    }

    private fun parseError(status: Int, body: String): ApiError {
        val envelope = runCatching {
            json.decodeFromString(ApiErrorEnvelope.serializer(), body)
        }.getOrNull()
        val details = envelope?.error?.details
        return ApiError.Http(
            status = status,
            code = envelope?.error?.code,
            message = envelope?.error?.message,
            retryAfterSeconds = details?.get("retry_after_seconds").asStringOrNull()?.toLongOrNull(),
            detailReason = details?.get("reason").asStringOrNull(),
        )
    }

    companion object {
        const val DEFAULT_PAGE_SIZE = 30

        /**
         * 会话列表全量同步用的上限。服务端列表路由只认 `limit`、没有分页游标，
         * 取的还是「最新在前」的一页；返回条数 < limit 的短页才等于全量，
         * 客户端才能放心做本地收敛（见 ThreadRepository.refresh）。
         */
        const val FULL_SYNC_LIMIT = 2000

        private const val API = "api"
        private const val AUTH = "auth"
        private const val AGENTS = "agents"
        private const val PROVIDERS = "providers"
        private const val CONNECTOR_INSTANCES = "connector-instances"
        private const val RESOLVED = "resolved"
        private const val USAGE = "usage"
        private const val SUMMARY = "summary"
        private const val KNOWLEDGE_BASES = "knowledge-bases"
        private const val DOCUMENTS = "documents"
        private const val PREVIEW = "preview"

        private const val LOGIN = "login"
        private const val LOGOUT = "logout"
        private const val ME = "me"
        private const val THREADS = "threads"
        private const val TURNS = "turns"
        private const val HISTORY = "history"
        private const val MAIN_CONVERSATION = "main-conversation"
        private const val EVENTS = "events"
        private const val ROUTER = "router"
        private const val TEAM_ROSTER = "team-roster"
        private const val TASKS = "tasks"
        private const val ACTION = "action"
        private const val APPROVALS = "approvals"
        private const val DISPATCH_PLANS = "dispatch-plans"
        private const val APPROVE = "approve"
        private const val ASSIGN = "assign"
        private const val REJECT = "reject"
        private const val CANCEL = "cancel"
        private const val BUDGET = "budget"
        private const val CONTINUE = "continue"
        private const val ITEMS = "items"
        private const val VERIFY = "verify"
        private const val HANDOFF = "handoff"
        private const val ACCEPT = "accept"
        private const val TRACES = "traces"
        private const val ARTIFACT_SHARES = "artifact-shares"
        private const val TRAJECTORY = "trajectory"
        private const val READ = "read"
        private const val MEMORY = "memory"
        private const val TERMINAL = "terminal"
        private const val ABOUT_ME = "about_me"
        private const val CURRENT_FOCUS = "current_focus"
        private const val THINGS_YOU_TOLD_ME = "things_you_told_me"
        private const val ENTITIES = "entities"
        private const val EPISODES = "episodes"
        private const val DIARIES = "diaries"
        private const val ATOMS = "atoms"
        private const val LIST = "list"
        private const val UPLOAD = "upload"
        private const val CRON = "cron"
        private const val RUN_NOW = "run-now"
        private const val MOBILE = "mobile"
        private const val INGEST = "ingest"
        private const val TODAY = "today"
        private const val CARDS = "cards"
        private const val INTEREST_MONITORS = "interest-monitors"
        private const val RUN = "run"
        private const val CHAT = "chat"
        private const val HITL = "hitl"
        private const val RESUME = "resume"

        /** 附件可能很大，读超时放宽到 2 分钟（默认 30s 传大图会断）。 */
        private const val UPLOAD_TIMEOUT_SECONDS = 120L

        /** 画像与档案只需要首页摘要；日记列表多取一些，支持移动端直接翻阅。 */
        private const val DEFAULT_MEMORY_LIMIT = 6
        private const val DEFAULT_DIARY_LIMIT = 60
        private const val DEFAULT_DIARY_DAYS = 7

        /** 首次生成自然语言画像需要模型调用，不能复用普通 REST 的 30 秒读超时。 */
        private const val PROFILE_TIMEOUT_SECONDS = 180L

        /** 首次生成新日记可能需要多轮模型调用，不能复用普通 REST 的 30 秒读超时。 */
        private const val DIARY_TIMEOUT_SECONDS = 180L

        /** 下载同理，再宽一点：服务端可能要先从 workspace 读文件再回传（docs/spec.md §13）。 */
        private const val DOWNLOAD_TIMEOUT_SECONDS = 240L

        /** SSE 的载荷前缀（`event: chunk\ndata: <JSON>\n\n`）。 */
        private const val SSE_DATA = "data:"

        /** 非 2xx 时只截一段响应体做提示，避免把整页 HTML 塞进错误文案。 */
        private const val ERROR_BODY_LIMIT = 200

        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        /** `POST /api/auth/logout` 没有请求体，但仍需一个 body 才能发 POST。 */
        private val EMPTY_BODY = ByteArray(0).toRequestBody(null, 0, 0)
    }
}

private fun JsonElement?.asStringOrNull(): String? =
    (this as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content
