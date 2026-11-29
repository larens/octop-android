package com.octopmobile.app.ui.workbench

import com.octopmobile.app.data.db.ConversationTaskEntity
import com.octopmobile.app.data.db.ConversationTaskStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class TaskStatusGroupingTest {
    @Test
    fun completedBucketKeepsTerminalTasksNewestFirst() {
        val tasks = listOf(
            task("open", ConversationTaskStatus.OPEN, updatedAt = 1),
            task("done-old", ConversationTaskStatus.DONE, updatedAt = 10),
            task("failed", ConversationTaskStatus.FAILED, updatedAt = 30),
            task("cancelled", ConversationTaskStatus.CANCELLED, updatedAt = 20),
            task("expired", ConversationTaskStatus.EXPIRED, updatedAt = 5),
            task("running", ConversationTaskStatus.IN_PROGRESS, updatedAt = 40),
        )

        assertEquals(
            listOf("failed", "cancelled", "done-old", "expired"),
            completedConversationTasks(tasks).map(ConversationTaskEntity::taskId),
        )
    }

    @Test
    fun activeAndDeferredBucketsDoNotLeakIntoCompleted() {
        val now = 1_000_000L
        val tasks = listOf(
            task("needs-user", ConversationTaskStatus.NEEDS_USER, updatedAt = 1),
            task("deferred", ConversationTaskStatus.OPEN, updatedAt = 2, deferredUntil = 2_000L),
            task("done", ConversationTaskStatus.DONE, updatedAt = 3),
        )

        val groups = groupTodayTasks(tasks, now)

        assertEquals(listOf("needs-user"), groups.needsUser.map { it.taskId })
        assertEquals(listOf("deferred"), groups.deferred.map { it.taskId })
        assertEquals(listOf("done"), completedConversationTasks(tasks).map { it.taskId })
    }

    private fun task(
        id: String,
        status: String,
        updatedAt: Long,
        deferredUntil: Long? = null,
    ) = ConversationTaskEntity(
        taskId = id,
        conversationId = "conversation",
        taskType = "router",
        title = id,
        subjectKey = id,
        objective = id,
        status = status,
        requiresUser = status == ConversationTaskStatus.NEEDS_USER,
        capsuleJson = deferredUntil?.let { """{"deferred_until":${it}}""" } ?: "{}",
        priority = 0,
        createdAt = updatedAt,
        updatedAt = updatedAt,
        expiresAt = null,
        workerAgentId = null,
        workerAgentName = null,
    )
}
