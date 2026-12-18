package com.smsnova.messenger.data.repository


/** One local incoming message with no system id, as seen by the sync fallback. */
data class FallbackFragment(val id: Long, val date: Long, val body: String)

/** The local row that becomes the system row, plus fragment rows that are absorbed. */
data class FallbackPick(val primaryId: Long, val duplicateIds: List<Long>)

/**
 * Matches a system SMS row to local rows that have no systemId yet.
 * Rules:
 * 1. |local date - system date| <= 2 minutes and equal body.
 * 2. System body equals the concatenation (by date) of local fragments in the
 *    same thread that all fall inside the same 2-minute window.
 */
object SmsSyncFallback {
    const val WINDOW_MS = 120_000L

    fun pick(fragments: List<FallbackFragment>, date: Long, body: String): FallbackPick? {
        val inWindow = fragments.filter { kotlin.math.abs(it.date - date) <= WINDOW_MS }
        val exact = inWindow.firstOrNull { it.body == body }
        if (exact != null) return FallbackPick(exact.id, emptyList())
        val ordered = inWindow
            .filter { it.body.isNotEmpty() }
            .sortedWith(compareBy<FallbackFragment> { it.date }.thenBy { it.id })
        if (ordered.size >= 2 && ordered.joinToString("") { it.body } == body) {
            return FallbackPick(ordered.first().id, ordered.drop(1).map { it.id })
        }
        return null
    }
}
