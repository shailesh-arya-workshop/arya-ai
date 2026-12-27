package com.shailesh.aryaai.memory

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memory_items ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<MemoryItemEntity>>

    @Query("SELECT * FROM memory_items WHERE category = :category ORDER BY updatedAtMs DESC")
    fun observeByCategory(category: String): Flow<List<MemoryItemEntity>>

    @Query("SELECT * FROM memory_items WHERE content LIKE '%' || :q || '%' OR memoryKey LIKE '%' || :q || '%' ORDER BY updatedAtMs DESC")
    suspend fun search(q: String): List<MemoryItemEntity>

    @Query("SELECT * FROM memory_items WHERE memoryKey = :key LIMIT 1")
    suspend fun findByKey(key: String): MemoryItemEntity?

    @Query("SELECT * FROM memory_items ORDER BY updatedAtMs DESC")
    suspend fun getAllSnapshot(): List<MemoryItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MemoryItemEntity)

    @Update
    suspend fun update(item: MemoryItemEntity)

    @Query("DELETE FROM memory_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM memory_items")
    suspend fun deleteAll()
}

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations WHERE archived = 0 ORDER BY pinned DESC, updatedAtMs DESC")
    fun observeActive(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE archived = 1 ORDER BY updatedAtMs DESC")
    fun observeArchived(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations ORDER BY updatedAtMs DESC LIMIT 1")
    suspend fun getMostRecent(): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE title LIKE '%' || :q || '%' OR summary LIKE '%' || :q || '%' OR lastMessagePreview LIKE '%' || :q || '%' ORDER BY updatedAtMs DESC")
    suspend fun searchConversations(q: String): List<ConversationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(c: ConversationEntity)

    @Query("UPDATE conversations SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query("UPDATE conversations SET archived = :archived WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversation(id: String)

    @Query("SELECT * FROM messages WHERE conversationId = :cid ORDER BY timestampMs ASC")
    fun observeMessages(cid: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :cid ORDER BY timestampMs DESC LIMIT :limit")
    suspend fun getRecentMessages(cid: String, limit: Int = 20): List<MessageEntity>

    @Query("SELECT * FROM messages ORDER BY timestampMs DESC LIMIT 1")
    suspend fun getLastMessageGlobal(): MessageEntity?

    @Query("SELECT * FROM messages WHERE content LIKE '%' || :q || '%' ORDER BY timestampMs DESC LIMIT 50")
    suspend fun searchMessages(q: String): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(m: MessageEntity)

    @Query("DELETE FROM messages WHERE conversationId = :cid")
    suspend fun deleteMessagesFor(cid: String)

    @Query("DELETE FROM messages")
    suspend fun deleteAllMessages()

    @Query("DELETE FROM conversations")
    suspend fun deleteAllConversations()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInterruptedTask(task: InterruptedTaskEntity)

    @Query("SELECT * FROM interrupted_tasks WHERE resolved = 0 ORDER BY createdAtMs DESC")
    fun observeInterruptedTasks(): Flow<List<InterruptedTaskEntity>>

    @Query("UPDATE interrupted_tasks SET resolved = 1 WHERE id = :id")
    suspend fun resolveInterruptedTask(id: String)
}

@Dao
interface ReminderTaskDao {
    @Query("SELECT * FROM reminders ORDER BY completed ASC, triggerTimeMs ASC")
    fun observeReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE completed = 0 AND triggerTimeMs <= :untilMs ORDER BY triggerTimeMs ASC")
    suspend fun getUpcomingReminders(untilMs: Long): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(r: ReminderEntity)

    @Query("UPDATE reminders SET completed = :done WHERE id = :id")
    suspend fun setReminderCompleted(id: String, done: Boolean)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminder(id: String)

    @Query("SELECT * FROM tasks ORDER BY completed ASC, priority ASC, createdAtMs DESC")
    fun observeTasks(): Flow<List<TaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(t: TaskEntity)

    @Query("UPDATE tasks SET completed = :done WHERE id = :id")
    suspend fun setTaskCompleted(id: String, done: Boolean)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTask(id: String)
}

@Dao
interface SkillPluginDao {
    @Query("SELECT * FROM learned_skills ORDER BY updatedAtMs DESC")
    fun observeSkills(): Flow<List<LearnedSkillEntity>>

    @Query("SELECT * FROM learned_skills WHERE name LIKE '%' || :q || '%' OR shortcutPhrase LIKE '%' || :q || '%' OR description LIKE '%' || :q || '%'")
    suspend fun searchSkills(q: String): List<LearnedSkillEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSkill(skill: LearnedSkillEntity)

    @Query("DELETE FROM learned_skills WHERE id = :id")
    suspend fun deleteSkill(id: String)

    @Query("SELECT * FROM plugins ORDER BY installed DESC, name ASC")
    fun observePlugins(): Flow<List<PluginRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlugin(plugin: PluginRecordEntity)

    @Query("DELETE FROM plugins WHERE id = :id")
    suspend fun deletePlugin(id: String)

    @Query("SELECT * FROM audit_logs ORDER BY timestampMs DESC LIMIT 200")
    fun observeAuditLogs(): Flow<List<AuditRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(record: AuditRecordEntity)

    @Query("DELETE FROM audit_logs")
    suspend fun clearAuditLogs()

    @Query("SELECT * FROM knowledge_docs WHERE title LIKE '%' || :q || '%' OR content LIKE '%' || :q || '%' OR tags LIKE '%' || :q || '%'")
    suspend fun searchKnowledge(q: String): List<KnowledgeDocEntity>

    @Query("SELECT * FROM knowledge_docs ORDER BY updatedAtMs DESC")
    fun observeKnowledge(): Flow<List<KnowledgeDocEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKnowledge(doc: KnowledgeDocEntity)

    @Query("DELETE FROM knowledge_docs WHERE id = :id")
    suspend fun deleteKnowledge(id: String)
}
