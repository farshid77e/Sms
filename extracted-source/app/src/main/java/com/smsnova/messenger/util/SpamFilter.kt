package com.smsnova.messenger.util

import android.content.Context
import com.smsnova.messenger.data.db.AppDatabase

/** Combines explicit user rules with the optional on-device Persian ML model. */
class SpamFilter(
    private val db: AppDatabase,
    private val context: Context? = null,
) {
    data class Rules(
        val blocked: Set<String>,
        val whitelisted: Set<String>,
        val words: List<String>,
    )

    data class Result(
        val isSpam: Boolean,
        val score: Float?,
        val reason: Reason,
    )

    enum class Reason { WHITELIST, BLOCKED_NUMBER, USER_KEYWORD, MODEL, BUILT_IN_KEYWORD, PROTECTED_MESSAGE, CLEAN }

    suspend fun loadRules(): Rules = Rules(
        blocked = db.spamNumberDao().allNumbers().toSet(),
        whitelisted = db.whitelistDao().allNumbers().toSet(),
        words = db.spamWordDao().allWords().map { it.lowercase() },
    )

    fun evaluate(
        rules: Rules,
        address: String,
        body: String,
        protectedMessage: Boolean = false,
    ): Result {
        if (rules.whitelisted.any { PhoneNumberMatcher.matches(it, address) }) {
            return Result(false, null, Reason.WHITELIST)
        }
        if (rules.blocked.any { PhoneNumberMatcher.matches(it, address) }) {
            return Result(true, 1f, Reason.BLOCKED_NUMBER)
        }

        val lower = body.lowercase()
        if (rules.words.any { it.isNotBlank() && lower.contains(it) }) {
            return Result(true, 1f, Reason.USER_KEYWORD)
        }
        // Contacts, banking notifications and OTPs are not auto-classified. Explicit user rules above still apply.
        if (protectedMessage) return Result(false, null, Reason.PROTECTED_MESSAGE)

        val model = context?.let { SpamModelProvider.get(it) }
        val score = model?.score(body)
        if (score != null && score >= model.threshold) return Result(true, score, Reason.MODEL)

        // Preserve the existing built-in keyword behaviour as a complementary rule.
        if (builtInKeywords.any { lower.contains(it) }) {
            return Result(true, score, Reason.BUILT_IN_KEYWORD)
        }
        return Result(false, score, Reason.CLEAN)
    }

    fun isSpam(
        rules: Rules,
        address: String,
        body: String,
        protectedMessage: Boolean = false,
    ): Boolean = evaluate(rules, address, body, protectedMessage).isSpam

    suspend fun isSpam(address: String, body: String): Boolean =
        isSpam(loadRules(), address, body)

    private companion object {
        val builtInKeywords = listOf(
            "winner", "prize", "lottery", "free money", "click here", "برنده", "جایزه",
        )
    }
}
