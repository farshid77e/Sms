package com.smsnova.messenger.data.db


import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        Conversation::class, Message::class, Reaction::class,
        QuickTemplate::class, SpamNumber::class, SpamWord::class, WhitelistEntry::class,
        Channel::class, ChannelMessage::class, ListChange::class,
        MessageFts::class, ConversationFts::class, ConversationState::class,
        BankTransaction::class, SpamClassificationEvent::class,
    ],
    version = 12,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun quickTemplateDao(): QuickTemplateDao
    abstract fun channelDao(): ChannelDao
    abstract fun spamNumberDao(): SpamNumberDao
    abstract fun spamWordDao(): SpamWordDao
    abstract fun whitelistDao(): WhitelistDao
    abstract fun reactionDao(): ReactionDao
    abstract fun listChangeDao(): ListChangeDao
    abstract fun conversationStateDao(): ConversationStateDao
    abstract fun bankTransactionDao(): BankTransactionDao
    abstract fun spamClassificationEventDao(): SpamClassificationEventDao
}