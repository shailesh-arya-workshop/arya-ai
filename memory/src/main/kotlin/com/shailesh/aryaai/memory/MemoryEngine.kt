package com.shailesh.aryaai.memory

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class MemoryExportBundle(
    val exportedAtMs: Long = System.currentTimeMillis(),
    val items: List<MemoryExportItem>
)

@Serializable
data class MemoryExportItem(
    val id: String,
    val category: String,
    val key: String,
    val content: String,
    val importance: Int
)

/**
 * Unified Memory Engine managing long-term, short-term, preference, routine,
 * correction memories, important fact detection, and JSON export/backup.
 */
class MemoryEngine(private val dao: MemoryDao) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun observeAll(): Flow<List<MemoryItemEntity>> = dao.observeAll()
    fun observeByCategory(category: String): Flow<List<MemoryItemEntity>> = dao.observeByCategory(category)

    suspend fun remember(
        key: String,
        content: String,
        category: String = "long_term",
        importance: Int = 5
    ): MemoryItemEntity {
        val existing = dao.findByKey(key)
        val now = System.currentTimeMillis()
        val entity = if (existing != null) {
            existing.copy(
                content = content.trim(),
                category = category,
                importance = importance.coerceIn(1, 10),
                updatedAtMs = now
            )
        } else {
            MemoryItemEntity(
                id = "mem_${UUID.randomUUID()}",
                category = category,
                memoryKey = key.trim().ifEmpty { "note_$now" },
                content = content.trim(),
                importance = importance.coerceIn(1, 10),
                createdAtMs = now,
                updatedAtMs = now
            )
        }
        dao.upsert(entity)
        return entity
    }

    suspend fun recall(query: String): List<MemoryItemEntity> =
        if (query.isBlank()) dao.getAllSnapshot() else dao.search(query.trim())

    suspend fun edit(id: String, newContent: String, newCategory: String? = null) {
        val target = dao.getAllSnapshot().firstOrNull { it.id == id } ?: return
        dao.update(
            target.copy(
                content = newContent.trim(),
                category = newCategory ?: target.category,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun forget(id: String) = dao.deleteById(id)

    suspend fun clearAll() = dao.deleteAll()

    /** Detects explicit "remember this" / "yaad rakhna" statements in Hindi/English/Hinglish. */
    fun detectImportantFact(utterance: String): Pair<String, String>? {
        val lower = utterance.lowercase().trim()
        val triggers = listOf("yaad rakhna", "yaad rakho", "remember that", "remember this", "save this", "note kar lo")
        val matched = triggers.firstOrNull { lower.contains(it) } ?: return null
        val cleaned = utterance
            .replace(Regex("(?i)${Regex.escape(matched)}[:\\s,-]*"), "")
            .trim()
        if (cleaned.length < 3) return null
        val category = when {
            lower.contains("song") || lower.contains("gaana") || lower.contains("music") -> "favorite_music"
            lower.contains("app") -> "favorite_app"
            lower.contains("name") || lower.contains("naam") -> "preference"
            lower.contains("routine") || lower.contains("subah") || lower.contains("daily") -> "routine"
            else -> "long_term"
        }
        return category to cleaned
    }

    suspend fun exportJson(): String {
        val items = dao.getAllSnapshot().map {
            MemoryExportItem(it.id, it.category, it.memoryKey, it.content, it.importance)
        }
        return json.encodeToString(MemoryExportBundle(items = items))
    }
}
