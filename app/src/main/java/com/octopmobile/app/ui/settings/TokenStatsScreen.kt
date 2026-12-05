package com.octopmobile.app.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.octopmobile.app.R
import com.octopmobile.app.data.remote.ApiError
import com.octopmobile.app.data.remote.dto.UsageBucketDto
import com.octopmobile.app.data.remote.dto.UsageSummaryDto
import com.octopmobile.app.ui.asText
import com.octopmobile.app.ui.workbench.EmptyCard
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.ceil
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TokenStatsScreen(
    onBack: () -> Unit,
    onNeedsLogin: () -> Unit,
) {
    val viewModel: TokenStatsViewModel = viewModel(factory = TokenStatsViewModel.Factory)
    val state = viewModel.uiState

    LaunchedEffect(state.needsLogin) {
        if (state.needsLogin) onNeedsLogin()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.token_stats_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::refresh, enabled = !state.loading) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.artifacts_refresh),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            UsageWindowTabs(selected = state.window, onSelect = viewModel::selectWindow)
            if (state.loading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
            Spacer(Modifier.height(10.dp))

            state.error?.let { error ->
                TokenErrorCard(error = error, onRetry = viewModel::refresh)
                Spacer(Modifier.height(10.dp))
            }

            when {
                state.noServer -> Box(Modifier.padding(vertical = 24.dp)) {
                    EmptyCard(
                        title = stringResource(R.string.settings_no_host),
                        body = stringResource(R.string.err_not_configured),
                    )
                }
                state.totals != null -> {
                    TokenSummaryCard(state.totals)
                    Spacer(Modifier.height(12.dp))
                    DailyUsageCard(state.byDay)
                    Spacer(Modifier.height(12.dp))
                    TokenBreakdownCard(
                        title = stringResource(R.string.token_by_agent),
                        buckets = state.byAgent,
                        totalTokens = state.totals.totalTokens,
                    )
                    Spacer(Modifier.height(12.dp))
                    TokenBreakdownCard(
                        title = stringResource(R.string.token_by_model),
                        buckets = state.byModel,
                        totalTokens = state.totals.totalTokens,
                    )
                    Spacer(Modifier.height(12.dp))
                }
                state.loaded && state.error == null -> Box(Modifier.padding(vertical = 24.dp)) {
                    EmptyCard(
                        title = stringResource(R.string.token_empty_title),
                        body = stringResource(R.string.token_empty_body),
                    )
                }
            }
        }
    }
}

@Composable
private fun UsageWindowTabs(
    selected: UsageWindow,
    onSelect: (UsageWindow) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        UsageWindow.entries.forEach { window ->
            val active = window == selected
            Surface(
                modifier = Modifier.weight(1f).clickable { onSelect(window) },
                shape = RoundedCornerShape(14.dp),
                color = if (active) {
                    MaterialTheme.colorScheme.surface
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                },
                shadowElevation = if (active) 2.dp else 0.dp,
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(window.labelRes()),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun TokenSummaryCard(summary: UsageSummaryDto) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.token_total_usage),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = formatTokenCount(summary.totalTokens),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.token_unit),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
                )
            }
            Text(
                text = formatExactCount(summary.totalTokens),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryMetric(
                    label = stringResource(R.string.token_input),
                    value = formatTokenCount(summary.inputTokens),
                    modifier = Modifier.weight(1f),
                )
                SummaryMetric(
                    label = stringResource(R.string.token_output),
                    value = formatTokenCount(summary.outputTokens),
                    modifier = Modifier.weight(1f),
                )
                SummaryMetric(
                    label = stringResource(R.string.token_cache_hit),
                    value = "${summary.cacheHitPercent}%",
                    modifier = Modifier.weight(1f),
                )
                SummaryMetric(
                    label = stringResource(R.string.token_turns),
                    value = summary.turns.toString(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun DailyUsageCard(buckets: List<UsageBucketDto>) {
    val average = if (buckets.isEmpty()) 0L else buckets.sumOf { it.totalTokens } / buckets.size
    val maxTokens = buckets.maxOfOrNull { it.totalTokens } ?: 0L
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
    val barColor = MaterialTheme.colorScheme.primary

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.token_daily_title),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.token_daily_average, formatTokenCount(average)),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))

            if (buckets.isEmpty()) {
                Text(
                    text = stringResource(R.string.token_no_data),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                if (maxTokens > 0) {
                    Text(
                        text = stringResource(R.string.token_peak, formatTokenCount(maxTokens)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End,
                    )
                }
                Canvas(Modifier.fillMaxWidth().height(150.dp)) {
                    val slot = size.width / buckets.size
                    val barWidth = minOf(slot * 0.58f, 34.dp.toPx())
                    repeat(3) { line ->
                        val y = size.height * line / 2f
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                    val baseline = size.height
                    buckets.forEachIndexed { index, bucket ->
                        if (bucket.totalTokens <= 0 || maxTokens <= 0) return@forEachIndexed
                        val height = max(
                            size.height * bucket.totalTokens.toFloat() / maxTokens.toFloat(),
                            2.dp.toPx(),
                        )
                        val left = slot * index + (slot - barWidth) / 2f
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, baseline - height),
                            size = Size(barWidth, height),
                            cornerRadius = CornerRadius(barWidth / 2f),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                DailyAxisLabels(buckets)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.token_daily_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DailyAxisLabels(buckets: List<UsageBucketDto>) {
    val step = max(1, ceil(buckets.size / 7.0).toInt())
    Row(Modifier.fillMaxWidth()) {
        buckets.forEachIndexed { index, bucket ->
            val show = index % step == 0 || index == buckets.lastIndex
            Text(
                text = if (show) formatBucketDay(bucket.key) else "",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TokenBreakdownCard(
    title: String,
    buckets: List<UsageBucketDto>,
    totalTokens: Long,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (buckets.isEmpty()) {
                Text(
                    text = stringResource(R.string.token_no_data),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                buckets.take(10).forEach { bucket ->
                    val fraction = if (totalTokens <= 0) {
                        0f
                    } else {
                        (bucket.totalTokens.toDouble() / totalTokens.toDouble())
                            .toFloat()
                            .coerceIn(0f, 1f)
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = bucket.label.ifBlank { bucket.key },
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = formatTokenCount(bucket.totalTokens),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                text = formatPercent(bucket.totalTokens, totalTokens),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.size(width = 38.dp, height = 18.dp),
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TokenErrorCard(
    error: ApiError,
    onRetry: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                text = error.asText(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            TextButton(onClick = onRetry, modifier = Modifier.padding(top = 4.dp)) {
                Text(stringResource(R.string.main_retry))
            }
        }
    }
}

private fun UsageWindow.labelRes(): Int = when (this) {
    UsageWindow.TODAY -> R.string.token_window_today
    UsageWindow.LAST_7_DAYS -> R.string.token_window_7d
    UsageWindow.LAST_30_DAYS -> R.string.token_window_30d
    UsageWindow.ALL -> R.string.token_window_all
}

internal fun formatTokenCount(value: Long): String {
    if (value < 0) return value.toString()
    if (value < 10_000) return formatExactCount(value)
    if (value >= 100_000_000) {
        return trimTrailingZero(String.format(Locale.CHINA, "%.2f", value / 100_000_000.0)) + "亿"
    }
    val wan = value / 10_000.0
    if (wan >= 1_000) return "${wan.roundToInt()}万"
    return trimTrailingZero(String.format(Locale.CHINA, "%.1f", wan)) + "万"
}

internal fun formatExactCount(value: Long): String =
    NumberFormat.getIntegerInstance(Locale.CHINA).format(value)

internal fun formatPercent(value: Long, total: Long): String {
    if (value <= 0 || total <= 0) return "0%"
    val percent = (value.toDouble() / total.toDouble() * 100).roundToInt()
    return when {
        percent <= 0 -> "<1%"
        percent >= 100 -> "100%"
        else -> "$percent%"
    }
}

private fun trimTrailingZero(value: String): String =
    if (value.endsWith(".00")) value.dropLast(3)
    else if (value.endsWith("0") && value.contains('.')) value.dropLast(1)
    else value

private fun formatBucketDay(key: String): String = runCatching {
    LocalDate.parse(key).format(DateTimeFormatter.ofPattern("M/d"))
}.getOrDefault(key.takeLast(5))
