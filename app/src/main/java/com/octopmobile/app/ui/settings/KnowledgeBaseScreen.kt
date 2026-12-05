package com.octopmobile.app.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.octopmobile.app.R
import com.octopmobile.app.data.remote.ApiError
import com.octopmobile.app.data.remote.dto.KnowledgeBaseDto
import com.octopmobile.app.data.remote.dto.KnowledgeDocumentDto
import com.octopmobile.app.data.remote.dto.KnowledgePreviewDto
import com.octopmobile.app.ui.asText
import com.octopmobile.app.ui.workbench.EmptyCard
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KnowledgeBaseScreen(
    onBack: () -> Unit,
    onNeedsLogin: () -> Unit,
) {
    val viewModel: KnowledgeBaseViewModel = viewModel(factory = KnowledgeBaseViewModel.Factory)
    val state = viewModel.uiState
    val goBack: () -> Unit = {
        if (!viewModel.goUp()) onBack()
    }

    LaunchedEffect(state.needsLogin) {
        if (state.needsLogin) onNeedsLogin()
    }
    BackHandler(onBack = goBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.knowledge_title))
                },
                navigationIcon = {
                    IconButton(onClick = goBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = viewModel::refresh,
                        enabled = !state.loading && !state.documentsLoading && !state.previewLoading,
                    ) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.knowledge_refresh),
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
            if (state.loading || state.documentsLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom = 8.dp))
            }

            when {
                state.noServer -> Box(Modifier.padding(vertical = 24.dp)) {
                    EmptyCard(
                        title = stringResource(R.string.settings_no_host),
                        body = stringResource(R.string.err_not_configured),
                    )
                }
                state.currentBase == null -> KnowledgeBaseList(
                    state = state,
                    onOpenBase = viewModel::openBase,
                    onRetry = viewModel::refresh,
                )
                else -> KnowledgeDocuments(
                    state = state,
                    onNavigateCrumb = viewModel::navigateToCrumb,
                    onOpenFolder = viewModel::openFolder,
                    onOpenDocument = viewModel::openPreview,
                    onRetry = viewModel::refresh,
                )
            }
        }
    }

    if (state.previewLoading) {
        Dialog(onDismissRequest = viewModel::closePreview) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Row(
                    modifier = Modifier.padding(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.knowledge_preview_loading))
                }
            }
        }
    }

    state.previewError?.let { error ->
        AlertDialog(
            onDismissRequest = viewModel::closePreview,
            title = { Text(stringResource(R.string.knowledge_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.knowledge_preview_failed))
                    Text(
                        text = error.asText(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::closePreview) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    state.preview?.let { preview ->
        KnowledgePreviewDialog(preview = preview, onClose = viewModel::closePreview)
    }
}

@Composable
private fun KnowledgeBaseList(
    state: KnowledgeUiState,
    onOpenBase: (KnowledgeBaseDto) -> Unit,
    onRetry: () -> Unit,
) {
    state.error?.let {
        KnowledgeErrorCard(error = it, onRetry = onRetry)
        Spacer(Modifier.height(8.dp))
    }
    if (state.loaded && state.bases.isEmpty() && state.error == null) {
        Box(Modifier.padding(vertical = 24.dp)) {
            EmptyCard(
                title = stringResource(R.string.knowledge_bases_empty_title),
                body = stringResource(R.string.knowledge_bases_empty_body),
            )
        }
    }
    state.bases.forEach { base ->
        KnowledgeBaseRow(base = base, onClick = { onOpenBase(base) })
    }
}

@Composable
private fun KnowledgeBaseRow(
    base: KnowledgeBaseDto,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(13.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    text = base.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (base.description.isNotBlank()) {
                    Text(
                        text = base.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = stringResource(R.string.knowledge_doc_count, base.docCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun KnowledgeDocuments(
    state: KnowledgeUiState,
    onNavigateCrumb: (Int) -> Unit,
    onOpenFolder: (KnowledgeDocumentDto) -> Unit,
    onOpenDocument: (KnowledgeDocumentDto) -> Unit,
    onRetry: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        state.crumbs.forEachIndexed { index, crumb ->
            if (index > 0) {
                Text(
                    text = "›",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            Text(
                text = crumb.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (index == state.crumbs.lastIndex) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                modifier = Modifier.clickable { onNavigateCrumb(index) },
            )
        }
    }

    state.documentsError?.let {
        Spacer(Modifier.height(8.dp))
        KnowledgeErrorCard(error = it, onRetry = onRetry)
    }

    val documents = state.documents.sortedWith(
        compareByDescending<KnowledgeDocumentDto> { it.isDir }
            .thenBy { it.filename.lowercase(Locale.CHINA) },
    )
    if (!state.documentsLoading && documents.isEmpty() && state.documentsError == null) {
        Box(Modifier.padding(vertical = 24.dp)) {
            EmptyCard(
                title = stringResource(R.string.knowledge_docs_empty_title),
                body = stringResource(R.string.knowledge_docs_empty_body),
            )
        }
    }
    documents.forEach { document ->
        KnowledgeDocumentRow(
            document = document,
            onClick = {
                if (document.isDir) onOpenFolder(document) else onOpenDocument(document)
            },
        )
    }
}

@Composable
private fun KnowledgeDocumentRow(
    document: KnowledgeDocumentDto,
    onClick: () -> Unit,
) {
    val meta = when {
        document.isDir -> stringResource(R.string.knowledge_folder)
        document.byteSize > 0 -> stringResource(
            R.string.knowledge_doc_meta,
            formatByteSize(document.byteSize),
            document.chunkCount,
        )
        else -> stringResource(R.string.knowledge_doc_meta_no_size, document.chunkCount)
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (document.isDir) Icons.Filled.Folder else Icons.Filled.Description,
                contentDescription = null,
                tint = if (document.isDir) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    text = document.filename,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (document.status.isNotBlank() && document.status != "ready") {
                    Text(
                        text = document.status,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun KnowledgePreviewDialog(
    preview: KnowledgePreviewDto,
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Text(
                text = preview.filename,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(
                Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = preview.text.ifBlank { stringResource(R.string.knowledge_preview_empty) },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
private fun KnowledgeErrorCard(
    error: ApiError,
    onRetry: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = error.asText(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            TextButton(onClick = onRetry) {
                Text(stringResource(R.string.main_retry))
            }
        }
    }
}

internal fun formatByteSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    return if (unit == 0) {
        "${value.toLong()} ${units[unit]}"
    } else {
        String.format(Locale.CHINA, "%.1f %s", value, units[unit])
    }
}
