package com.octopmobile.app.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.octopmobile.app.R
import com.octopmobile.app.data.remote.ApiError
import com.octopmobile.app.ui.AppActions
import com.octopmobile.app.ui.Handoff
import com.octopmobile.app.ui.PendingChatStart
import com.octopmobile.app.ui.chat.ArtifactPreviewDialog
import com.octopmobile.app.ui.chat.ChatNotice
import com.octopmobile.app.ui.workbench.ArtifactWorkbenchPane
import com.octopmobile.app.ui.workbench.TasksViewModel
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtifactsSettingsScreen(
    onBack: () -> Unit,
    onOpenThread: (agentId: String, threadId: String) -> Unit,
    onNeedsLogin: () -> Unit,
) {
    val context = LocalContext.current
    val viewModel: TasksViewModel = viewModel(factory = TasksViewModel.Factory)
    val state = viewModel.uiState

    LaunchedEffect(state.needsLogin) {
        if (state.needsLogin) onNeedsLogin()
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.artifacts_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            stringResource(R.string.action_cancel),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::sync, enabled = !state.syncing) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.artifacts_refresh),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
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
