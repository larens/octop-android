package com.octopmobile.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `GET /api/knowledge-bases` 的列表项。 */
@Serializable
data class KnowledgeBaseDto(
    val id: String = "",
    val pk: Long? = null,
    @SerialName("knowledge_base_id") val knowledgeBaseId: String? = null,
    @SerialName("owner_user_id") val ownerUserId: Long? = null,
    val name: String = "",
    val description: String = "",
    @SerialName("default_open") val defaultOpen: Boolean = false,
    val shared: Boolean = false,
    @SerialName("icon_name") val iconName: String = "",
    @SerialName("embedding_model") val embeddingModel: String? = null,
    @SerialName("embedding_dim") val embeddingDim: Int? = null,
    @SerialName("doc_count") val docCount: Int = 0,
    @SerialName("max_documents") val maxDocuments: Int? = null,
    @SerialName("created_at") val createdAt: Long? = null,
    @SerialName("updated_at") val updatedAt: Long? = null,
    @SerialName("owner_username") val ownerUsername: String? = null,
    @SerialName("owner_display_name") val ownerDisplayName: String? = null,
) {
    val baseId: String
        get() = id.ifBlank { knowledgeBaseId.orEmpty() }
}

/** `GET /api/knowledge-bases/{kb_id}/documents` 的列表项，文件夹和文件共用这个结构。 */
@Serializable
data class KnowledgeDocumentDto(
    val id: String? = null,
    @SerialName("document_id") val documentId: String = "",
    @SerialName("kb_id") val kbId: String = "",
    val path: String = "",
    val filename: String = "",
    @SerialName("is_dir") val isDir: Boolean = false,
    @SerialName("content_type") val contentType: String = "",
    @SerialName("byte_size") val byteSize: Long = 0,
    @SerialName("content_hash") val contentHash: String = "",
    val status: String = "",
    @SerialName("error_message") val errorMessage: String = "",
    @SerialName("chunk_count") val chunkCount: Int = 0,
    @SerialName("created_at") val createdAt: Long? = null,
    @SerialName("updated_at") val updatedAt: Long? = null,
    @SerialName("has_original") val hasOriginal: Boolean = false,
) {
    val docId: String
        get() = documentId.ifBlank { id.orEmpty() }
}

/** `GET /api/knowledge-bases/{kb_id}/documents/{doc_id}/preview`：抽取后的纯文本。 */
@Serializable
data class KnowledgePreviewDto(
    val id: String = "",
    val filename: String = "",
    val text: String = "",
)
