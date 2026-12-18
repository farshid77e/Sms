package com.smsnova.messenger.data.db


import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ConversationStateSync {
    suspend fun mirror(db: AppDatabase, conv: Conversation) {
        withContext(Dispatchers.IO) {
            try {
                val existing = db.conversationStateDao().get(conv.threadId)
                val state = ConversationState(
                    threadId = conv.threadId,
                    isPinned = conv.isPinned,
                    isArchived = conv.isArchived,
                    isMuted = conv.isMuted,
                    muteUntil = conv.muteUntil,
                    isSpam = conv.isSpam,
                    isHidden = conv.isHidden,
                    isLocked = conv.isLocked,
                    trashedAt = conv.trashedAt,
                    sentBubbleColor = existing?.sentBubbleColor,
                    receivedBubbleColor = existing?.receivedBubbleColor,
                    wallpaperType = existing?.wallpaperType ?: 0,
                    wallpaperColor = existing?.wallpaperColor ?: 0L,
                    wallpaperGradient = existing?.wallpaperGradient ?: "",
                    wallpaperImageUri = existing?.wallpaperImageUri ?: "",
                    wallpaperBlur = existing?.wallpaperBlur ?: 0,
                    wallpaperDim = existing?.wallpaperDim ?: 0,
                    soundUri = existing?.soundUri ?: "",
                    simSlotId = conv.simSlotId,
                    simSubscriptionId = conv.simSubscriptionId,
                    simCarrier = conv.simCarrier,
                )
                db.conversationStateDao().upsert(state)
            } catch (e: Exception) {
                android.util.Log.e("SMSNova", "ConversationStateSync.mirror failed", e)
            }
        }
    }

    suspend fun mergeColors(
        db: AppDatabase,
        threadId: Long,
        sent: Long?,
        received: Long?,
        wallpaperType: Int,
    ) {
        withContext(Dispatchers.IO) {
            try {
                val existing = db.conversationStateDao().get(threadId)
                val conv = db.conversationDao().getById(threadId)
                val state = ConversationState(
                    threadId = threadId,
                    isPinned = conv?.isPinned ?: existing?.isPinned ?: false,
                    isArchived = conv?.isArchived ?: existing?.isArchived ?: false,
                    isMuted = conv?.isMuted ?: existing?.isMuted ?: false,
                    muteUntil = conv?.muteUntil ?: existing?.muteUntil ?: 0L,
                    isSpam = conv?.isSpam ?: existing?.isSpam ?: false,
                    isHidden = conv?.isHidden ?: existing?.isHidden ?: false,
                    isLocked = conv?.isLocked ?: existing?.isLocked ?: false,
                    trashedAt = conv?.trashedAt ?: existing?.trashedAt,
                    sentBubbleColor = sent,
                    receivedBubbleColor = received,
                    wallpaperType = wallpaperType,
                    wallpaperColor = existing?.wallpaperColor ?: 0L,
                    wallpaperGradient = existing?.wallpaperGradient ?: "",
                    wallpaperImageUri = existing?.wallpaperImageUri ?: "",
                    wallpaperBlur = existing?.wallpaperBlur ?: 0,
                    wallpaperDim = existing?.wallpaperDim ?: 0,
                    soundUri = existing?.soundUri ?: "",
                    simSlotId = conv?.simSlotId ?: existing?.simSlotId ?: -1,
                    simSubscriptionId = conv?.simSubscriptionId ?: existing?.simSubscriptionId ?: -1,
                    simCarrier = conv?.simCarrier ?: existing?.simCarrier,
                )
                if (sent == null && received == null && wallpaperType == 0 && existing?.sentBubbleColor == null && existing?.receivedBubbleColor == null) {
                    db.conversationStateDao().delete(threadId)
                } else {
                    db.conversationStateDao().upsert(state)
                }
            } catch (e: Exception) {
                android.util.Log.e("SMSNova", "ConversationStateSync.mergeColors failed", e)
            }
        }
    }
}
