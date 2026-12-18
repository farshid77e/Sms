package com.smsnova.messenger.ui.viewmodel

import com.smsnova.messenger.ui.designsystem.NovaText

import android.app.Application
import android.util.LruCache
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.smsnova.messenger.R
import com.smsnova.messenger.SMSNovaApp
import com.smsnova.messenger.data.db.Message
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.smsnova.messenger.data.repository.SmsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

class ChatViewModel(app: Application, val threadId: Long) : AndroidViewModel(app) {

    data class BubbleText(
        val tx: com.smsnova.messenger.bank.BankTx?,
        val bankSigned: Boolean,
        val body: AnnotatedString,
    )

    // Parsed bank info and formatted text per message id + digit mode.
    private val bubbleLru = LruCache<String, BubbleText>(256)
    private val bubbleState = mutableStateMapOf<String, BubbleText>()
    private val bubblePending = HashSet<String>()

    private fun bubbleKey(id: Long, digitMode: Int): String = id.toString() + ":" + digitMode

    fun cachedBubbleText(id: Long, digitMode: Int): BubbleText? {
        val key = bubbleKey(id, digitMode)
        return bubbleState[key] ?: bubbleLru.get(key)
    }

    fun requestBubbleText(id: Long, body: String, digitMode: Int, linkColor: Color, bankNote: String?) {
        val key = bubbleKey(id, digitMode)
        if (bubbleState.containsKey(key)) return
        val cached = bubbleLru.get(key)
        if (cached != null) {
            bubbleState[key] = cached
            return
        }
        synchronized(bubblePending) { if (!bubblePending.add(key)) return }
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val tx = com.smsnova.messenger.bank.BankMessageParser.parse(body)
                val bankSigned = bankNote != null || tx != null ||
                    com.smsnova.messenger.util.BankingClassifier.isBanking("", body)
                val mode = if (bankSigned) com.smsnova.messenger.util.NovaDigits.Mode.LATIN
                else com.smsnova.messenger.util.NovaDigits.modeFromInt(digitMode)
                val formatted = com.smsnova.messenger.util.NovaText.format(
                    body,
                    linkColor,
                    digitMode = mode,
                    signedColors = true,
                    bankAmountRange = null,
                    bankAmountColor = null,
                )
                val parsed = BubbleText(tx, bankSigned, formatted)
                bubbleLru.put(key, parsed)
                withContext(Dispatchers.Main) {
                    bubbleState[key] = parsed
                    synchronized(bubblePending) { bubblePending.remove(key) }
                }
            } catch (e: Exception) {
                com.smsnova.messenger.perf.InAppLog.log("BUBBLE_TEXT failed id=" + id + ": " + (e.message ?: e.toString()))
                android.util.Log.e("SMSNova", "bubble text failed", e)
                synchronized(bubblePending) { bubblePending.remove(key) }
            }
        }
    }
    private val db = (app as SMSNovaApp).database
    private val repo = SmsRepository(app, db)
    val messages: Flow<PagingData<Message>> = Pager(
        config = PagingConfig(
            pageSize = 20,
            // Load a useful first history window; older pages continue through Paging.
            initialLoadSize = 60,
            prefetchDistance = 20,
            enablePlaceholders = false,
        ),
    ) {
        db.messageDao().pagingForThread(threadId)
    }.flow.cachedIn(viewModelScope)

    private val _prefetched = MutableStateFlow(repo.cachedPrefetch(threadId))
    val prefetched: StateFlow<List<Message>> = _prefetched

    private val _address = MutableStateFlow("")
    val address: StateFlow<String> = _address

    private val _name = MutableStateFlow("")
    val name: StateFlow<String> = _name

    private val _fontScale = MutableStateFlow(1.0f)
    val fontScale: StateFlow<Float> = _fontScale

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _prefetched.value = repo.prefetch(threadId)
        }
        viewModelScope.launch(Dispatchers.IO) {
            val conv = db.conversationDao().getById(threadId)
            conv?.let {
                _address.value = it.address
                val appCtx = getApplication<android.app.Application>()
                val resolved = it.recipientName?.takeIf { n -> n.isNotBlank() }
                    ?: com.smsnova.messenger.util.ContactsRepository.resolveName(appCtx, it.address)
                _name.value = resolved?.takeIf { n -> n.isNotBlank() } ?: it.address
                val fs = if (it.fontScale == 0f) com.smsnova.messenger.util.NovaSettingsHolder.current.fontScale else it.fontScale
                _fontScale.value = fs
            }
        }
    }

    fun setAddress(addr: String) { _address.value = addr }

    fun reloadContactInfo() {
        viewModelScope.launch(Dispatchers.IO) {
            val conv = db.conversationDao().getById(threadId) ?: return@launch
            _address.value = conv.address
            val appCtx = getApplication<android.app.Application>()
            val resolved = conv.recipientName?.takeIf { n -> n.isNotBlank() }
                ?: com.smsnova.messenger.util.ContactsRepository.resolveName(appCtx, conv.address)
            _name.value = resolved?.takeIf { n -> n.isNotBlank() } ?: conv.address
        }
    }

    fun insertVoiceMessage(audioUri: String, durationSec: Int = 0) {
        viewModelScope.launch(Dispatchers.IO) {
            if (_address.value.isNotBlank()) {
                val threadId = this@ChatViewModel.threadId
                val msg = com.smsnova.messenger.data.db.Message(
                    threadId = threadId,
                    address = _address.value,
                    body = getApplication<Application>().getString(R.string.voice_message),
                    date = System.currentTimeMillis(),
                    type = 2,
                    audioUri = audioUri,
                    audioDurationSec = durationSec,
                )
                db.messageDao().insert(msg)
            }
        }
    }

    fun send(body: String, simSlot: Int = -1, replyToMessageId: Long? = null, replyToText: String? = null, replyToSender: String? = null) {
        viewModelScope.launch {
            if (body.isNotBlank() && _address.value.isNotBlank()) {
                try {
                    repo.sendSms(_address.value, body, simSlot, replyToMessageId, replyToText, replyToSender)
                    android.util.Log.d("SMSNova", "send ok")
                } catch (e: Exception) {
                    android.util.Log.e("SMSNova", "send failed", e)
                }
            }
        }
    }

    data class SimInfo(val subscriptionId: Int, val slotIndex: Int, val carrier: String)

    fun availableSims(): List<SimInfo> {
        val sims = mutableListOf<SimInfo>()
        try {
            com.smsnova.messenger.util.SimUtils.activeSims(getApplication()).forEach { info ->
                sims.add(SimInfo(info.subscriptionId, info.simSlotIndex, info.carrierName?.toString() ?: "SIM ${info.simSlotIndex + 1}"))
            }
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "availableSims failed", e)
        }
        if (sims.isEmpty()) sims.add(SimInfo(-1, -1, "Auto"))
        return sims
    }

    fun sendMms(uri: android.net.Uri, text: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val app = getApplication<android.app.Application>()
                val repo = com.smsnova.messenger.data.repository.SmsRepository(app, app.let { (it as? com.smsnova.messenger.SMSNovaApp)?.database ?: return@launch })
                repo.sendMms(listOf(_address.value), uri, text, -1)
                android.util.Log.d("SMSNova", "mms send ok")
            } catch (e: Exception) {
                android.util.Log.e("SMSNova", "mms send failed", e)
            }
        }
    }

    fun markRead() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                db.messageDao().markRead(threadId)
                val c = db.conversationDao().getById(threadId)
                c?.let { db.conversationDao().update(it.copy(unreadCount = 0)) }
                try {
                    val values = android.content.ContentValues().apply { put(android.provider.Telephony.Sms.READ, 1); put(android.provider.Telephony.Sms.SEEN, 1) }
                    getApplication<android.app.Application>().contentResolver.update(
                        android.provider.Telephony.Sms.CONTENT_URI,
                        values,
                        "thread_id = ? AND read = 0",
                        arrayOf(threadId.toString()),
                    )
                } catch (e: Exception) {
                    android.util.Log.e("SMSNova", "markRead system update failed", e)
                }
            } catch (e: Exception) {
                android.util.Log.e("SMSNova", "markRead failed", e)
            }
        }
    }

    fun scheduleMessage(body: String, timestamp: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (body.isNotBlank() && _address.value.isNotBlank()) {
                    val msg = com.smsnova.messenger.data.db.Message(
                        threadId = threadId,
                        address = _address.value,
                        body = body,
                        date = timestamp,
                        type = 2,
                        scheduledTimestamp = timestamp,
                        status = 0,
                    )
                    val id = db.messageDao().insert(msg)
                    val delay = (timestamp - System.currentTimeMillis()).coerceAtLeast(0L)
                    val data = workDataOf("messageId" to id, "address" to _address.value, "body" to body)
                    val request = OneTimeWorkRequestBuilder<com.smsnova.messenger.worker.ScheduledSmsWorker>()
                        .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                        .setInputData(data)
                        .addTag("scheduled_${id}")
                        .build()
                    WorkManager.getInstance(getApplication()).enqueueUniqueWork("scheduled_msg_${id}", androidx.work.ExistingWorkPolicy.REPLACE, request)
                    // AlarmManager
                    try {
                        val am = getApplication<android.app.Application>().getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
                        val intent = android.content.Intent(getApplication(), com.smsnova.messenger.worker.ScheduledSmsWorker::class.java)
                        val pi = android.app.PendingIntent.getBroadcast(getApplication(), id.toInt(), intent, android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
                        am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, timestamp, pi)
                    } catch (e: Exception) { android.util.Log.e("SMSNova", "alarm failed", e) }
                }
            } catch (e: Exception) {
                android.util.Log.e("SMSNova", "scheduleMessage failed", e)
            }
        }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                val updated = c.copy(fontScale = scale)
                db.conversationDao().update(updated)
                _fontScale.value = scale
            } catch (e: Exception) {
                android.util.Log.e("SMSNova", "setFontScale failed", e)
            }
        }
    }

    fun deleteMessage(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                db.messageDao().trash(id, System.currentTimeMillis())
                android.util.Log.d("SMSNova", "deleteMessage trashed id=$id thread=$threadId")
                // Recompute conversation snippet/date/count.
                val remaining = db.messageDao().getActiveForThread(threadId)
                val latest = remaining.maxByOrNull { it.date }
                val c = db.conversationDao().getById(threadId)
                if (c != null) {
                    val updated = c.copy(
                        snippet = latest?.body,
                        date = latest?.date ?: c.date,
                    )
                    db.conversationDao().update(updated)
                    com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
                }
                // If default SMS app, remove from Telephony provider (or keep in trash).
                try {
                    val app = getApplication<android.app.Application>()
                    if (android.provider.Telephony.Sms.getDefaultSmsPackage(app) == app.packageName) {
                        app.contentResolver.delete(
                            android.provider.Telephony.Sms.CONTENT_URI,
                            "_id = ?",
                            arrayOf(id.toString()),
                        )
                    }
                } catch (e: Exception) {
                    android.util.Log.e("SMSNova", "deleteMessage provider delete failed", e)
                }
            } catch (e: Exception) {
                android.util.Log.e("SMSNova", "deleteMessage failed", e)
            }
        }
    }

    fun deleteConversation() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                val updated = c.copy(trashedAt = System.currentTimeMillis())
                db.conversationDao().update(updated)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
                try { com.smsnova.messenger.util.NotificationHelper.removeThreadChannel(getApplication(), threadId) } catch (e: Exception) { android.util.Log.e("SMSNova", "remove channel failed", e) }
            } catch (e: Exception) {
                android.util.Log.e("SMSNova", "deleteConversation failed", e)
            }
        }
    }

    fun archiveConversation() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                val updated = c.copy(isArchived = true)
                db.conversationDao().update(updated)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
            } catch (e: Exception) { android.util.Log.e("SMSNova", "archiveConversation failed", e) }
        }
    }

    fun togglePinConversation() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                val updated = c.copy(isPinned = !c.isPinned)
                db.conversationDao().update(updated)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
            } catch (e: Exception) { android.util.Log.e("SMSNova", "togglePinConversation failed", e) }
        }
    }

    fun toggleMuteConversation() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                val updated = c.copy(isMuted = !c.isMuted)
                db.conversationDao().update(updated)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
            } catch (e: Exception) { android.util.Log.e("SMSNova", "toggleMuteConversation failed", e) }
        }
    }

    fun markSpamConversation() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                val updated = c.copy(isSpam = true, spamSource = "manual_mark")
                db.conversationDao().update(updated)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
                com.smsnova.messenger.data.db.SpamEventLogger.recordManualAction(db, threadId, "manual_mark", true)
            } catch (e: Exception) { android.util.Log.e("SMSNova", "markSpamConversation failed", e) }
        }
    }

    fun togglePinMessage(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val msg = db.messageDao().getById(id) ?: return@launch
                db.messageDao().update(msg.copy(isPinned = !msg.isPinned))
            } catch (e: Exception) {
                android.util.Log.e("SMSNova", "togglePinMessage failed", e)
            }
        }
    }

    fun blockAddress() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val addr = _address.value
                if (addr.isNotBlank()) {
                    db.spamNumberDao().insert(com.smsnova.messenger.data.db.SpamNumber(number = addr, addedAt = System.currentTimeMillis()))
                    val c = db.conversationDao().getById(threadId)
                    if (c != null) {
                        db.conversationDao().update(c.copy(isSpam = true, spamSource = "blocked_number"))
                        com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, c.copy(isSpam = true, spamSource = "blocked_number"))
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("SMSNova", "blockAddress failed", e)
            }
        }
    }

    fun toggleHiddenConversation() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                val updated = c.copy(isHidden = !c.isHidden)
                db.conversationDao().update(updated)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
            } catch (e: Exception) { android.util.Log.e("SMSNova", "toggleHiddenConversation failed", e) }
        }
    }

    fun markUnreadConversation() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                val updated = c.copy(unreadCount = if (c.unreadCount == 0) 1 else c.unreadCount)
                db.conversationDao().update(updated)
            } catch (e: Exception) { android.util.Log.e("SMSNova", "markUnreadConversation failed", e) }
        }
    }

    fun toggleReaction(messageId: Long, emoji: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val msg = db.messageDao().getById(messageId) ?: return@launch
            val current = msg.reactions
            val newReactions = if (current.contains(emoji)) current.replace(emoji, "") else current + emoji
            db.messageDao().update(msg.copy(reactions = newReactions))
            if (current.contains(emoji)) {
                // remove reaction row
            } else {
                db.reactionDao().insert(com.smsnova.messenger.data.db.Reaction(messageId = messageId, emoji = emoji, timestamp = System.currentTimeMillis()))
            }
        }
    }

    class Factory(private val app: Application, private val threadId: Long) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ChatViewModel(app, threadId) as T
    }
}