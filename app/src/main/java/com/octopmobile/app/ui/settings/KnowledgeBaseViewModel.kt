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
import com.octopmobile.app.data.remote.dto.KnowledgeBaseDto
import com.octopmobile.app.data.remote.dto.KnowledgeDocumentDto
import com.octopmobile.app.data.remote.dto.KnowledgePreviewDto
import com.octopmobile.app.data.remote.isUnauthorized
import com.octopmobile.app.ui.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class KnowledgeCrumb(
    val label: String,
    val prefix: String?,
)

data class KnowledgeUiState(
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val bases: List<KnowledgeBaseDto> = emptyList(),
    val currentBase: KnowledgeBaseDto? = null,
    val crumbs: List<KnowledgeCrumb> = emptyList(),
    val documents: List<KnowledgeDocumentDto> = emptyList(),
    val documentsLoading: Boolean = false,
    val documentsError: ApiError? = null,
    val preview: KnowledgePreviewDto? = null,
    val previewLoading: Boolean = false,
    val previewError: ApiError? = null,
    val error: ApiError? = null,
    val needsLogin: Boolean = false,
    val noServer: Boolean = false,
)

class KnowledgeBaseViewModel(private val container: AppContainer) : ViewModel() {

    var uiState by mutableStateOf(KnowledgeUiState())
        private set

    private var basesJob: Job? = null
    private var documentsJob: Job? = null
    private var previewJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        val base = uiState.currentBase
        if (base == null) {
            loadBases()
        } else {
            loadDocuments(base.baseId, uiState.crumbs.lastOrNull()?.prefix)
        }
    }

    fun openBase(base: KnowledgeBaseDto) {
        uiState = uiState.copy(
            currentBase = base,
            crumbs = listOf(KnowledgeCrumb(base.name, null)),
            documents = emptyList(),
            documentsError = null,
        )
        loadDocuments(base.baseId, null)
    }

    fun openFolder(folder: KnowledgeDocumentDto) {
        val base = uiState.currentBase ?: return
        if (!folder.isDir) return
        uiState = uiState.copy(
            crumbs = uiState.crumbs + KnowledgeCrumb(folder.filename, folder.path),
            documents = emptyList(),
            documentsError = null,
        )
        loadDocuments(base.baseId, folder.path)
    }

    fun navigateToCrumb(index: Int) {
        val base = uiState.currentBase ?: return
        if (index < 0 || index >= uiState.crumbs.size) return
        val crumbs = uiState.crumbs.take(index + 1)
        uiState = uiState.copy(crumbs = crumbs, documents = emptyList(), documentsError = null)
        loadDocuments(base.baseId, crumbs.last().prefix)
    }

    fun goUp(): Boolean {
        if (uiState.currentBase == null) return false
        if (uiState.crumbs.size <= 1) {
            closeBase()
        } else {
            navigateToCrumb(uiState.crumbs.size - 2)
        }
        return true
    }

    fun closeBase() {
        documentsJob?.cancel()
        uiState = uiState.copy(
            currentBase = null,
            crumbs = emptyList(),
            documents = emptyList(),
            documentsLoading = false,
            documentsError = null,
        )
    }

    fun openPreview(document: KnowledgeDocumentDto) {
        val base = uiState.currentBase ?: return
        if (document.isDir || document.docId.isBlank()) return
        previewJob?.cancel()
        uiState = uiState.copy(preview = null, previewLoading = true, previewError = null)
        previewJob = viewModelScope.launch {
            val host = container.prefs.currentHost()
            if (host.isNullOrBlank()) {
                uiState = uiState.copy(previewLoading = false, noServer = true)
                return@launch
            }
            when (val result = container.api(host).knowledgeDocumentPreview(base.baseId, document.docId)) {
                is ApiResult.Ok -> uiState = uiState.copy(
                    preview = result.value,
                    previewLoading = false,
                    previewError = null,
                )
                is ApiResult.Failure -> uiState = uiState.copy(
                    previewLoading = false,
                    previewError = result.error,
                    needsLogin = result.error.isUnauthorized,
                )
            }
        }
    }

    fun closePreview() {
        previewJob?.cancel()
        uiState = uiState.copy(preview = null, previewLoading = false, previewError = null)
    }

    private fun loadBases() {
        basesJob?.cancel()
        basesJob = viewModelScope.launch {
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
            when (val result = container.api(host).knowledgeBases()) {
                is ApiResult.Ok -> uiState = uiState.copy(
                    loading = false,
                    loaded = true,
                    bases = result.value,
                    error = null,
                )
                is ApiResult.Failure -> uiState = uiState.copy(
                    loading = false,
                    loaded = true,
                    error = result.error,
                    needsLogin = result.error.isUnauthorized,
                )
            }
        }
    }

    private fun loadDocuments(baseId: String, prefix: String?) {
        documentsJob?.cancel()
        documentsJob = viewModelScope.launch {
            val host = container.prefs.currentHost()
            if (host.isNullOrBlank()) {
                uiState = uiState.copy(documentsLoading = false, noServer = true)
                return@launch
            }
            uiState = uiState.copy(documentsLoading = true, documentsError = null)
            when (val result = container.api(host).knowledgeDocuments(baseId, prefix)) {
                is ApiResult.Ok -> uiState = uiState.copy(
                    documents = result.value,
                    documentsLoading = false,
                    documentsError = null,
                )
                is ApiResult.Failure -> uiState = uiState.copy(
                    documentsLoading = false,
                    documentsError = result.error,
                    needsLogin = result.error.isUnauthorized,
                )
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { KnowledgeBaseViewModel(appContainer()) }
        }
    }
}
