package com.shailesh.aryaai.ai

import com.shailesh.aryaai.core.ActionRequest
import com.shailesh.aryaai.core.SupportedLanguage

/**
 * Resolves pronouns and conversational references ("this", "that", "it", "usko",
 * "wahi", "pichhla", "continue", "do it again") from the active conversation context.
 */
object ContextReferenceResolver {

    data class ResolvedReference(
        val resolvedText: String,
        val referencedContact: String? = null,
        val referencedApp: String? = null,
        val referencedFile: String? = null,
        val referencedMedia: String? = null,
        val isRepeatLastAction: Boolean = false,
        val isContinuePrevious: Boolean = false,
        val isAskLastMessage: Boolean = false,
        val unresolvedHint: String? = null
    )

    fun resolve(utterance: String, context: ConversationContext): ResolvedReference {
        val lower = utterance.lowercase().trim()
        var contact: String? = null
        var app: String? = null
        var file: String? = null
        var media: String? = null
        var unresolved: String? = null

        val isRepeat = listOf("do it again", "repeat that", "phir se karo", "dobara karo", "wahi karo").any { lower.contains(it) }
        val isContinue = listOf("continue", "wahi continue", "aage badho", "kal jo", "previous conversation").any { lower.contains(it) }
        val isLastMsg = listOf("last message", "pichhla message", "pichla message", "kya kaha tha", "previous message").any { lower.contains(it) }

        if (Regex("\\b(usko|use|unhe|him|her|that person)\\b").containsMatchIn(lower)) {
            if (!context.lastContactName.isNullOrBlank()) {
                contact = context.lastContactName
            } else if (lower.contains("likh") || lower.contains("message") || lower.contains("call") || lower.contains("bhej")) {
                unresolved = "Kis contact ke baare mein baat kar rahe ho?"
            }
        }

        if (Regex("\\b(wahi file|that file|same file|pichhli file|previous file)\\b").containsMatchIn(lower)) {
            if (!context.lastFilePath.isNullOrBlank()) file = context.lastFilePath
            else unresolved = "Pichhli koi file saved history mein nahi mili."
        }

        if (Regex("\\b(same app|wahi app|us app)\\b").containsMatchIn(lower)) {
            if (!context.lastAppName.isNullOrBlank()) app = context.lastAppName
        }

        if (Regex("\\b(previous song|pichhla gaana|last song|wahi gaana|agla gaana|next song)\\b").containsMatchIn(lower)) {
            media = context.lastMediaTitle
        }

        return ResolvedReference(
            resolvedText = utterance.trim(),
            referencedContact = contact,
            referencedApp = app,
            referencedFile = file,
            referencedMedia = media,
            isRepeatLastAction = isRepeat,
            isContinuePrevious = isContinue,
            isAskLastMessage = isLastMsg,
            unresolvedHint = unresolved
        )
    }

    fun detectLanguageSimple(text: String): SupportedLanguage {
        if (text.any { it in '\u0900'..'\u097F' }) return SupportedLanguage.HINDI
        val hinglishWords = setOf(
            "khol", "kholo", "kholna", "zara", "thoda", "awaaz", "kam", "jyada", "band", "chalu",
            "bhej", "likh", "usko", "pichhla", "pichla", "agla", "gaana", "mausam", "yaad", "kal",
            "aaj", "kya", "hai", "hoon", "karo", "kar", "do", "mujhe", "mera", "meri", "tum", "dhundo",
            "batao", "dikhao", "sikhana", "sikhao", "wahi", "nahi", "haan", "ji", "bhai", "paise"
        )
        val tokens = text.lowercase().split(Regex("[^a-z]+")).filter { it.isNotEmpty() }
        val hits = tokens.count { it in hinglishWords }
        return if (hits >= 1) SupportedLanguage.HINGLISH else SupportedLanguage.ENGLISH
    }
}
