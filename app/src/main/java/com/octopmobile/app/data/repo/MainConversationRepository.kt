package com.octopmobile.app.data.repo

import androidx.room.withTransaction
import com.octopmobile.app.data.db.ConversationEventEntity
import com.octopmobile.app.data.db.ConversationTaskEntity
import com.octopmobile.app.data.db.MainConversationEntity
import com.octopmobile.app.data.db.OctopDatabase
import com.octopmobile.app.data.remote.ApiResult
import com.octopmobile.app.data.remote.OctopApi
import com.octopmobile.app.data.remote.dto.ConversationEventDto
import com.octopmobile.app.data.remote.dto.ConversationTaskDto
import com.octopmobile.app.data.remote.dto.ConversationTaskActionBody
import com.octopmobile.app.data.remote.dto.ConversationTraceDto
import com.octopmobile.app.data.remote.dto.DispatchPlanDto
import com.octopmobile.app.data.remote.dto.MainConversationDto
import com.octopmobile.app.data.remote.dto.PlanAssignmentBody
import com.octopmobile.app.data.remote.dto.TaskApprovalDto
import com.octopmobile.app.data.remote.dto.TaskApprovalDecisionDto
import kotlinx.coroutines.flow.Flow

/**
 * 稳定主会话的本地镜像入口。
 *
 * “会话”Tab 用它解析 dashboard 当前绑定的 Thread；任务与有界事件投影继续独立存放，
 * 不会混进用户聊天消息。治理事件只用于任务/追踪，不渲染为聊天气泡。
 */
class MainConversationRepository(
    private val agentId: String,
    private val api: OctopApi,
    private val database: OctopDatabase,
) {
    private val conversationDao = database.mainConversations()
    private val taskDao = database.conversationTasks()
    private val eventDao = database.conversationEvents()

    fun observeConversation(): Flow<MainConversationEntity?> =
        conversationDao.observeByAgent(agentId)

    fun observeTasks(conversationId: String): Flow<List<ConversationTaskEntity>> =
        taskDao.observeByConversation(conversationId)

    fun observeEvents(
        conversationId: String,
        afterSeq: Long = 0,
        limit: Int = DEFAULT_EVENT_LIMIT,
    ): Flow<List<ConversationEventEntity>> =
        eventDao.observeRecent(conversationId, afterSeq, limit)

    suspend fun refreshConversation(): ApiResult<MainConversationEntity> =
        when (val result = api.mainConversation(agentId)) {
            is ApiResult.Failure -> result
            is ApiResult.Ok -> {
                val entity = result.value.toEntity()
                conversationDao.upsert(entity)
                ApiResult.Ok(entity)
            }
        }

    /** Last known stable pointer, useful when the app starts or resumes offline. */
    suspend fun cachedConversation(): MainConversationEntity? = conversationDao.find(agentId)

    suspend fun refreshTasks(): ApiResult<Int> =
        when (val result = refreshAllTasks()) {
            is ApiResult.Failure -> result
            is ApiResult.Ok -> ApiResult.Ok(result.value.size)
        }

    /** All conversation tasks for the agent, not only the current Router conversation. */
    suspend fun refreshAllTasks(): ApiResult<List<ConversationTaskEntity>> =
        when (val result = api.conversationTasks(agentId, limit = TASK_SYNC_LIMIT)) {
            is ApiResult.Failure -> result
            is ApiResult.Ok -> {
                val tasks = result.value.map { it.toEntity() }
                database.withTransaction {
                    if (tasks.isEmpty()) {
                        taskDao.clear()
                    } else {
                        taskDao.upsertAll(tasks)
                        // The list endpoint is a full snapshot below its cap. Reconcile
                        // deletions so server-side cleanup also disappears on device.
                        if (tasks.size < TASK_SYNC_LIMIT) {
                            taskDao.deleteNotIn(tasks.map(ConversationTaskEntity::taskId))
                        }
                    }
                }
                ApiResult.Ok(tasks)
            }
        }

    suspend fun refreshEvents(limit: Int = DEFAULT_EVENT_LIMIT): ApiResult<Int> {
        val conversation = conversationDao.find(agentId)
            ?: return ApiResult.Failure(
                com.octopmobile.app.data.remote.ApiError.Http(
                    status = 0,
                    code = "main_conversation_missing",
                    message = "refresh the main conversation before events",
                ),
            )
        val afterSeq = eventDao.maxSeq(conversation.conversationId) ?: 0
        return when (
            val result = api.mainConversationEvents(
                agentId = agentId,
                afterSeq = afterSeq,
                limit = limit,
            )
        ) {
            is ApiResult.Failure -> result
            is ApiResult.Ok -> {
                val events = result.value.map { it.toEntity() }
                if (events.isNotEmpty()) {
                    database.withTransaction { eventDao.upsertAll(events) }
                }
                ApiResult.Ok(events.size)
            }
        }
    }

    /** 用户对任务做闭环动作；服务端成功后再更新本地镜像。 */
    suspend fun applyTaskAction(
        taskId: String,
        action: String,
        deferHours: Int = 4,
    ): ApiResult<ConversationTaskEntity> =
        when (
            val result = api.conversationTaskAction(
                agentId = agentId,
                taskId = taskId,
                body = ConversationTaskActionBody(action = action, deferHours = deferHours),
            )
        ) {
            is ApiResult.Failure -> result
            is ApiResult.Ok -> {
                val entity = result.value.toEntity()
                taskDao.upsertAll(listOf(entity))
                ApiResult.Ok(entity)
            }
        }

    /** 追问同一个 Worker：服务端会新建任务并复用隐藏线程上下文。 */
    suspend fun continueTask(
        taskId: String,
        message: String,
    ): ApiResult<ConversationTaskEntity> =
        when (val result = api.continueConversationTask(agentId, taskId, message)) {
            is ApiResult.Failure -> result
            is ApiResult.Ok -> {
                val entity = result.value.toEntity()
                taskDao.upsertAll(listOf(entity))
                ApiResult.Ok(entity)
            }
        }

    suspend fun refreshAll(): ApiResult<Unit> {
        when (val conversation = refreshConversation()) {
            is ApiResult.Failure -> return conversation
            is ApiResult.Ok -> Unit
        }
        when (val tasks = refreshTasks()) {
            is ApiResult.Failure -> return tasks
            is ApiResult.Ok -> Unit
        }
        return when (val events = refreshEvents()) {
            is ApiResult.Failure -> events
            is ApiResult.Ok -> ApiResult.Ok(Unit)
        }
    }

    suspend fun trace(traceId: String): ApiResult<ConversationTraceDto> =
        api.conversationTrace(agentId, traceId)

    suspend fun dispatchPlan(planId: String): ApiResult<DispatchPlanDto> =
        api.dispatchPlan(agentId, planId)

    suspend fun approveDispatchPlan(
        planId: String,
        planVersion: Int,
        planHash: String,
    ): ApiResult<DispatchPlanDto> =
        api.approveDispatchPlan(agentId, planId, planVersion, planHash)

    suspend fun rejectDispatchPlan(
        planId: String,
        planVersion: Int,
        planHash: String,
    ): ApiResult<DispatchPlanDto> =
        api.rejectDispatchPlan(agentId, planId, planVersion, planHash)

    suspend fun assignDispatchPlanItem(
        planId: String,
        planVersion: Int,
        planHash: String,
        itemKey: String,
        workerAgentId: String,
    ): ApiResult<DispatchPlanDto> =
        api.assignDispatchPlan(
            agentId = agentId,
            planId = planId,
            planVersion = planVersion,
            planHash = planHash,
            assignments = listOf(PlanAssignmentBody(itemKey, workerAgentId)),
        )

    suspend fun cancelDispatchPlan(planId: String): ApiResult<DispatchPlanDto> =
        api.cancelDispatchPlan(agentId, planId)

    suspend fun continueDispatchPlanBudget(
        planId: String,
        planVersion: Int,
        planHash: String,
        budgetRequestId: String,
    ): ApiResult<DispatchPlanDto> =
        api.continueDispatchPlanBudget(
            agentId = agentId,
            planId = planId,
            planVersion = planVersion,
            planHash = planHash,
            budgetRequestId = budgetRequestId,
        )

    suspend fun verifyDispatchPlanItem(
        planId: String,
        planItemId: String,
        decision: String,
        note: String,
        evidenceRefs: List<String>,
    ): ApiResult<DispatchPlanDto> =
        api.verifyDispatchPlanItem(
            agentId = agentId,
            planId = planId,
            planItemId = planItemId,
            decision = decision,
            note = note,
            evidenceRefs = evidenceRefs,
        )

    suspend fun acceptDispatchPlanHandoff(
        planId: String,
        planItemId: String,
    ): ApiResult<DispatchPlanDto> =
        api.acceptDispatchPlanHandoff(agentId, planId, planItemId)

    suspend fun rejectDispatchPlanHandoff(
        planId: String,
        planItemId: String,
    ): ApiResult<DispatchPlanDto> =
        api.rejectDispatchPlanHandoff(agentId, planId, planItemId)

    suspend fun approveTaskApproval(approval: TaskApprovalDto): ApiResult<TaskApprovalDto> =
        unwrapTaskApprovalDecision(api.approveTaskApproval(agentId, approval))

    suspend fun rejectTaskApproval(approval: TaskApprovalDto): ApiResult<TaskApprovalDto> =
        unwrapTaskApprovalDecision(api.rejectTaskApproval(agentId, approval))

    private fun unwrapTaskApprovalDecision(
        result: ApiResult<TaskApprovalDecisionDto>,
    ): ApiResult<TaskApprovalDto> = when (result) {
        is ApiResult.Failure -> result
        is ApiResult.Ok -> ApiResult.Ok(result.value.approval)
    }

    private fun MainConversationDto.toEntity() = MainConversationEntity(
        conversationId = conversationId,
        agentId = agentId,
        userId = userId,
        routerThreadId = routerThreadId,
        stateJson = state.toString(),
        summary = summary,
        lastConversationSeq = lastConversationSeq,
        createdAt = createdAt.toMillis(),
        updatedAt = updatedAt.toMillis(),
        archivedAt = archivedAt?.toMillis(),
    )

    private fun ConversationTaskDto.toEntity() = ConversationTaskEntity(
        taskId = taskId,
        conversationId = conversationId,
        taskType = taskType,
        title = title,
        subjectKey = subjectKey,
        objective = objective,
        status = status,
        requiresUser = requiresUser,
        capsuleJson = capsule.toString(),
        priority = priority,
        createdAt = createdAt.toMillis(),
        updatedAt = updatedAt.toMillis(),
        expiresAt = expiresAt?.toMillis(),
        workerAgentId = workerAgentId,
        workerAgentName = workerAgentName,
    )

    private fun ConversationEventDto.toEntity() = ConversationEventEntity(
        eventId = eventId,
        conversationId = conversationId,
        traceId = traceId,
        taskId = taskId,
        runId = runId,
        parentEventId = parentEventId,
        seq = seq,
        schemaVersion = schemaVersion,
        eventType = eventType,
        status = status,
        summary = summary,
        payloadRef = payloadRef,
        payloadJson = payload?.toString(),
        usageJson = usage.toString(),
        createdAt = createdAt.toMillis(),
    )

    private companion object {
        const val DEFAULT_EVENT_LIMIT = 200
        const val TASK_SYNC_LIMIT = 500
    }
}

private fun Long.toMillis(): Long = if (this > 100_000_000_000) this else this * 1000
