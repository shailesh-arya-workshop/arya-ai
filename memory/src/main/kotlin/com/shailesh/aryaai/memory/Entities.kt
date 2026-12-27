package com.shailesh.aryaai.memory

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "memory_items", indices = [Index("category"), Index("memoryKey")])
data class MemoryItemEntity(
    @PrimaryKey val id: String,
    val category: String, // "long_term", "short_term", "preference", "routine", "correction", "favorite_app", "favorite_music"
    val memoryKey: String,
    val content: String,
    val importance: Int = 5,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "conversations", indices = [Index("pinned"), Index("archived"), Index("updatedAtMs")])
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val summary: String = "",
    val lastMessagePreview: String = "",
    val lastTaskContextJson: String = "",
    val lastAppPackage: String = "",
    val lastContactName: String = "",
    val lastMediaTitle: String = "",
    val lastFilePath: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "messages", indices = [Index("conversationId"), Index("timestampMs")])
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String, // "user", "assistant", "system"
    val content: String,
    val languageCode: String = "hi-en",
    val intent: String = "",
    val referencedMessageId: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "interrupted_tasks", indices = [Index("conversationId")])
data class InterruptedTaskEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val taskName: String,
    val remainingStepsJson: String,
    val completedSteps: Int = 0,
    val totalSteps: Int = 1,
    val lastError: String = "",
    val resolved: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "reminders", indices = [Index("triggerTimeMs"), Index("completed")])
data class ReminderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String = "general", // daily, weekly, monthly, birthday, anniversary, study, work, alarm, countdown, timer
    val triggerTimeMs: Long,
    val repeatRule: String = "NONE",
    val priority: String = "NORMAL",
    val completed: Boolean = false,
    val missedAlertSent: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "tasks", indices = [Index("completed"), Index("priority")])
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val details: String = "",
    val priority: Int = 2, // 1=High, 2=Normal, 3=Low
    val dueDateMs: Long? = null,
    val repeatRule: String = "NONE",
    val completed: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "learned_skills", indices = [Index("name"), Index("shortcutPhrase")])
data class LearnedSkillEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val shortcutPhrase: String,
    val stepsJson: String,
    val requiredPermissionsJson: String = "[]",
    val riskLevel: String = "LOW",
    val version: Int = 1,
    val versionHistoryJson: String = "[]",
    val runCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "plugins", indices = [Index("installed")])
data class PluginRecordEntity(
    @PrimaryKey val id: String,
    val name: String,
    val version: String,
    val author: String,
    val description: String,
    val category: String,
    val installed: Boolean = false,
    val enabled: Boolean = false,
    val endpointUrl: String = "",
    val permissionsJson: String = "[]",
    val lastError: String = "",
    val executionCount: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs", indices = [Index("category"), Index("timestampMs")])
data class AuditRecordEntity(
    @PrimaryKey val id: String,
    val category: String,
    val actionId: String,
    val summary: String,
    val riskLevel: String,
    val outcome: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "knowledge_docs")
data class KnowledgeDocEntity(
    @PrimaryKey val id: String,
    val title: String,
    val content: String,
    val sourcePath: String = "",
    val tags: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)
