package com.smsnova.messenger.data.db


import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "conversations",
    indices = [Index("isPinned"), Index("date"), Index("category"), Index("isArchived")],
)
@Immutable
data class Conversation(
    @PrimaryKey val threadId: Long,
    val address: String,
    val recipientName: String? = null,
    val snippet: String? = null,
    val date: Long = 0,
    val unreadCount: Int = 0,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isMuted: Boolean = false,
    val muteUntil: Long = 0,
    val isSpam: Boolean = false,
    /** Classification source: model, blocked_number, user_keyword, built_in, whitelist, or legacy. */
    val spamSource: String? = null,
    val isHidden: Boolean = false,
    val isLocked: Boolean = false,
    val trashedAt: Long? = null,
    val customBubbleSent: String? = null,
    val customBubbleReceived: String? = null,
    val fontScale: Float = 1.0f,
    val simSlotId: Int = -1,
    val simSubscriptionId: Int = -1,
    val simCarrier: String? = null,
    val category: Int = 0,
)

@Entity(
    tableName = "messages",
    foreignKeys = [ForeignKey(
        entity = Conversation::class,
        parentColumns = ["threadId"],
        childColumns = ["threadId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("threadId"), Index("date"), Index("trashedAt"), Index("threadId", "date"), Index(value = ["systemKind", "systemId"], unique = true)],
)
data class Message(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val systemId: Long? = null,
    val systemKind: Int = 0,
    val threadId: Long,
    val address: String,
    val body: String,
    val bankNote: String? = null,
    val date: Long = 0,
    val type: Int = 1, // 1=inbox, 2=sent, 3=draft, 4=outbox, 5=failed, 6=queued
    val read: Boolean = false,
    val status: Int = 0, // 0=pending,1=sent,2=delivered,3=failed
    val sentAt: Long? = null,
    val deliveredAt: Long? = null,
    val receivedAt: Long? = null,
    val replyToMessageId: Long? = null,
    val replyToText: String? = null,
    val replyToSender: String? = null,
    val audioUri: String? = null,
    val audioDurationSec: Int = 0,
    val scheduledTimestamp: Long? = null,
    val trashedAt: Long? = null,
    val isPinned: Boolean = false,
    val simSlotId: Int = -1,
    val simSubscriptionId: Int = -1,
    val simCarrier: String? = null,
    val errorMessage: String? = null,
    val partsTotal: Int = 1,
    val partsSent: Int = 0,
    val partsDelivered: Int = 0,
    val reactions: String = "",
)

/** Projection used by the incremental sync. */
data class ThreadStats(
    val threadId: Long,
    val messageCount: Int,
    val maxDate: Long,
)

@Entity(tableName = "reactions")
data class Reaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val messageId: Long,
    val emoji: String,
    val reactorName: String? = null,
    val reactorNumber: String? = null,
    val timestamp: Long = 0,
    val isReactionNotification: Boolean = false,
)

@Entity(tableName = "quick_templates")
data class QuickTemplate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
)

@Entity(tableName = "spam_numbers")
data class SpamNumber(
    @PrimaryKey val number: String,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "spam_words")
data class SpamWord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val word: String,
)

@Entity(tableName = "whitelist")
data class WhitelistEntry(
    @PrimaryKey val number: String,
)

@Entity(tableName = "channels")
data class Channel(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String? = null,
    val recipients: String? = null,
    val isSubscribed: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "conversation_state")
data class ConversationState(
    @PrimaryKey val threadId: Long,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isMuted: Boolean = false,
    val muteUntil: Long = 0,
    val isSpam: Boolean = false,
    val isHidden: Boolean = false,
    val isLocked: Boolean = false,
    val trashedAt: Long? = null,
    val sentBubbleColor: Long? = null,
    val receivedBubbleColor: Long? = null,
    val wallpaperType: Int = 0,
    val wallpaperColor: Long = 0L,
    val wallpaperGradient: String = "",
    val wallpaperImageUri: String = "",
    val wallpaperBlur: Int = 0,
    val wallpaperDim: Int = 0,
    val soundUri: String = "",
    val simSlotId: Int = -1,
    val simSubscriptionId: Int = -1,
    val simCarrier: String? = null,
)

@Entity(tableName = "list_changes")
data class ListChange(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val threadId: Long,
    val action: String,
    val reason: String? = null,
    val at: Long = System.currentTimeMillis(),
)

@Entity(tableName = "channel_messages")
data class ChannelMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channelId: Long,
    val body: String,
    val date: Long = System.currentTimeMillis(),
    val sender: String? = null,
)
@Entity(tableName = "messages_fts")
@Fts4(contentEntity = Message::class)
data class MessageFts(
    val body: String,
)

@Entity(tableName = "conversations_fts")
@Fts4(contentEntity = Conversation::class)
data class ConversationFts(
    val address: String,
    val recipientName: String?,
    val snippet: String?,
)


/** Immutable, deduplicated record of an incoming SMS spam evaluation. */
@Entity(
    tableName = "spam_classification_events",
    indices = [Index("threadId"), Index("timestamp"), Index(value = ["isSpam", "source"])],
)
data class SpamClassificationEvent(
    @PrimaryKey val eventKey: String,
    val threadId: Long,
    val messageSystemId: Long? = null,
    val source: String,
    val isSpam: Boolean,
    val score: Float? = null,
    val timestamp: Long = System.currentTimeMillis(),
)
