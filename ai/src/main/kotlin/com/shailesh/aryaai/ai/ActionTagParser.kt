package com.shailesh.aryaai.ai

import com.shailesh.aryaai.core.ActionRequest

/**
 * Parses compact hidden action tags emitted by cloud AI models so conversational replies
 * actually execute real Android actions immediately!
 *
 * Format: [[ACTION:action.id|key=value|key2=value2]]
 * Example: [[ACTION:maps.search|query=Patna]]
 */
object ActionTagParser {
    private val tagRegex = Regex("\\[\\[ACTION:([a-z0-9._-]+)(?:\\|([^\\]]*))?\\]\\]", RegexOption.IGNORE_CASE)

    data class ParsedAiOutput(
        val cleanReply: String,
        val actions: List<ActionRequest>
    )

    fun parse(rawReply: String, userUtterance: String): ParsedAiOutput {
        val actions = mutableListOf<ActionRequest>()
        for (match in tagRegex.findAll(rawReply)) {
            val actionId = match.groupValues[1].trim().lowercase()
            val paramStr = match.groupValues.getOrNull(2).orEmpty()
            val params = linkedMapOf<String, String>()
            if (paramStr.isNotBlank()) {
                paramStr.split("|").forEach { pair ->
                    val idx = pair.indexOf('=')
                    if (idx > 0) {
                        val k = pair.substring(0, idx).trim()
                        val v = pair.substring(idx + 1).trim()
                        if (k.isNotEmpty()) params[k] = v
                    }
                }
            }
            actions.add(
                ActionRequest(
                    actionId = actionId,
                    parameters = params,
                    targetPackage = params["package"],
                    userUtterance = userUtterance,
                    confirmedByUser = true // User explicitly asked in conversation
                )
            )
        }
        val clean = tagRegex.replace(rawReply, "").replace(Regex("\\n{3,}"), "\n\n").trim()
        return ParsedAiOutput(clean, actions)
    }
}
