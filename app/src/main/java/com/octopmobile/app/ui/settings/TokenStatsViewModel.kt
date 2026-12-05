package com.octopmobile.app.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.octopmobile.app.data.AppContainer
import com.octopmobile.app.data.remote.ApiError
import com.octopmobile.app.data.remote.ApiResult
import com.octopmobile.app.data.remote.dto.UsageBucketDto
import com.octopmobile.app.data.remote.dto.UsageSummaryDto
import com.octopmobile.app.data.remote.isUnauthorized
import com.octopmobile.app.ui.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

enum class UsageWindow(val wire: String) {
    TODAY("today"),
    LAST_7_DAYS("last_7d"),
    LAST_30_DAYS("last_30d"),
    ALL("all"),
}

data class TokenStatsUiState(
    val window: UsageWindow = UsageWindow.LAST_7_DAYS,
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val totals: UsageSummaryDto? = null,
    val byDay: List<UsageBucketDto> = emptyList(),
    val byAgent: List<UsageBucketDto> = emptyList(),
    val byModel: List<UsageBucketDto> = emptyList(),
    val error: ApiError? = null,
    val needsLogin: Boolean = false,
    val noServer: Boolean = false,
)

class TokenStatsViewModel(private val container: AppContainer) : ViewModel() {

    var uiState by mutableStateOf(TokenStatsUiState())
        private set

    private var request: Job? = null

    init {
        load()
    }

    fun selectWindow(window: UsageWindow) {
        if (uiState.window == window) return
        uiState = uiState.copy(
            window = window,
            loaded = false,
            totals = null,
            byDay = emptyList(),
            byAgent = emptyList(),
            byModel = emptyList(),
            error = null,
        )
        load()
    }

    fun refresh() = load()

    private fun load() {
        request?.cancel()
        request = viewModelScope.launch {
            val host = container.prefs.currentHost()
            if (host.isNullOrBlank()) {
                uiState = uiState.copy(
                    loading = false,
                    loaded = true,
                    error = null,
                    noServer = true,
                    needsLogin = false,
                )
                return@launch
            }
            if (container.securePrefs.tokenFor(host) == null) {
                uiState = uiState.copy(
                    loading = false,
                    loaded = true,
                    error = null,
                    noServer = false,
                    needsLogin = true,
                )
                return@launch
            }

            uiState = uiState.copy(loading = true, error = null, needsLogin = false, noServer = false)
            val api = container.api(host)
            val window = uiState.window.wire

            coroutineScope {
                val day = async { api.usageSummary(window, "by_day") }
                val agent = async { api.usageSummary(window, "by_agent") }
                val model = async { api.usageSummary(window, "by_model") }
                val dayResult = day.await()
                val agentResult = agent.await()
                val modelResult = model.await()

                val failure = listOf(dayResult, agentResult, modelResult)
                    .firstOrNull { it is ApiResult.Failure }
                    ?.let { (it as ApiResult.Failure).error }
                if (failure != null) {
                    uiState = uiState.copy(
                        loading = false,
                        loaded = true,
                        error = failure,
                        needsLogin = failure.isUnauthorized,
                    )
                    return@coroutineScope
                }

                val daySummary = (dayResult as ApiResult.Ok).value
                val agentSummary = (agentResult as ApiResult.Ok).value
                val modelSummary = (modelResult as ApiResult.Ok).value
                uiState = uiState.copy(
                    loading = false,
                    loaded = true,
                    totals = daySummary,
                    byDay = daySummary.buckets.sortedBy { it.key },
                    byAgent = agentSummary.buckets.sortedByDescending { it.totalTokens },
                    byModel = modelSummary.buckets.sortedByDescending { it.totalTokens },
                    error = null,
                )
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { TokenStatsViewModel(appContainer()) }
        }
    }
}
