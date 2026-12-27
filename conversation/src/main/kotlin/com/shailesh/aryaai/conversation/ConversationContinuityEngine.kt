package com.shailesh.aryaai.conversation

import com.shailesh.aryaai.memory.ConversationDao
import com.shailesh.aryaai.memory.ConversationEntity
import com.shailesh.aryaai.memory.InterruptedTaskEntity
import com.shailesh.aryaai.memory.MessageEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class ConversationExport(
    val conversationId: String,
    val title: String,
    val summary: String,
    val messages: List<ExportedMessage>
)

@Serializable
data class ExportedMessage(
    val role: String,
    val content: String,
    val language: String,
    val timestampMs: Long
)

data class ContinuationSnapshot(
    val conversationId: String,
    val title: String,
    val lastUserMessage: String?,
    val lastAssistantMessage: String?,
    val lastAppPackage: String,
    val lastContactName: String,
    val lastMediaTitle: String,
    val lastFilePath: String,
    val summary: String
)

/**
 * Implements all 15 mandatory Conversation Continuity & Last-Message Memory features.
 * Never fabricates memories that were not persisted.
 */
class ConversationContinuityEngine(private val dao: ConversationDao) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun observeActiveConversations(): Flow<List<ConversationEntity>> = dao.observeActive()
    fun observeArchivedConversations(): Flow<List<ConversationEntity>> = dao.observeArchived()
    fun observeMessages(conversationId: String): Flow<List<MessageEntity>> = dao.observeMessages(conversationId)
    fun observeInterruptedTasks(): Flow<List<InterruptedTaskEntity>> = dao.observeInterruptedTasks()

    suspend fun createConversation(title: String = "New Conversation"): ConversationEntity {
        val now = System.currentTimeMillis()
        val entity = ConversationEntity(
            id = "conv_${UUID.randomUUID()}",
            title = title.trim().ifEmpty { "Conversation" }.take(80),
            createdAtMs = now,
            updatedAtMs = now
        )
        dao.upsertConversation(entity)
        return entity
    }

    suspend fun getOrCreateActiveConversation(): ConversationEntity =
        dao.getMostRecent()?.takeIf { !it.archived } ?: createConversation("Daily Chat")

    suspend fun appendMessage(
        conversationId: String,
        role: String,
        content: String,
        languageCode: String = "hi-en",
        intent: String = "",
        referencedMessageId: String? = null
    ): MessageEntity {
        val now = System.currentTimeMillis()
        val msg = MessageEntity(
            id = "msg_${UUID.randomUUID()}",
            conversationId = conversationId,
            role = role,
            content = content,
            languageCode = languageCode,
            intent = intent,
            referencedMessageId = referencedMessageId,
            timestampMs = now
        )
        dao.insertMessage(msg)

        val conv = dao.getById(conversationId) ?: createConversation(content.take(40))
        val updatedTitle = if (conv.title == "New Conversation" && role == "user") {
            content.trim().take(48)
        } else conv.title
        dao.upsertConversation(
            conv.copy(
                title = updatedTitle,
                lastMessagePreview = content.trim().take(120),
                updatedAtMs = now
            )
        )
        return msg
    }

    suspend fun updateContextPointers(
        conversationId: String,
        lastAppPackage: String? = null,
        lastContactName: String? = null,
        lastMediaTitle: String? = null,
        lastFilePath: String? = null,
        lastTaskContextJson: String? = null
    ) {
        val conv = dao.getById(conversationId) ?: return
        dao.upsertConversation(
            conv.copy(
                lastAppPackage = lastAppPackage ?: conv.lastAppPackage,
                lastContactName = lastContactName ?: conv.lastContactName,
                lastMediaTitle = lastMediaTitle ?: conv.lastMediaTitle,
                lastFilePath = lastFilePath ?: conv.lastFilePath,
                lastTaskContextJson = lastTaskContextJson ?: conv.lastTaskContextJson,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun getLastMessageGlobal(): MessageEntity? = dao.getLastMessageGlobal()

    suspend fun getContinuationSnapshot(conversationId: String? = null): ContinuationSnapshot? {
        val conv = if (conversationId != null) dao.getById(conversationId) else dao.getMostRecent()
        conv ?: return null
        val recent = dao.getRecentMessages(conv.id, limit = 12)
        val lastUser = recent.firstOrNull { it.role == "user" }?.content
        val lastAssistant = recent.firstOrNull { it.role == "assistant" }?.content
        return ContinuationSnapshot(
            conversationId = conv.id,
            title = conv.title,
            lastUserMessage = lastUser,
            lastAssistantMessage = lastAssistant,
            lastAppPackage = conv.lastAppPackage,
            lastContactName = conv.lastContactName,
            lastMediaTitle = conv.lastMediaTitle,
            lastFilePath = conv.lastFilePath,
            summary = conv.summary.ifBlank { summarizeMessages(recent.reversed()) }
        )
    }

    suspend fun search(query: String): List<ConversationEntity> = dao.searchConversations(query.trim())

    suspend fun searchMessages(query: String): List<MessageEntity> = dao.searchMessages(query.trim())

    suspend fun pin(id: String, pinned: Boolean) = dao.setPinned(id, pinned)

    suspend fun archive(id: String, archived: Boolean) = dao.setArchived(id, archived)

    suspend fun deleteConversation(id: String) {
        dao.deleteMessagesFor(id)
        dao.deleteConversation(id)
    }

    suspend fun recordInterruptedTask(
        conversationId: String,
        taskName: String,
        remainingStepsJson: String,
        completedSteps: Int,
        totalSteps: Int,
        error: String
    ) {
        dao.upsertInterruptedTask(
            InterruptedTaskEntity(
                id = "itask_${UUID.randomUUID()}",
                conversationId = conversationId,
                taskName = taskName,
                remainingStepsJson = remainingStepsJson,
                completedSteps = completedSteps,
                totalSteps = totalSteps,
                lastError = error
            )
        )
    }

    suspend fun resolveInterruptedTask(taskId: String) = dao.resolveInterruptedTask(taskId)

    suspend fun refreshSummary(conversationId: String): String {
        val msgs = dao.getRecentMessages(conversationId, 30).reversed()
        val summary = summarizeMessages(msgs)
        dao.getById(conversationId)?.let {
            dao.upsertConversation(it.copy(summary = summary))
        }
        return summary
    }

    suspend fun exportConversationJson(conversationId: String): String? {
        val conv = dao.getById(conversationId) ?: return null
        val msgs = dao.getRecentMessages(conversationId, 500).reversed()
        return json.encodeToString(
            ConversationExport(
                conversationId = conv.id,
                title = conv.title,
                summary = conv.summary,
                messages = msgs.map { ExportedMessage(it.role, it.content, it.languageCode, it.timestampMs) }
            )
        )
    }

    private fun summarizeMessages(messages: List<MessageEntity>): String {
        if (messages.isEmpty()) return "No messages saved yet."
        val userTopics = messages.filter { it.role == "user" }.takeLast(4).map { it.content.take(60) }
        return if (userTopics.isEmpty()) {
            "Conversation with ${messages.size} messages."
        } else {
            "Recent topics: " + userTopics.joinToString(" | ")
        }
    }
}
