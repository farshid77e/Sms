package com.smsnova.messenger.data.db

/** Centralized audit logging for explicit user spam actions. */
object SpamEventLogger {
    suspend fun recordManualAction(
        db: AppDatabase,
        threadId: Long,
        source: String,
        isSpam: Boolean,
        timestamp: Long = System.currentTimeMillis(),
    ) {
        val key = "action:$source:$threadId:$timestamp"
        db.spamClassificationEventDao().insert(
            SpamClassificationEvent(
                eventKey = key,
                threadId = threadId,
                source = source,
                isSpam = isSpam,
                score = null,
                timestamp = timestamp,
            )
        )
    }
}
