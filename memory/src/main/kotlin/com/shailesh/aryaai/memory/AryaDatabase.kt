package com.shailesh.aryaai.memory

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MemoryItemEntity::class,
        ConversationEntity::class,
        MessageEntity::class,
        InterruptedTaskEntity::class,
        ReminderEntity::class,
        TaskEntity::class,
        LearnedSkillEntity::class,
        PluginRecordEntity::class,
        AuditRecordEntity::class,
        KnowledgeDocEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AryaDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao
    abstract fun conversationDao(): ConversationDao
    abstract fun reminderTaskDao(): ReminderTaskDao
    abstract fun skillPluginDao(): SkillPluginDao

    companion object {
        private const val DB_NAME = "arya_ai.db"

        @Volatile
        private var instance: AryaDatabase? = null

        fun getInstance(context: Context): AryaDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AryaDatabase::class.java,
                    DB_NAME
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
    }
}
