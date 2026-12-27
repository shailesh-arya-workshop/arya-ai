package com.shailesh.aryaai.teacharya

import com.shailesh.aryaai.automation.ActionExecutionEngine
import com.shailesh.aryaai.automation.WorkflowEngine
import com.shailesh.aryaai.automation.WorkflowRunReport
import com.shailesh.aryaai.core.ActionRequest
import com.shailesh.aryaai.core.ActionRiskLevel
import com.shailesh.aryaai.core.AryaError
import com.shailesh.aryaai.core.AryaResult
import com.shailesh.aryaai.security.BankingProtectionEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class SkillStep(
    val order: Int,
    val label: String,
    val actionId: String,
    val parameters: Map<String, String> = emptyMap(),
    val targetPackage: String? = null,
    val riskLevel: ActionRiskLevel = ActionRiskLevel.LOW
)

@Serializable
data class SkillVersionSnapshot(
    val version: Int,
    val description: String,
    val steps: List<SkillStep>,
    val savedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class LearnedSkill(
    val id: String,
    val name: String,
    val description: String,
    val shortcutPhrase: String,
    val steps: List<SkillStep>,
    val requiredPermissions: List<String> = emptyList(),
    val overallRisk: ActionRiskLevel = ActionRiskLevel.LOW,
    val version: Int = 1,
    val history: List<SkillVersionSnapshot> = emptyList(),
    val runCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class ParsedTeachingDraft(
    val suggestedName: String,
    val steps: List<SkillStep>,
    val requiredPermissions: List<String>,
    val unclearQuestions: List<String>,
    val overallRisk: ActionRiskLevel,
    val rejectedReason: String? = null
)

/**
 * Teach ARYA Engine — enables teaching reusable workflows via natural conversation
 * (Hindi/English/Hinglish) OR visual editing, with version history, JSON import/export,
 * dry-run testing, banking exclusion, and sensitive-skill confirmation gates.
 */
class TeachAryaEngine(
    private val bankingProtection: BankingProtectionEngine
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private val _skills = MutableStateFlow<List<LearnedSkill>>(emptyList())
    val skills: StateFlow<List<LearnedSkill>> = _skills.asStateFlow()

    fun parseNaturalExplanation(name: String, explanation: String): ParsedTeachingDraft {
        val rawClauses = explanation
            .split(Regex("(?i)\\b(aur phir|uske baad|phir|and then|after that|then|next|aur|and)\\b|[,;\\n]+"))
            .map { it.trim() }
            .filter { it.length >= 3 }

        val steps = mutableListOf<SkillStep>()
        val perms = linkedSetOf<String>()
        val unclear = mutableListOf<String>()
        var maxRisk = ActionRiskLevel.LOW
        var rejected: String? = null

        rawClauses.forEachIndexed { idx, clause ->
            val lower = clause.lowercase()

            if (bankingProtection.isPaymentActionRequest("teach.step", lower)) {
                rejected = "Banking/payment steps cannot be saved in ARYA skills for your protection."
                return@forEachIndexed
            }

            val step = when {
                lower.contains("whatsapp") -> {
                    if (lower.contains("bhej") || lower.contains("send") || lower.contains("message") || lower.contains("likh")) {
                        perms.add("READ_CONTACTS")
                        maxRisk = upgradeRisk(maxRisk, ActionRiskLevel.HIGH)
                        SkillStep(idx + 1, clause, "comms.whatsapp.draft", mapOf("text" to clause), "com.whatsapp", ActionRiskLevel.HIGH)
                    } else {
                        SkillStep(idx + 1, clause, "app.open", mapOf("app" to "WhatsApp"), "com.whatsapp", ActionRiskLevel.LOW)
                    }
                }
                lower.contains("youtube") -> {
                    if (lower.contains("play") || lower.contains("chala") || lower.contains("lagao") || lower.contains("search") || lower.contains("dhundo")) {
                        SkillStep(idx + 1, clause, "media.youtube.search", mapOf("query" to clause), "com.google.android.youtube", ActionRiskLevel.LOW)
                    } else {
                        SkillStep(idx + 1, clause, "app.open", mapOf("app" to "YouTube"), "com.google.android.youtube", ActionRiskLevel.LOW)
                    }
                }
                lower.contains("volume") || lower.contains("awaaz") -> {
                    val dir = if (lower.contains("kam") || lower.contains("down") || lower.contains("low")) "down" else "up"
                    SkillStep(idx + 1, clause, "system.volume.media", mapOf("direction" to dir), riskLevel = ActionRiskLevel.LOW)
                }
                lower.contains("flashlight") || lower.contains("torch") -> {
                    perms.add("CAMERA")
                    val on = !(lower.contains("band") || lower.contains("off"))
                    SkillStep(idx + 1, clause, "system.flashlight", mapOf("enabled" to on.toString()), riskLevel = ActionRiskLevel.LOW)
                }
                lower.contains("reminder") || lower.contains("yaad dila") -> {
                    perms.add("POST_NOTIFICATIONS")
                    maxRisk = upgradeRisk(maxRisk, ActionRiskLevel.MEDIUM)
                    SkillStep(idx + 1, clause, "scheduler.reminder.create", mapOf("title" to clause), riskLevel = ActionRiskLevel.MEDIUM)
                }
                lower.contains("khol") || lower.contains("open") -> {
                    val app = clause.replace(Regex("(?i)(kholo|kholna|khol|open|zara|app)"), "").trim()
                    if (app.isBlank()) {
                        unclear.add("Kaunsa app kholna hai for step ${idx + 1} ('$clause')?")
                        SkillStep(idx + 1, clause, "app.open", emptyMap(), riskLevel = ActionRiskLevel.LOW)
                    } else {
                        SkillStep(idx + 1, clause, "app.open", mapOf("app" to app), riskLevel = ActionRiskLevel.LOW)
                    }
                }
                else -> {
                    unclear.add("Step ${idx + 1} ('$clause') thoda aur clear bata sakte ho?")
                    SkillStep(idx + 1, clause, "assistant.note", mapOf("text" to clause), riskLevel = ActionRiskLevel.LOW)
                }
            }
            steps.add(step)
        }

        return ParsedTeachingDraft(
            suggestedName = name.trim().ifEmpty { "Custom Skill" },
            steps = steps,
            requiredPermissions = perms.toList(),
            unclearQuestions = unclear,
            overallRisk = maxRisk,
            rejectedReason = rejected
        )
    }

    fun saveSkill(
        name: String,
        description: String,
        shortcutPhrase: String,
        steps: List<SkillStep>,
        requiredPermissions: List<String> = emptyList()
    ): AryaResult<LearnedSkill> {
        if (name.isBlank()) return AryaResult.Failure(AryaError.Validation("Skill name is required."))
        if (steps.isEmpty()) return AryaResult.Failure(AryaError.Validation("At least one step is required."))

        for (step in steps) {
            if (step.targetPackage != null) {
                val decision = bankingProtection.evaluatePackage(step.targetPackage, source = "teach_arya")
                if (decision.blocked) {
                    return AryaResult.Failure(AryaError.BankingProtectionBlocked(step.targetPackage, decision.reason))
                }
            }
            if (bankingProtection.isPaymentActionRequest(step.actionId, step.label)) {
                return AryaResult.Failure(
                    AryaError.BankingProtectionBlocked("teach.arya", "Financial steps are forbidden in learned skills.")
                )
            }
        }

        val overallRisk = steps.maxOfOrNull { it.riskLevel } ?: ActionRiskLevel.LOW
        val skill = LearnedSkill(
            id = "skill_${UUID.randomUUID()}",
            name = name.trim(),
            description = description.trim(),
            shortcutPhrase = shortcutPhrase.trim().lowercase().ifEmpty { name.trim().lowercase() },
            steps = steps.mapIndexed { idx, s -> s.copy(order = idx + 1) },
            requiredPermissions = requiredPermissions.distinct(),
            overallRisk = overallRisk,
            version = 1,
            history = listOf(SkillVersionSnapshot(1, description.trim(), steps))
        )
        _skills.value = listOf(skill) + _skills.value
        return AryaResult.Success(skill)
    }

    fun updateSkill(id: String, newName: String, newDescription: String, newSteps: List<SkillStep>): AryaResult<LearnedSkill> {
        val current = _skills.value.firstOrNull { it.id == id }
            ?: return AryaResult.Failure(AryaError.NotFound("Skill not found"))
        if (newSteps.isEmpty()) return AryaResult.Failure(AryaError.Validation("Skill must have at least one step."))
        val nextVersion = current.version + 1
        val updated = current.copy(
            name = newName.trim().ifEmpty { current.name },
            description = newDescription.trim(),
            steps = newSteps.mapIndexed { idx, s -> s.copy(order = idx + 1) },
            overallRisk = newSteps.maxOfOrNull { it.riskLevel } ?: ActionRiskLevel.LOW,
            version = nextVersion,
            history = current.history + SkillVersionSnapshot(nextVersion, newDescription.trim(), newSteps),
            updatedAtMs = System.currentTimeMillis()
        )
        _skills.value = _skills.value.map { if (it.id == id) updated else it }
        return AryaResult.Success(updated)
    }

    fun deleteSkill(id: String) {
        _skills.value = _skills.value.filterNot { it.id == id }
    }

    fun search(query: String): List<LearnedSkill> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return _skills.value
        return _skills.value.filter {
            it.name.lowercase().contains(q) ||
                it.shortcutPhrase.contains(q) ||
                it.description.lowercase().contains(q)
        }
    }

    fun matchByUtterance(utterance: String): LearnedSkill? {
        val u = utterance.trim().lowercase()
        return _skills.value.firstOrNull { u.contains(it.shortcutPhrase) || u.contains(it.name.lowercase()) }
    }

    /** Dry-run validator — checks steps without executing device actions. */
    fun dryRun(skill: LearnedSkill): List<String> = buildList {
        add("Dry-run for '${skill.name}' (v${skill.version}, Risk: ${skill.overallRisk.label})")
        skill.steps.forEach { step ->
            val blocked = step.targetPackage?.let { bankingProtection.evaluatePackage(it, source = "dry_run").blocked } ?: false
            val flag = when {
                blocked -> "BLOCKED (Protected App)"
                step.riskLevel.requiresConfirmation -> "REQUIRES CONFIRMATION"
                else -> "READY"
            }
            add("${step.order}. [${flag}] ${step.label} -> ${step.actionId}")
        }
    }

    suspend fun replaySkill(
        skill: LearnedSkill,
        workflowEngine: WorkflowEngine,
        userConfirmedSensitive: Boolean
    ): WorkflowRunReport {
        val requests = skill.steps.map { step ->
            ActionRequest(
                actionId = step.actionId,
                parameters = step.parameters,
                targetPackage = step.targetPackage,
                userUtterance = step.label,
                confirmedByUser = if (step.riskLevel.requiresConfirmation) userConfirmedSensitive else true
            )
        }
        val report = workflowEngine.runWorkflow(skill.name, requests)
        _skills.value = _skills.value.map {
            if (it.id == skill.id) it.copy(runCount = it.runCount + 1, updatedAtMs = System.currentTimeMillis()) else it
        }
        return report
    }

    fun exportSkillJson(skill: LearnedSkill): String = json.encodeToString(skill)

    fun importSkillJson(rawJson: String): AryaResult<LearnedSkill> = try {
        val parsed = json.decodeFromString<LearnedSkill>(rawJson)
        saveSkill(parsed.name, parsed.description, parsed.shortcutPhrase, parsed.steps, parsed.requiredPermissions)
    } catch (e: Exception) {
        AryaResult.Failure(AryaError.Validation("Invalid skill JSON: ${e.message}"))
    }

    private fun upgradeRisk(a: ActionRiskLevel, b: ActionRiskLevel): ActionRiskLevel =
        if (b.ordinal > a.ordinal) b else a
}
