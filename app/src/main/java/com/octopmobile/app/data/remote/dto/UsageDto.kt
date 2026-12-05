package com.octopmobile.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `GET /api/usage/summary`：当前用户在指定时间范围内的 Token 汇总。 */
@Serializable
data class UsageSummaryDto(
    val window: String = "",
    val granularity: String = "",
    @SerialName("range_start") val rangeStart: Long = 0,
    @SerialName("range_end") val rangeEnd: Long = 0,
    @SerialName("input_tokens") val inputTokens: Long = 0,
    @SerialName("uncached_input_tokens") val uncachedInputTokens: Long = 0,
    @SerialName("cache_read_tokens") val cacheReadTokens: Long = 0,
    @SerialName("cache_write_tokens") val cacheWriteTokens: Long = 0,
    @SerialName("output_tokens") val outputTokens: Long = 0,
    @SerialName("reasoning_tokens") val reasoningTokens: Long = 0,
    @SerialName("total_tokens") val totalTokens: Long = 0,
    @SerialName("model_calls") val modelCalls: Int = 0,
    val turns: Int = 0,
    @SerialName("avg_per_turn") val avgPerTurn: Long = 0,
    @SerialName("cache_hit_percent") val cacheHitPercent: Int = 0,
    val buckets: List<UsageBucketDto> = emptyList(),
)

/** `granularity=by_day|by_agent|by_model` 时的一个分组桶。 */
@Serializable
data class UsageBucketDto(
    val key: String = "",
    val label: String = "",
    @SerialName("input_tokens") val inputTokens: Long = 0,
    @SerialName("uncached_input_tokens") val uncachedInputTokens: Long = 0,
    @SerialName("cache_read_tokens") val cacheReadTokens: Long = 0,
    @SerialName("cache_write_tokens") val cacheWriteTokens: Long = 0,
    @SerialName("output_tokens") val outputTokens: Long = 0,
    @SerialName("reasoning_tokens") val reasoningTokens: Long = 0,
    @SerialName("total_tokens") val totalTokens: Long = 0,
    @SerialName("model_calls") val modelCalls: Int = 0,
    val turns: Int = 0,
)
