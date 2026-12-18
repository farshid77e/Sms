package com.smsnova.messenger.data.db


import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Upsert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations WHERE trashedAt IS NULL AND isArchived=0 AND isSpam=0 AND isHidden=0 ORDER BY isPinned DESC, date DESC")
    fun getAll(): Flow<List<Conversation>>

    @Query("SELECT * FROM conversations WHERE trashedAt IS NOT NULL ORDER BY trashedAt DESC")
    fun getTrashed(): Flow<List<Conversation>>

    @Query("SELECT * FROM conversations WHERE isHidden=1 AND trashedAt IS NULL ORDER BY date DESC")
    fun getHidden(): Flow<List<Conversation>>

    @Query("SELECT * FROM conversations WHERE isArchived=1 AND trashedAt IS NULL ORDER BY date DESC")
    fun getArchived(): Flow<List<Conversation>>

    @Query("SELECT * FROM conversations WHERE isSpam=1 AND trashedAt IS NULL ORDER BY date DESC")
    fun getSpam(): Flow<List<Conversation>>

    @Query("SELECT * FROM conversations WHERE threadId=:id")
    suspend fun getById(id: Long): Conversation?

    @Query("SELECT * FROM conversations WHERE recipientName LIKE '%' || :q || '%' OR address LIKE '%' || :q || '%' OR snippet LIKE '%' || :q || '%' ORDER BY date DESC")
    fun search(q: String): Flow<List<Conversation>>

    @Query("SELECT c.* FROM conversations c JOIN conversations_fts f ON c.rowid = f.rowid WHERE conversations_fts MATCH :q ORDER BY c.date DESC")
    fun searchFts(q: String): Flow<List<Conversation>>

    @Query("SELECT * FROM conversations WHERE address=:address LIMIT 1")
    suspend fun getByAddress(address: String): Conversation?

    /** One-shot read used by the sync fast path (no Flow emission). */
    @Query("SELECT * FROM conversations")
    suspend fun allOnce(): List<Conversation>

    @Query("SELECT COUNT(*) FROM conversations")
    suspend fun count(): Int

    @Upsert
    suspend fun insert(c: Conversation)

    @Update
    suspend fun update(c: Conversation)

    @Query("DELETE FROM conversations WHERE threadId=:id")
    suspend fun delete(id: Long)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE threadId=:threadId AND trashedAt IS NULL ORDER BY date ASC")
    fun getForThread(threadId: Long): Flow<List<Message>>

    @Query("SELECT * FROM messages WHERE threadId=:threadId AND isPinned=1 AND trashedAt IS NULL ORDER BY date ASC")
    fun getPinnedForThread(threadId: Long): Flow<List<Message>>

    @Query("SELECT * FROM messages WHERE threadId=:threadId AND trashedAt IS NULL")
    suspend fun getActiveForThread(threadId: Long): List<Message>

    @Query("SELECT COUNT(*) FROM messages WHERE threadId=:threadId AND trashedAt IS NULL AND (date > (SELECT date FROM messages WHERE id=:messageId) OR (date = (SELECT date FROM messages WHERE id=:messageId) AND id > :messageId))")
    suspend fun countNewerInThread(threadId: Long, messageId: Long): Int

    @Query("SELECT systemId FROM messages WHERE threadId=:threadId AND read=1 AND systemId IS NOT NULL")
    suspend fun readSystemIds(threadId: Long): List<Long>

    @Query("SELECT * FROM messages WHERE systemKind=:kind AND systemId=:systemId LIMIT 1")
    suspend fun findBySystemId(kind: Int, systemId: Long): Message?

    @Query("SELECT * FROM messages WHERE trashedAt IS NOT NULL ORDER BY trashedAt DESC")
    fun getTrashed(): Flow<List<Message>>

    @Query("SELECT * FROM messages WHERE threadId=:threadId AND trashedAt IS NOT NULL")
    suspend fun getTrashedForThread(threadId: Long): List<Message>

    @Query("DELETE FROM messages WHERE threadId=:threadId AND trashedAt IS NULL")
    suspend fun deleteActiveForThread(threadId: Long)

    @Query("SELECT * FROM messages WHERE threadId=:threadId AND trashedAt IS NULL ORDER BY date DESC")
    fun pagingForThread(threadId: Long): PagingSource<Int, Message>

    /** First page used to warm a chat before the screen animation finishes. */
    @Query("SELECT * FROM messages WHERE threadId=:threadId AND trashedAt IS NULL ORDER BY date DESC LIMIT :limit")
    suspend fun getRecentForThread(threadId: Long, limit: Int = 20): List<Message>

    @Query("SELECT * FROM messages WHERE id=:id")
    suspend fun getById(id: Long): Message?

    /** Incoming messages without a system id, oldest first per thread; used by the optional cleanup. */
    @Query("SELECT * FROM messages WHERE trashedAt IS NULL AND systemId IS NULL AND type=1 ORDER BY threadId ASC, date ASC, id ASC")
    suspend fun getNoSystemInbox(): List<Message>

    @Query("SELECT * FROM messages WHERE trashedAt IS NULL AND body LIKE '%' || :query || '%' ORDER BY date DESC LIMIT :limit")
    fun search(query: String, limit: Int = 100): Flow<List<Message>>

    @Query("SELECT m.* FROM messages m JOIN messages_fts f ON m.rowid = f.rowid WHERE messages_fts MATCH :query AND m.trashedAt IS NULL ORDER BY m.date DESC LIMIT :limit")
    fun searchFts(query: String, limit: Int = 100): Flow<List<Message>>

    @Query("SELECT * FROM messages WHERE trashedAt IS NULL AND bankNote IS NOT NULL ORDER BY date DESC")
    fun getBanking(): Flow<List<Message>>

    @Upsert
    suspend fun insert(m: Message): Long

    @Upsert
    suspend fun insertAll(items: List<Message>)

    /** Row count and newest date per thread, used to skip unchanged threads. */
    @Query("SELECT threadId, COUNT(*) AS messageCount, MAX(date) AS maxDate FROM messages GROUP BY threadId")
    suspend fun threadStats(): List<ThreadStats>

    @Update
    suspend fun update(m: Message)

    @Query("DELETE FROM messages WHERE threadId=:threadId")
    suspend fun deleteForThread(threadId: Long)

    @Query("UPDATE messages SET read=1 WHERE threadId=:threadId")
    suspend fun markRead(threadId: Long)

    @Query("UPDATE messages SET trashedAt=:ts WHERE id=:id")
    suspend fun trash(id: Long, ts: Long)

    @Query("UPDATE messages SET trashedAt=NULL WHERE id=:id")
    suspend fun restore(id: Long)

    @Query("DELETE FROM messages WHERE trashedAt IS NOT NULL AND trashedAt < :cutoff")
    suspend fun purgeOlderThan(cutoff: Long)

    @Query("SELECT * FROM messages WHERE scheduledTimestamp IS NOT NULL AND trashedAt IS NULL ORDER BY scheduledTimestamp ASC")
    fun getScheduled(): Flow<List<Message>>

    @Query("SELECT * FROM messages WHERE scheduledTimestamp IS NOT NULL AND trashedAt IS NULL ORDER BY scheduledTimestamp ASC")
    suspend fun getScheduledOnce(): List<Message>

    @Query("DELETE FROM messages WHERE id=:id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SpamNumberDao {
    @Query("SELECT * FROM spam_numbers ORDER BY addedAt DESC")
    fun getAll(): Flow<List<SpamNumber>>

    @Query("SELECT EXISTS(SELECT 1 FROM spam_numbers WHERE number=:number)")
    suspend fun isBlocked(number: String): Boolean

    @Query("SELECT number FROM spam_numbers")
    suspend fun allNumbers(): List<String>

    @Upsert
    suspend fun insert(s: SpamNumber)

    @Query("DELETE FROM spam_numbers WHERE number=:number")
    suspend fun delete(number: String)
}

@Dao
interface SpamWordDao {
    @Query("SELECT * FROM spam_words ORDER BY id ASC")
    fun getAll(): Flow<List<SpamWord>>

    @Query("SELECT word FROM spam_words")
    suspend fun allWords(): List<String>

    @Upsert
    suspend fun insert(w: SpamWord): Long

    @Query("DELETE FROM spam_words WHERE id=:id")
    suspend fun delete(id: Long)
}

@Dao
interface WhitelistDao {
    @Query("SELECT * FROM whitelist ORDER BY number ASC")
    fun getAll(): Flow<List<WhitelistEntry>>

    @Query("SELECT EXISTS(SELECT 1 FROM whitelist WHERE number=:number)")
    suspend fun isWhitelisted(number: String): Boolean

    @Query("SELECT number FROM whitelist")
    suspend fun allNumbers(): List<String>

    @Upsert
    suspend fun insert(w: WhitelistEntry)

    @Query("DELETE FROM whitelist WHERE number=:number")
    suspend fun delete(number: String)
}

@Dao
interface ReactionDao {
    @Query("SELECT * FROM reactions WHERE messageId=:messageId ORDER BY timestamp ASC")
    fun getForMessage(messageId: Long): Flow<List<Reaction>>

    @Upsert
    suspend fun insert(r: Reaction): Long

    @Query("DELETE FROM reactions WHERE id=:id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM reactions WHERE messageId=:messageId")
    suspend fun deleteForMessage(messageId: Long)
}

@Dao
interface ChannelDao {
    @Query("SELECT * FROM channels ORDER BY createdAt DESC")
    fun getAll(): Flow<List<Channel>>

    @Upsert
    suspend fun insert(c: Channel): Long

    @Query("DELETE FROM channels WHERE id=:id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM channel_messages WHERE channelId=:channelId ORDER BY date ASC")
    fun getMessages(channelId: Long): Flow<List<ChannelMessage>>

    @Upsert
    suspend fun insertMessage(m: ChannelMessage): Long
}

@Dao
interface QuickTemplateDao {
    @Query("SELECT * FROM quick_templates ORDER BY id ASC")
    fun getAll(): Flow<List<QuickTemplate>>

    @Upsert
    suspend fun insert(t: QuickTemplate): Long

    @Query("DELETE FROM quick_templates WHERE id=:id")
    suspend fun delete(id: Long)

    @Query("UPDATE quick_templates SET title=:title, content=:content WHERE id=:id")
    suspend fun update(id: Long, title: String, content: String)
}
@Dao
interface ListChangeDao {
    @Query("SELECT * FROM list_changes ORDER BY at DESC LIMIT :limit")
    fun getAll(limit: Int = 200): Flow<List<ListChange>>

    @Insert
    suspend fun insert(lc: ListChange)

    @Query("DELETE FROM list_changes WHERE at < :cutoff")
    suspend fun purgeOlderThan(cutoff: Long)
}

@Dao
interface ConversationStateDao {
    @Query("SELECT * FROM conversation_state WHERE threadId=:threadId")
    suspend fun get(threadId: Long): ConversationState?

    @Upsert
    suspend fun upsert(s: ConversationState)

    @Query("DELETE FROM conversation_state WHERE threadId=:threadId")
    suspend fun delete(threadId: Long)
}


@Dao
interface SpamClassificationEventDao {
    @Query("SELECT * FROM spam_classification_events ORDER BY timestamp DESC")
    fun getAll(): Flow<List<SpamClassificationEvent>>

    @Query("SELECT DISTINCT threadId FROM spam_classification_events WHERE isSpam=1")
    fun observeSpamClassifiedThreadIds(): Flow<List<Long>>

    @Query("SELECT COUNT(*) FROM spam_classification_events WHERE isSpam=1 AND eventKey NOT LIKE 'action:%'")
    fun observeTotalSpamMessageCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM spam_classification_events WHERE isSpam=1 AND source='manual_mark' AND eventKey LIKE 'action:%'")
    fun observeManualMarkCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(event: SpamClassificationEvent): Long

    @Query("SELECT COUNT(*) FROM spam_classification_events WHERE isSpam=1 AND source=:source AND eventKey NOT LIKE 'action:%'")
    suspend fun countSpamBySource(source: String): Int

    @Query("SELECT COUNT(*) FROM spam_classification_events WHERE isSpam=1 AND source=:source AND eventKey NOT LIKE 'action:%'")
    fun observeSpamCountBySource(source: String): Flow<Int>
}
