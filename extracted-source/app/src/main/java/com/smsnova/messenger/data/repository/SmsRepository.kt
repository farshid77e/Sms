package com.smsnova.messenger.data.repository


import android.content.ContentValues
import android.content.Context
import android.provider.ContactsContract
import android.provider.Telephony
import android.util.Log
import androidx.room.withTransaction
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.smsnova.messenger.data.db.AppDatabase
import com.smsnova.messenger.DeliveryReceiver
import com.smsnova.messenger.data.db.Conversation
import com.smsnova.messenger.data.db.Message
import com.smsnova.messenger.bank.BankMessageParser
import com.smsnova.messenger.data.db.BankTransaction
import com.smsnova.messenger.util.SpamFilter
import com.smsnova.messenger.worker.ScheduledSmsWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class SmsRepository(private val context: Context, private val db: AppDatabase) {

    data class SyncResult(val rowsRead: Int, val conversations: Int, val error: String?)

    /** Small in-memory cache for the first chat page. */
    private val prefetchCache = object : android.util.LruCache<Long, List<Message>>(12) {}

    fun cachedPrefetch(threadId: Long): List<Message> = prefetchCache.get(threadId) ?: emptyList()

    /**
     * Reads the newest 20 messages before the chat screen opens. This warms
     * SQLite and gives the first frame data without waiting for Paging.
     */
    suspend fun prefetch(threadId: Long): List<Message> = withContext(Dispatchers.IO) {
        prefetchCache.get(threadId)?.let { return@withContext it }
        val rows = db.messageDao().getRecentForThread(threadId, 20)
        prefetchCache.put(threadId, rows)
        rows
    }

    companion object {
        const val TAG = "SMSNova"
    }

    /**
     * Reads the system SMS store and writes only what changed.
     *
     * The old version deleted and re-inserted every message of every thread on
     * each start. That caused thousands of database writes and a laggy list.
     * Now the whole write phase runs in one transaction and threads whose rows
     * did not change are skipped.
     */
    suspend fun syncFromSystem(): SyncResult = withContext(Dispatchers.IO) {
        var rowsRead = 0
        var convCount = 0
        var lastError: String? = null
        try {
            val hasSmsPerm = context.checkSelfPermission(android.Manifest.permission.READ_SMS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!hasSmsPerm) {
                lastError = "READ_SMS permission not granted"
                Log.e(TAG, lastError)
                return@withContext SyncResult(0, 0, lastError)
            }

            // 0. Fast path: skip the whole sync when the system store did not change.
            val signature = systemSignature()
            val prefs = com.smsnova.messenger.util.AppSettings.prefs(context)
            if (signature != -1L &&
                signature == prefs.getLong(com.smsnova.messenger.util.AppSettings.KEY_SYNC_SIGNATURE, -1L) &&
                db.conversationDao().count() > 0
            ) {
                Log.d(TAG, "syncFromSystem skipped: system store unchanged")
                return@withContext SyncResult(0, 0, null)
            }

            // 1. Read the system SMS store once.
            val syncStartedAt = System.currentTimeMillis()
            val rowsByThread = HashMap<Long, MutableList<SmsRow>>()
            val projection = arrayOf(
                Telephony.Sms._ID,
                Telephony.Sms.THREAD_ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE,
                Telephony.Sms.READ,
            )
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} ASC",
            )?.use { c ->
                val idxId = c.getColumnIndexOrThrow(Telephony.Sms._ID)
                val idxThread = c.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
                val idxAddress = c.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val idxBody = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val idxDate = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val idxType = c.getColumnIndexOrThrow(Telephony.Sms.TYPE)
                val idxRead = c.getColumnIndexOrThrow(Telephony.Sms.READ)
                while (c.moveToNext()) {
                    rowsRead++
                    val threadId = c.getLong(idxThread)
                    rowsByThread.getOrPut(threadId) { ArrayList() }.add(
                        SmsRow(
                            systemId = c.getLong(idxId),
                            address = c.getString(idxAddress) ?: "",
                            body = c.getString(idxBody) ?: "",
                            date = c.getLong(idxDate),
                            type = c.getInt(idxType),
                            read = c.getInt(idxRead) == 1,
                        )
                    )
                }
            }
            Log.d(TAG, "rowsRead=$rowsRead threads=${rowsByThread.size}")

            // 2. Load the current database state once.
            val existing = db.conversationDao().allOnce().associateBy { it.threadId }
            val stats = db.messageDao().threadStats().associateBy { it.threadId }
            val spamFilter = SpamFilter(db, context)
            val rules = spamFilter.loadRules()

            // 3. Resolve contact names only for threads that have no name yet.
            val names = HashMap<Long, String>()
            for ((threadId, msgs) in rowsByThread) {
                val address = msgs.lastOrNull { it.address.isNotBlank() }?.address ?: continue
                if (address.isBlank()) continue
                com.smsnova.messenger.util.ContactsRepository.resolveName(context, address)?.let { names[threadId] = it }
            }

            // 4. One transaction: one Room invalidation, no list flicker.
            db.withTransaction {
                for ((threadId, msgs) in rowsByThread) {
                    try {
                    val last = msgs.maxByOrNull { it.date } ?: continue
                    val address = msgs.firstOrNull { it.address.isNotBlank() }?.address ?: last.address
                    val locallyRead = db.messageDao().readSystemIds(threadId).toHashSet()
                    val unread = msgs.count { !it.read && it.type == Telephony.Sms.MESSAGE_TYPE_INBOX && it.systemId !in locallyRead }
                    val prev = existing[threadId]
                    val name = prev?.recipientName?.takeIf { it.isNotBlank() && it != prev.address }
                        ?: names[threadId]
                        ?: address
                    val prevStats = stats[threadId]
                    val messagesChanged = prevStats == null ||
                        prevStats.messageCount != msgs.size ||
                        prevStats.maxDate != last.date

                    val hasOutgoing = msgs.any { it.type != Telephony.Sms.MESSAGE_TYPE_INBOX }
                    val isContact = names.containsKey(threadId) ||
                        (prev?.recipientName != null && prev.recipientName != prev.address)
                    val isBanking = com.smsnova.messenger.util.BankingClassifier.isBanking(address, last.body)
                    val hasOtp = com.smsnova.messenger.util.OtpDetector.detect(last.body).any {
                        it.kind == com.smsnova.messenger.util.OtpDetector.Kind.OTP
                    }
                    val protectedMessage = hasOutgoing || isContact || isBanking || hasOtp
                    val spamDecision = spamFilter.evaluate(rules, address, last.body, protectedMessage)
                    val isSpam = when {
                        prev?.spamSource == "manual_restore" -> false
                        spamDecision.reason == SpamFilter.Reason.WHITELIST ||
                            spamDecision.reason == SpamFilter.Reason.PROTECTED_MESSAGE -> false
                        prev?.isSpam == true -> true
                        else -> spamDecision.isSpam
                    }
                    val spamSource = if (!isSpam) {
                        when {
                            prev?.spamSource == "manual_restore" -> "manual_restore"
                            spamDecision.reason == SpamFilter.Reason.WHITELIST -> "whitelist"
                            else -> null
                        }
                    } else if (prev?.isSpam == true && !spamDecision.isSpam) {
                        prev.spamSource ?: "legacy"
                    } else {
                        when (spamDecision.reason) {
                            SpamFilter.Reason.BLOCKED_NUMBER -> "blocked_number"
                            SpamFilter.Reason.USER_KEYWORD -> "user_keyword"
                            SpamFilter.Reason.MODEL -> "model"
                            SpamFilter.Reason.BUILT_IN_KEYWORD -> "built_in"
                            else -> prev?.spamSource ?: "legacy"
                        }
                    }

                    if (prev != null && !messagesChanged &&
                        prev.snippet == last.body &&
                        prev.date == last.date &&
                        prev.unreadCount == unread &&
                        prev.isSpam == isSpam
                    ) {
                        val resolved = names[threadId]
                        if (!resolved.isNullOrBlank() && resolved != prev.recipientName) {
                            val updated = prev.copy(recipientName = resolved)
                            db.conversationDao().update(updated)
                            com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
                        }
                        continue
                    }
                    if (prev != null && prev.isSpam != isSpam) {
                        try {
                            db.listChangeDao().insert(
                                com.smsnova.messenger.data.db.ListChange(
                                    threadId = threadId,
                                    action = if (isSpam) "moved_to_spam" else "removed_from_spam",
                                    reason = "auto-spam rule",
                                )
                            )
                        } catch (e: Exception) {
                            Log.e(TAG, "listChange insert failed", e)
                        }
                    }
                    if (prev == null) {
                        val newConv = Conversation(
                            threadId = threadId,
                            address = address,
                            recipientName = name,
                            snippet = last.body,
                            date = last.date,
                            unreadCount = unread,
                            isSpam = isSpam,
                            spamSource = spamSource,
                        )
                        db.conversationDao().insert(newConv)
                        com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, newConv)
                    } else {
                        val updated = prev.copy(
                            address = if (prev.address.isBlank()) address else prev.address,
                            recipientName = name,
                            snippet = last.body,
                            date = last.date,
                            unreadCount = unread,
                            isSpam = isSpam,
                            spamSource = spamSource,
                        )
                        db.conversationDao().update(updated)
                        com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
                    }
                    convCount++

                    if (messagesChanged) {
                        val existing = db.messageDao().getActiveForThread(threadId) + db.messageDao().getTrashedForThread(threadId)
                        val systemIds = msgs.map { it.systemId }.toSet()
                        val consumed = HashSet<Long>()
                        // Upsert each system message, preserving local status for sent ones.
                        for (r in msgs.sortedBy { it.date }) {
                            var match = existing.firstOrNull { it.systemId == r.systemId }
                                ?: existing.firstOrNull {
                                    it.id !in consumed && it.systemId == null &&
                                        (it.type == Telephony.Sms.MESSAGE_TYPE_INBOX) == (r.type == Telephony.Sms.MESSAGE_TYPE_INBOX) &&
                                        kotlin.math.abs(it.date - r.date) <= SmsSyncFallback.WINDOW_MS &&
                                        it.body == r.body
                                }
                            var duplicateIds: List<Long> = emptyList()
                            if (match == null) {
                                val fragments = existing
                                    .filter { it.id !in consumed && it.systemId == null && it.type == Telephony.Sms.MESSAGE_TYPE_INBOX && r.type == Telephony.Sms.MESSAGE_TYPE_INBOX }
                                    .map { FallbackFragment(it.id, it.date, it.body) }
                                val pick = SmsSyncFallback.pick(fragments, r.date, r.body)
                                if (pick != null) {
                                    match = existing.firstOrNull { it.id == pick.primaryId }
                                    duplicateIds = pick.duplicateIds
                                }
                            }
                            if (match != null) {
                                consumed += match.id
                                for (dupId in duplicateIds) {
                                    consumed += dupId
                                    db.messageDao().deleteById(dupId)
                                    Log.d(TAG, "sync fallback absorbed fragment id=$dupId into id=${match.id} thread=$threadId")
                                }
                                db.messageDao().update(
                                    match.copy(
                                        systemId = r.systemId,
                                        systemKind = 0,
                                        address = r.address,
                                        body = r.body,
                                        date = r.date,
                                        type = r.type,
                                        read = r.read || match.read,
                                    )
                                )
                                if (com.smsnova.messenger.util.BankingClassifier.isBanking(r.address, r.body)) {
                                    BankMessageParser.parse(r.body)?.let { tx ->
                                        db.bankTransactionDao().upsert(
                                            BankTransaction(
                                                messageId = match.id,
                                                threadId = threadId,
                                                direction = tx.direction.name,
                                                amount = tx.amount,
                                                currency = tx.currency,
                                                balance = tx.balance,
                                                card = tx.card,
                                                account = tx.account,
                                                merchant = tx.merchant,
                                                dateTime = tx.dateTime,
                                                bankName = tx.bankName,
                                                rawBody = r.body,
                                            )
                                        )
                                    }
                                }
                            } else {
                                val newId = db.messageDao().insert(
                                    Message(
                                        systemId = r.systemId,
                                        systemKind = 0,
                                        threadId = threadId,
                                        address = r.address,
                                        body = r.body,
                                        date = r.date,
                                        type = r.type,
                                        read = r.read,
                                    )
                                )
                                if (com.smsnova.messenger.util.BankingClassifier.isBanking(r.address, r.body)) {
                                    BankMessageParser.parse(r.body)?.let { tx ->
                                        db.bankTransactionDao().upsert(
                                            BankTransaction(
                                                messageId = newId,
                                                threadId = threadId,
                                                direction = tx.direction.name,
                                                amount = tx.amount,
                                                currency = tx.currency,
                                                balance = tx.balance,
                                                card = tx.card,
                                                account = tx.account,
                                                merchant = tx.merchant,
                                                dateTime = tx.dateTime,
                                                bankName = tx.bankName,
                                                rawBody = r.body,
                                            )
                                        )
                                    }
                                }
                            }
                        }
                        // Move local rows no longer in system store to Trash (not hard delete).
                        val now = System.currentTimeMillis()
                        for (m in existing) {
                            if (m.id in consumed) continue
                            if (m.systemId != null && m.systemId !in systemIds &&
                                m.date < syncStartedAt - 120_000L && // rows that arrived while this sync ran are not gone
                                m.scheduledTimestamp == null && m.type !in listOf(4,5,6) // not outbox/failed/queued
                            ) {
                                db.messageDao().trash(m.id, now)
                            }
                        }
                    }
                    } catch (e: Exception) {
                        Log.e(TAG, "sync thread $threadId failed", e)
                    }
                }
            }
            if (signature != -1L) {
                prefs.edit()
                    .putLong(com.smsnova.messenger.util.AppSettings.KEY_SYNC_SIGNATURE, signature)
                    .apply()
            }
            if (convCount > 20) safetySnapshot(context)
            Log.d(TAG, "syncFromSystem done changed=$convCount")
        } catch (e: Exception) {
            Log.e(TAG, "syncFromSystem failed", e)
            lastError = e.message
        }
        SyncResult(rowsRead, convCount, lastError)
    }

    /**
     * Cheap fingerprint of the system SMS store (row count, newest date and
     * unread count). It scans one row per message but reads only numbers, so it
     * is much faster than reading every body and touching the database.
     */
    private fun systemSignature(): Long {
        return try {
            val projection = arrayOf(Telephony.Sms.DATE, Telephony.Sms.READ)
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                null,
                null,
                null,
            )?.use { c ->
                val idxDate = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val idxRead = c.getColumnIndexOrThrow(Telephony.Sms.READ)
                var count = 0L
                var newest = 0L
                var unread = 0L
                while (c.moveToNext()) {
                    count++
                    val d = c.getLong(idxDate)
                    if (d > newest) newest = d
                    if (c.getInt(idxRead) == 0) unread++
                }
                (count shl 20) xor newest xor (unread shl 8)
            } ?: -1L
        } catch (e: Exception) {
            Log.e(TAG, "systemSignature failed", e)
            -1L
        }
    }

    private fun resolveContactName(number: String): String? {
        if (number.isBlank()) return null
        val hasContacts = context.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!hasContacts) return null
        return try {
            val uri = android.net.Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                android.net.Uri.encode(number)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null, null, null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                    if (idx >= 0) c.getString(idx) else null
                } else null
            }
        } catch (e: Exception) {
            Log.e(TAG, "resolveContactName failed for $number", e)
            null
        }
    }

    suspend fun sendSms(address: String, body: String, simSlot: Int = -1, replyToMessageId: Long? = null, replyToText: String? = null, replyToSender: String? = null): Long = withContext(Dispatchers.IO) {
        try {
            val smsManager = if (simSlot >= 0) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    android.telephony.SmsManager.getDefault().createForSubscriptionId(simSlot)
                } else {
                    android.telephony.SmsManager.getSmsManagerForSubscriptionId(simSlot)
                }
            } else {
                android.telephony.SmsManager.getDefault()
            }
            val parts = smsManager.divideMessage(body)
            if (parts.size > 30) throw IllegalArgumentException("Message too long")
            val deliveryReports = com.smsnova.messenger.util.AppSettings.prefs(context)
                .getBoolean(com.smsnova.messenger.util.AppSettings.KEY_DELIVERY_REPORTS, true)
            val threadId = Telephony.Threads.getOrCreateThreadId(context, address)
            if (db.conversationDao().getById(threadId) == null) {
                val newConv = Conversation(threadId = threadId, address = address, recipientName = address, snippet = body, date = System.currentTimeMillis())
                db.conversationDao().insert(newConv)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, newConv)
            }
            val msg = Message(
                threadId = threadId,
                address = address,
                body = body,
                date = System.currentTimeMillis(),
                type = Telephony.Sms.MESSAGE_TYPE_SENT,
                status = 0,
                simSlotId = simSlot,
                simSubscriptionId = simSlot,
                simCarrier = com.smsnova.messenger.util.SimUtils.carrierName(context, simSlot),
                partsTotal = parts.size,
                replyToMessageId = replyToMessageId,
                replyToText = replyToText,
                replyToSender = replyToSender,
            )
            val msgId = db.messageDao().insert(msg)
            val baseCode = (System.currentTimeMillis() and 0x7fffffff).toInt()
            val sentIntents = ArrayList<android.app.PendingIntent>(parts.size)
            val deliveryIntents = if (deliveryReports) ArrayList<android.app.PendingIntent>(parts.size) else null
            for (i in parts.indices) {
                val sentIntent = android.app.PendingIntent.getBroadcast(
                    context,
                    baseCode + i,
                    android.content.Intent(DeliveryReceiver.ACTION_SENT).apply {
                        setPackage(context.packageName)
                        putExtra(DeliveryReceiver.EXTRA_MESSAGE_ID, msgId)
                    },
                    android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
                )
                sentIntents.add(sentIntent)
                if (deliveryReports) {
                    val deliveryIntent = android.app.PendingIntent.getBroadcast(
                        context,
                        baseCode + 1000 + i,
                        android.content.Intent(DeliveryReceiver.ACTION_STATUS).apply {
                            setPackage(context.packageName)
                            putExtra(DeliveryReceiver.EXTRA_MESSAGE_ID, msgId)
                        },
                        android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
                    )
                    deliveryIntents?.add(deliveryIntent)
                }
            }
            if (parts.size == 1) {
                smsManager.sendTextMessage(address, null, body, sentIntents.firstOrNull(), deliveryIntents?.firstOrNull())
            } else {
                smsManager.sendMultipartTextMessage(address, null, parts, sentIntents, deliveryIntents)
            }
            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, address)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, System.currentTimeMillis())
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                put(Telephony.Sms.THREAD_ID, threadId)
                put(Telephony.Sms.READ, 1)
            }
            val insertedUri = context.contentResolver.insert(Telephony.Sms.CONTENT_URI, values)
            val systemId = insertedUri?.lastPathSegment?.toLongOrNull()
            if (systemId != null) {
                db.messageDao().update(db.messageDao().getById(msgId)!!.copy(systemId = systemId, systemKind = 0))
            }
            Log.d(TAG, "sendSms ok parts=${parts.size} deliveryReports=$deliveryReports sentIntents=${sentIntents.size} deliveryIntents=${deliveryIntents?.size ?: 0}")
            msgId
        } catch (e: Exception) {
            Log.e(TAG, "sendSms failed", e)
            throw e
        }
    }

    /**
     * Optional one-time cleanup for old split incoming messages.
     * Merges consecutive inbound rows from the same sender that have no systemId
     * and are less than 5 seconds apart. Runs in one transaction; returns the
     * number of rows removed.
     */
    suspend fun cleanupFragmentedIncoming(): Int = withContext(Dispatchers.IO) {
        try {
            val rows = db.messageDao().getNoSystemInbox()
            var merged = 0
            val affectedThreads = HashSet<Long>()
            db.withTransaction {
                val groups = ArrayList<MutableList<Message>>()
                for (m in rows) {
                    val prev = groups.lastOrNull()?.lastOrNull()
                    if (prev != null && prev.threadId == m.threadId && prev.address == m.address &&
                        m.date >= prev.date && m.date - prev.date < 5000L
                    ) {
                        groups.last().add(m)
                    } else {
                        groups.add(arrayListOf(m))
                    }
                }
                for (g in groups) {
                    if (g.size < 2) continue
                    val first = g.first()
                    val combined = g.joinToString("") { it.body }
                    db.messageDao().update(first.copy(body = combined))
                    for (dup in g.drop(1)) {
                        db.messageDao().deleteById(dup.id)
                        merged++
                    }
                    affectedThreads.add(first.threadId)
                }
                for (threadId in affectedThreads) {
                    val last = db.messageDao().getActiveForThread(threadId).maxByOrNull { it.date } ?: continue
                    val conv = db.conversationDao().getById(threadId) ?: continue
                    db.conversationDao().update(conv.copy(snippet = last.body, date = last.date))
                }
            }
            Log.d(TAG, "cleanupFragmentedIncoming merged=$merged")
            com.smsnova.messenger.perf.InAppLog.log("cleanupFragmentedIncoming merged=$merged")
            merged
        } catch (e: Exception) {
            com.smsnova.messenger.perf.InAppLog.log("cleanupFragmentedIncoming failed: ${e.message ?: e.toString()}")
            Log.e(TAG, "cleanupFragmentedIncoming failed", e)
            throw e
        }
    }

    suspend fun scheduleSms(address: String, body: String, timestamp: Long): Long = withContext(Dispatchers.IO) {
        try {
            val threadId = Telephony.Threads.getOrCreateThreadId(context, address)
            if (db.conversationDao().getById(threadId) == null) {
                val newConv = Conversation(threadId = threadId, address = address, recipientName = address, snippet = body, date = timestamp)
                db.conversationDao().insert(newConv)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, newConv)
            }
            val msg = Message(
                threadId = threadId,
                address = address,
                body = body,
                date = timestamp,
                type = Telephony.Sms.MESSAGE_TYPE_OUTBOX,
                status = 0,
                scheduledTimestamp = timestamp,
            )
            val msgId = db.messageDao().insert(msg)
            val delay = timestamp - System.currentTimeMillis()
            if (delay > 0) {
                val data = Data.Builder()
                    .putLong("messageId", msgId)
                    .putString("address", address)
                    .putString("body", body)
                    .build()
                val request = OneTimeWorkRequestBuilder<ScheduledSmsWorker>()
                    .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                    .setInputData(data)
                    .build()
                WorkManager.getInstance(context).enqueue(request)
            }
            Log.d(TAG, "scheduleSms ok")
            msgId
        } catch (e: Exception) {
            Log.e(TAG, "scheduleSms failed", e)
            throw e
        }
    }

    private fun safetySnapshot(context: Context) {
        try {
            val dbFile = context.getDatabasePath("smsnova.db")
            val dir = java.io.File(context.filesDir, "snapshots")
            if (!dir.exists()) dir.mkdirs()
            val dest = java.io.File(dir, "snapshot_${System.currentTimeMillis()}.db")
            dbFile.copyTo(dest, overwrite = true)
            // keep last 3
            val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()
            files.drop(3).forEach { it.delete() }
            Log.d(TAG, "safetySnapshot created ${dest.name}")
        } catch (e: Exception) {
            Log.e(TAG, "safetySnapshot failed", e)
        }
    }

    private data class SmsRow(
        val systemId: Long,
        val address: String,
        val body: String,
        val date: Long,
        val type: Int,
        val read: Boolean,
    )

    suspend fun sendMms(addresses: List<String>, mediaUri: android.net.Uri, text: String? = null, simSlot: Int = -1): Long = withContext(Dispatchers.IO) {
        try {
            val compressed = compressImage(context, mediaUri)
            val settings = com.klinker.android.send_message.Settings()
            settings.setUseSystemSending(true)
            if (simSlot >= 0) settings.setSubscriptionId(simSlot)
            val transaction = com.klinker.android.send_message.Transaction(context, settings)
            val message = com.klinker.android.send_message.Message(text ?: "", addresses.toTypedArray())
            if (compressed != null) message.setMedia(compressed, "image/jpeg")
            transaction.sendNewMessage(message, com.klinker.android.send_message.Transaction.NO_THREAD_ID)

            val address = addresses.firstOrNull() ?: ""
            val threadId = if (address.isNotBlank()) Telephony.Threads.getOrCreateThreadId(context, address) else 0L
            if (threadId > 0 && db.conversationDao().getById(threadId) == null) {
                val newConv = Conversation(threadId = threadId, address = address, recipientName = address, snippet = text ?: "[MMS]", date = System.currentTimeMillis())
                db.conversationDao().insert(newConv)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, newConv)
            }
            val msg = Message(
                threadId = threadId,
                address = address,
                body = text ?: "[MMS]",
                date = System.currentTimeMillis(),
                type = Telephony.Sms.MESSAGE_TYPE_SENT,
                status = 1,
                simSlotId = simSlot,
                simSubscriptionId = simSlot,
            )
            val msgId = db.messageDao().insert(msg)
            Log.d(TAG, "sendMms ok")
            msgId
        } catch (e: Exception) {
            Log.e(TAG, "sendMms failed", e)
            throw e
        }
    }

    suspend fun downloadMms(locationUrl: String, subscriptionId: Int = -1): Boolean = withContext(Dispatchers.IO) {
        // MMS download requires a dedicated MMS network request + MmsManager; not fully wired yet.
        Log.d(TAG, "downloadMms requested url=$locationUrl sub=$subscriptionId (not implemented)")
        false
    }

    private fun compressImage(context: Context, uri: android.net.Uri): ByteArray? {
        return try {
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
            var scale = 1
            val maxDim = 1600
            while (bounds.outWidth / scale > maxDim || bounds.outHeight / scale > maxDim) scale *= 2
            val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = scale }
            val bmp = context.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) } ?: return null
            var quality = 90
            val baos = java.io.ByteArrayOutputStream()
            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, baos)
            while (baos.size() > 1_000_000 && quality > 30) {
                baos.reset()
                quality -= 10
                bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, baos)
            }
            baos.toByteArray()
        } catch (e: Exception) {
            Log.e(TAG, "compressImage failed", e)
            null
        }
    }

}
