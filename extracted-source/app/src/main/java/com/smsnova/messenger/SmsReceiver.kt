package com.smsnova.messenger

import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.telephony.SmsManager
import android.telephony.SmsMessage
import android.util.Log
import androidx.room.Room
import androidx.room.withTransaction
import com.smsnova.messenger.data.db.AppDatabase
import com.smsnova.messenger.data.db.Message
import com.smsnova.messenger.perf.InAppLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** One raw SMS PDU part (a multipart SMS arrives as several of these). */
data class SmsPart(val address: String, val body: String, val timestampMillis: Long)

/** One full message built from all parts of the same sender. */
data class SmsGroup(val address: String, val body: String, val timestampMillis: Long)

object SmsPartGrouping {
    /**
     * Groups parts of one intent by originatingAddress, keeps array order inside
     * each group, joins bodies with no separator and takes the first timestamp.
     */
    fun group(parts: List<SmsPart>): List<SmsGroup> {
        val bySender = LinkedHashMap<String, MutableList<SmsPart>>()
        for (p in parts) bySender.getOrPut(p.address) { ArrayList() }.add(p)
        return bySender.map { (address, list) ->
            val first = list.first()
            val ts = if (first.timestampMillis != 0L) first.timestampMillis else System.currentTimeMillis()
            SmsGroup(
                address = address,
                body = list.joinToString("") { it.body },
                timestampMillis = ts,
            )
        }
    }

    fun partsFrom(messages: Array<out SmsMessage>): List<SmsPart> = messages.map { sms ->
        SmsPart(
            address = sms.originatingAddress ?: "",
            body = sms.displayMessageBody ?: sms.messageBody ?: "",
            timestampMillis = sms.timestampMillis,
        )
    }

    /**
     * Runs [onGroup] once per full message. The receiver stores one message and
     * posts one notification inside that single callback.
     */
    suspend fun process(parts: List<SmsPart>, onGroup: suspend (SmsGroup) -> Unit): List<SmsGroup> {
        val groups = group(parts)
        for (g in groups) onGroup(g)
        return groups
    }
}

class SmsReceiver : BroadcastReceiver() {
    companion object {
        const val TAG = "SMSNova"

        private fun insertInbox(
            context: Context,
            address: String,
            body: String,
            date: Long,
            subscriptionId: Int,
        ): Long? {
            return try {
                val subId = if (subscriptionId >= 0) subscriptionId else try {
                    SmsManager.getDefaultSmsSubscriptionId()
                } catch (e: Exception) {
                    InAppLog.log("SmsReceiver default subscription failed: ${e.message}")
                    Log.e(TAG, "default subscription failed", e)
                    -1
                }
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, address)
                    put(Telephony.Sms.BODY, body)
                    put(Telephony.Sms.DATE, date)
                    put(Telephony.Sms.DATE_SENT, date)
                    put(Telephony.Sms.READ, 0)
                    put(Telephony.Sms.SEEN, 0)
                    put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
                    put(Telephony.Sms.SUBSCRIPTION_ID, subId)
                }
                val uri = context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
                val id = uri?.lastPathSegment?.toLongOrNull()
                if (id == null) {
                    InAppLog.log("SmsReceiver inbox insert returned no id for $address")
                    Log.e(TAG, "inbox insert returned no id for $address")
                }
                id
            } catch (e: Exception) {
                InAppLog.log("SmsReceiver inbox insert failed: ${e.message ?: e.toString()}")
                Log.e(TAG, "inbox insert failed", e)
                null
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Telephony.Sms.Intents.SMS_RECEIVED_ACTION ||
            intent.action == Telephony.Sms.Intents.SMS_DELIVER_ACTION
        ) {
            val raw = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            val parts = SmsPartGrouping.partsFrom(raw ?: emptyArray())
            val subscriptionId = intent.getIntExtra("subscription", -1)
            Log.d(TAG, "SmsReceiver received ${parts.size} part(s)")
            val pendingResult = goAsync()
            val appContext = context.applicationContext
            val db = (appContext as? SMSNovaApp)?.database ?: Room.databaseBuilder(
                appContext,
                AppDatabase::class.java,
                "smsnova.db",
            ).addMigrations(com.smsnova.messenger.data.db.MIGRATION_4_5, com.smsnova.messenger.data.db.MIGRATION_5_6, com.smsnova.messenger.data.db.MIGRATION_6_7, com.smsnova.messenger.data.db.MIGRATION_7_8, com.smsnova.messenger.data.db.MIGRATION_8_9, com.smsnova.messenger.data.db.MIGRATION_9_10, com.smsnova.messenger.data.db.MIGRATION_10_11, com.smsnova.messenger.data.db.MIGRATION_11_12).build()

            // SMS_DELIVER reaches only the default SMS app. That app is responsible
            // for writing the message into Telephony.Sms.Inbox; SMS_RECEIVED is not
            // written here because the default app handles its own copy.
            val isDefaultSms = Telephony.Sms.getDefaultSmsPackage(appContext) == appContext.packageName
            val writeInbox = intent.action == Telephony.Sms.Intents.SMS_DELIVER_ACTION && isDefaultSms

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val spamFilter = com.smsnova.messenger.util.SpamFilter(db, appContext)
                    val spamRules = spamFilter.loadRules()
                    SmsPartGrouping.process(parts) { group ->
                        val address = group.address
                        val body = group.body
                        // Carrier (SMSC) timestamps can be days off; the device receive time keeps ordering correct.
                        val date = System.currentTimeMillis()
                        // One thread lookup and one full-text pass per group.
                        val threadId = Telephony.Threads.getOrCreateThreadId(appContext, address)
                        val existingConv = db.conversationDao().getById(threadId)
                        val contactName = com.smsnova.messenger.util.ContactsRepository.resolveName(appContext, address)
                        val displayName = contactName ?: address
                        val candidates = com.smsnova.messenger.util.OtpDetector.detect(body)
                        val code = candidates.firstOrNull { it.kind == com.smsnova.messenger.util.OtpDetector.Kind.OTP }?.code
                        InAppLog.log("OTP detect: candidates=${candidates.map { it.code + "/" + it.kind }} len=${body.length}")
                        val isBanking = com.smsnova.messenger.util.BankingClassifier.isBanking(address, body)
                        val knownContact = !contactName.isNullOrBlank() ||
                            (existingConv?.recipientName != null && existingConv.recipientName != address)
                        val protectedMessage = knownContact || isBanking ||
                            candidates.any { it.kind == com.smsnova.messenger.util.OtpDetector.Kind.OTP }
                        val spamDecision = spamFilter.evaluate(spamRules, address, body, protectedMessage)
                        val isManuallyRestored = existingConv?.spamSource == "manual_restore"
                        val isSpam = !isManuallyRestored && spamDecision.isSpam
                        val detectedSpamSource = when (spamDecision.reason) {
                            com.smsnova.messenger.util.SpamFilter.Reason.BLOCKED_NUMBER -> "blocked_number"
                            com.smsnova.messenger.util.SpamFilter.Reason.USER_KEYWORD -> "user_keyword"
                            com.smsnova.messenger.util.SpamFilter.Reason.MODEL -> "model"
                            com.smsnova.messenger.util.SpamFilter.Reason.BUILT_IN_KEYWORD -> "built_in"
                            com.smsnova.messenger.util.SpamFilter.Reason.WHITELIST -> "whitelist"
                            else -> null
                        }
                        val allowPopup = !isSpam && !(existingConv?.isHidden == true) && !(existingConv?.isLocked == true)
                        if (code != null && allowPopup) try {
                            if (android.provider.Settings.canDrawOverlays(appContext)) {
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    com.smsnova.messenger.util.OtpPopup.show(appContext, code, displayName, address = address, preview = body, threadId = threadId)
                                }
                            } else {
                                com.smsnova.messenger.util.OtpNotifier.show(appContext, code, displayName, address = address)
                            }
                        } catch (e: Exception) { InAppLog.log("OTP popup failed: ${e.message}") }
                        var systemId: Long? = null
                        if (writeInbox) {
                            systemId = insertInbox(appContext, address, body, date, subscriptionId)
                        }
                        val carrier = try { com.smsnova.messenger.util.SimUtils.carrierName(appContext, subscriptionId) } catch (_: Exception) { null }
                        // Storing the message is the critical step: it runs in one transaction and
                        // never depends on OTP popup, contacts or notification code succeeding.
                        try {
                            db.withTransaction {
                                val conv = db.conversationDao().getById(threadId)
                                if (conv == null) {
                                    db.conversationDao().insert(
                                        com.smsnova.messenger.data.db.Conversation(
                                            threadId = threadId,
                                            address = address,
                                            recipientName = displayName,
                                            snippet = body,
                                            date = date,
                                            unreadCount = 1,
                                            isSpam = isSpam,
                                            spamSource = if (isSpam) detectedSpamSource else null,
                                        )
                                    )
                                } else {
                                    val updatedName = if (!contactName.isNullOrBlank() && contactName != conv.recipientName) contactName else conv.recipientName
                                    db.conversationDao().update(
                                        conv.copy(
                                            recipientName = updatedName,
                                            snippet = body,
                                            date = date,
                                            unreadCount = conv.unreadCount + 1,
                                            isSpam = when {
                                                conv.spamSource == "manual_restore" -> false
                                                spamDecision.reason == com.smsnova.messenger.util.SpamFilter.Reason.WHITELIST ||
                                                    spamDecision.reason == com.smsnova.messenger.util.SpamFilter.Reason.PROTECTED_MESSAGE -> false
                                                else -> conv.isSpam || isSpam
                                            },
                                            spamSource = when {
                                                conv.spamSource == "manual_restore" -> "manual_restore"
                                                spamDecision.reason == com.smsnova.messenger.util.SpamFilter.Reason.WHITELIST -> "whitelist"
                                                isSpam -> detectedSpamSource
                                                else -> conv.spamSource
                                            },
                                        )
                                    )
                                }
                                val already = systemId?.let { db.messageDao().findBySystemId(0, it) }
                                val row = Message(
                                    id = already?.id ?: 0,
                                    systemId = systemId,
                                    threadId = threadId,
                                    address = address,
                                    body = body,
                                    date = date,
                                    type = Telephony.Sms.MESSAGE_TYPE_INBOX,
                                    bankNote = if (isBanking) "banking" else null,
                                    simSlotId = subscriptionId,
                                    simSubscriptionId = subscriptionId,
                                    simCarrier = carrier,
                                )
                                if (already != null) db.messageDao().update(row) else db.messageDao().insert(row)

                                val eventSource = when {
                                    isManuallyRestored -> "manual_restore"
                                    else -> when (spamDecision.reason) {
                                        com.smsnova.messenger.util.SpamFilter.Reason.BLOCKED_NUMBER -> "blocked_number"
                                        com.smsnova.messenger.util.SpamFilter.Reason.USER_KEYWORD -> "user_keyword"
                                        com.smsnova.messenger.util.SpamFilter.Reason.MODEL -> "model"
                                        com.smsnova.messenger.util.SpamFilter.Reason.BUILT_IN_KEYWORD -> "built_in"
                                        com.smsnova.messenger.util.SpamFilter.Reason.WHITELIST -> "whitelist"
                                        com.smsnova.messenger.util.SpamFilter.Reason.PROTECTED_MESSAGE -> "protected"
                                        com.smsnova.messenger.util.SpamFilter.Reason.CLEAN -> "clean"
                                    }
                                }
                                val eventKey = systemId?.let { "sms:$it" } ?: run {
                                    val rawKey = "$threadId|${group.timestampMillis}|$address|$body"
                                    val digest = java.security.MessageDigest.getInstance("SHA-256")
                                        .digest(rawKey.toByteArray(Charsets.UTF_8))
                                    "local:" + digest.joinToString("") { byte -> "%02x".format(byte) }
                                }
                                db.spamClassificationEventDao().insert(
                                    com.smsnova.messenger.data.db.SpamClassificationEvent(
                                        eventKey = eventKey,
                                        threadId = threadId,
                                        messageSystemId = systemId,
                                        source = eventSource,
                                        isSpam = isSpam,
                                        score = spamDecision.score,
                                        timestamp = date,
                                    )
                                )
                            }
                        } catch (e: Exception) {
                            InAppLog.log("SmsReceiver store failed: ${e.message ?: e.toString()}")
                            Log.e(TAG, "store failed", e)
                        }
                        // Exactly one notification per full message (skip if thread muted).
                        try {
                            if (!(existingConv?.isMuted == true)) {
                                com.smsnova.messenger.util.NotificationHelper.showIncoming(appContext, address, body, threadId, displayName)
                            }
                        } catch (e: Exception) {
                            InAppLog.log("SmsReceiver notify failed: ${e.message ?: e.toString()}")
                            Log.e(TAG, "notify failed", e)
                        }
                        Log.d(TAG, "SmsReceiver stored message from $address chars=${body.length} systemId=$systemId")
                    }
                    Log.d(TAG, "SmsReceiver processed OK")
                } catch (e: Exception) {
                    InAppLog.log("SmsReceiver failed: ${e.message ?: e.toString()}")
                    Log.e(TAG, "SmsReceiver failed", e)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
