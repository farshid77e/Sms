package com.smsnova.messenger.ui.viewmodel

import com.smsnova.messenger.ui.designsystem.NovaText

import android.app.Application
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Telephony
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.smsnova.messenger.SMSNovaApp
import com.smsnova.messenger.data.db.Conversation
import com.smsnova.messenger.data.repository.SmsRepository
import com.smsnova.messenger.util.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.AnnotatedString
import android.util.LruCache
import com.smsnova.messenger.util.NovaDigits
import com.smsnova.messenger.util.NovaText as NovaTextUtils
import com.smsnova.messenger.bank.BankMessageParser
import com.smsnova.messenger.util.BankingClassifier

class ConversationListViewModel(app: Application) : AndroidViewModel(app) {
    companion object { const val TAG = "SMSNova" }

    private val db = (app as SMSNovaApp).database
    private val repo = SmsRepository(app, db)

    val conversations = db.conversationDao().getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashed = db.conversationDao().getTrashed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hidden = db.conversationDao().getHidden()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val archived = db.conversationDao().getArchived()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    data class DebugInfo(
        val isDefaultSms: Boolean = false,
        val hasSmsPermission: Boolean = false,
        val rowsRead: Int = 0,
        val conversationsInRoom: Int = 0,
        val lastError: String? = null,
        val syncing: Boolean = false,
    )

    private val _debug = MutableStateFlow(DebugInfo())
    val debug: StateFlow<DebugInfo> = _debug.asStateFlow()

    private var smsObserver: ContentObserver? = null
    private var observerDebounce: Job? = null
    private var lastObservedChange = 0L
    private val prefetching = java.util.concurrent.ConcurrentHashMap.newKeySet<Long>()

    private val snippetCache = LruCache<String, AnnotatedString>(256)
    private val _snippets = MutableStateFlow<Map<Long, AnnotatedString>>(emptyMap())
    val snippets: StateFlow<Map<Long, AnnotatedString>> = _snippets.asStateFlow()

    init {
        refreshDebugFlags()
        registerSmsObserver()
    }

    /**
     * The system SMS store can emit many changes for one incoming message.
     * Coalesce them, then run the incremental sync off the main thread.
     */
    private fun registerSmsObserver() {
        val app = getApplication<Application>()
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                val now = SystemClock.uptimeMillis()
                if (now - lastObservedChange < 500L) return
                lastObservedChange = now
                observerDebounce?.cancel()
                if (com.smsnova.messenger.perf.GestureState.dragging) {
                    com.smsnova.messenger.perf.GestureState.deferWhileDragging { sync() }
                } else {
                    observerDebounce = viewModelScope.launch {
                        delay(550L)
                        sync()
                    }
                }
            }
        }
        smsObserver = observer
        try {
            app.contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, observer)
        } catch (e: Exception) {
            Log.e(TAG, "register SMS observer failed", e)
        }
    }

    /** Prefetch a chat page when the user presses a row, before navigation. */
    fun prefetch(threadId: Long) {
        if (!prefetching.add(threadId)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repo.prefetch(threadId)
            } catch (e: Exception) {
                Log.e(TAG, "prefetch failed", e)
            } finally {
                prefetching.remove(threadId)
            }
        }
    }

    fun snippetKey(threadId: Long, snippet: String?, digitMode: Int): String =
        "$threadId|${snippet?.hashCode() ?: 0}|$digitMode"

    fun preparedSnippet(threadId: Long, snippet: String?, digitMode: Int): AnnotatedString? {
        return snippetCache.get(snippetKey(threadId, snippet, digitMode))
    }

    fun ensureSnippet(threadId: Long, address: String?, snippet: String?, digitMode: Int) {
        if (snippet.isNullOrBlank()) return
        val key = snippetKey(threadId, snippet, digitMode)
        if (snippetCache.get(key) != null) return
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val tx = BankMessageParser.parse(snippet)
                val isBank = tx != null || BankingClassifier.isBanking(address ?: "", snippet)
                val mode = if (isBank) NovaDigits.Mode.LATIN else NovaDigits.modeFromInt(digitMode)
                val formatted = NovaTextUtils.format(
                    snippet,
                    digitMode = mode,
                    signedColors = false,
                    bankAmountRange = null,
                    bankAmountColor = null,
                )
                snippetCache.put(key, formatted)
                _snippets.value = _snippets.value + (threadId to formatted)
            } catch (e: Exception) {
                com.smsnova.messenger.perf.InAppLog.log("ensureSnippet failed: " + (e.message ?: e.toString()))
                Log.e(TAG, "ensureSnippet failed", e)
            }
        }
    }

    override fun onCleared() {
        observerDebounce?.cancel()
        smsObserver?.let { observer ->
            try {
                getApplication<Application>().contentResolver.unregisterContentObserver(observer)
            } catch (e: Exception) {
                Log.e(TAG, "unregister SMS observer failed", e)
            }
        }
        smsObserver = null
        super.onCleared()
    }

    private fun refreshDebugFlags() {
        val app = getApplication<Application>()
        val isDefault = Telephony.Sms.getDefaultSmsPackage(app) == app.packageName
        val hasPerm = app.checkSelfPermission(android.Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
        _debug.value = _debug.value.copy(isDefaultSms = isDefault, hasSmsPermission = hasPerm)
    }

    /** Only one sync can run at a time; extra calls are ignored. */
    private var syncJob: kotlinx.coroutines.Job? = null

    fun sync() {
        if (syncJob?.isActive == true) return
        syncJob = viewModelScope.launch(Dispatchers.IO) {
            _debug.value = _debug.value.copy(syncing = true)
            try {
                Log.d(TAG, "ConversationListViewModel.sync start")
                com.smsnova.messenger.util.DebugLog.d(TAG, "sync start")
                val r = repo.syncFromSystem()
                val count = db.conversationDao().count()
                val app = getApplication<Application>()
                val isDefault = Telephony.Sms.getDefaultSmsPackage(app) == app.packageName
                val hasPerm = app.checkSelfPermission(android.Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
                _debug.value = DebugInfo(
                    isDefaultSms = isDefault,
                    hasSmsPermission = hasPerm,
                    rowsRead = r.rowsRead,
                    conversationsInRoom = count,
                    lastError = r.error,
                    syncing = false,
                )
                AppSettings.prefs(app).edit().putLong(AppSettings.KEY_LAST_SYNC, System.currentTimeMillis()).apply()
                Log.d(TAG, "sync done rows=${r.rowsRead} conv=$count err=${r.error}")
                com.smsnova.messenger.util.DebugLog.d(TAG, "sync done rows=${r.rowsRead} conv=$count err=${r.error}")
            } catch (e: Exception) {
                Log.e(TAG, "sync failed", e)
                _debug.value = _debug.value.copy(lastError = e.message, syncing = false)
            }
        }
    }

    /** Syncs on start only when the last sync is older than two minutes. */
    fun refresh() {
        if (syncJob?.isActive == true) return
        val app = getApplication<Application>()
        val last = AppSettings.prefs(app).getLong(AppSettings.KEY_LAST_SYNC, 0L)
        if (System.currentTimeMillis() - last < 120_000L) return
        sync()
    }

    fun syncNow() = sync()

    fun togglePin(threadId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                val updated = c.copy(isPinned = !c.isPinned)
                db.conversationDao().update(updated)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
            } catch (e: Exception) {
                Log.e(TAG, "togglePin failed", e)
                _debug.value = _debug.value.copy(lastError = e.message)
            }
        }
    }

    fun toggleMute(threadId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                val updated = c.copy(isMuted = !c.isMuted)
                db.conversationDao().update(updated)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
            } catch (e: Exception) {
                Log.e(TAG, "toggleMute failed", e)
                _debug.value = _debug.value.copy(lastError = e.message)
            }
        }
    }

    fun archive(threadId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                val updated = c.copy(isArchived = true)
                db.conversationDao().update(updated)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
            } catch (e: Exception) {
                Log.e(TAG, "archive failed", e)
                _debug.value = _debug.value.copy(lastError = e.message)
            }
        }
    }

    fun unarchive(threadId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                val updated = c.copy(isArchived = false)
                db.conversationDao().update(updated)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
            } catch (e: Exception) {
                Log.e(TAG, "unarchive failed", e)
                _debug.value = _debug.value.copy(lastError = e.message)
            }
        }
    }

    fun delete(threadId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                val updated = c.copy(trashedAt = System.currentTimeMillis())
                db.conversationDao().update(updated)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
            } catch (e: Exception) {
                Log.e(TAG, "delete failed", e)
                _debug.value = _debug.value.copy(lastError = e.message)
            }
        }
    }

    fun restore(threadId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                val updated = c.copy(trashedAt = null)
                db.conversationDao().update(updated)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
            } catch (e: Exception) {
                Log.e(TAG, "restore failed", e)
                _debug.value = _debug.value.copy(lastError = e.message)
            }
        }
    }

    fun markRead(threadId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                db.messageDao().markRead(threadId)
                val c = db.conversationDao().getById(threadId) ?: return@launch
                db.conversationDao().update(c.copy(unreadCount = 0))
                // Keep the system SMS store in sync so a later sync does not
                // resurrect the thread as unread.
                try {
                    val values = android.content.ContentValues().apply { put(android.provider.Telephony.Sms.READ, 1) }
                    getApplication<Application>().contentResolver.update(
                        android.provider.Telephony.Sms.CONTENT_URI,
                        values,
                        "thread_id = ?",
                        arrayOf(threadId.toString()),
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "markRead system update failed", e)
                }
            } catch (e: Exception) {
                Log.e(TAG, "markRead failed", e)
            }
        }
    }

    fun markUnread(threadId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                db.conversationDao().update(c.copy(unreadCount = if (c.unreadCount == 0) 1 else c.unreadCount))
            } catch (e: Exception) {
                Log.e(TAG, "markUnread failed", e)
            }
        }
    }

    fun markSpam(threadId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                val updated = c.copy(isSpam = true, spamSource = "manual_mark")
                db.conversationDao().update(updated)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
                com.smsnova.messenger.data.db.SpamEventLogger.recordManualAction(db, threadId, "manual_mark", true)
            } catch (e: Exception) {
                Log.e(TAG, "markSpam failed", e)
            }
        }
    }

    fun toggleHidden(threadId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val c = db.conversationDao().getById(threadId) ?: return@launch
                val updated = c.copy(isHidden = !c.isHidden)
                db.conversationDao().update(updated)
                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
            } catch (e: Exception) {
                Log.e(TAG, "toggleHidden failed", e)
                _debug.value = _debug.value.copy(lastError = e.message)
            }
        }
    }

    fun archiveThreads(threadIds: List<Long>) {
        viewModelScope.launch(Dispatchers.IO) {
            for (id in threadIds) {
                try {
                    val c = db.conversationDao().getById(id) ?: continue
                    val updated = c.copy(isArchived = true)
                    db.conversationDao().update(updated)
                    com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
                } catch (e: Exception) {
                    Log.e(TAG, "archiveThreads failed", e)
                }
            }
        }
    }

    fun unarchiveThreads(threadIds: List<Long>) {
        viewModelScope.launch(Dispatchers.IO) {
            for (id in threadIds) {
                try {
                    val c = db.conversationDao().getById(id) ?: continue
                    val updated = c.copy(isArchived = false)
                    db.conversationDao().update(updated)
                    com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
                } catch (e: Exception) {
                    Log.e(TAG, "unarchiveThreads failed", e)
                }
            }
        }
    }

    fun deleteThreads(threadIds: List<Long>) {
        viewModelScope.launch(Dispatchers.IO) {
            for (id in threadIds) {
                try {
                    val c = db.conversationDao().getById(id) ?: continue
                    val updated = c.copy(trashedAt = System.currentTimeMillis())
                    db.conversationDao().update(updated)
                    com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
                } catch (e: Exception) {
                    Log.e(TAG, "deleteThreads failed", e)
                }
            }
        }
    }

    fun restoreThreads(threadIds: List<Long>) {
        viewModelScope.launch(Dispatchers.IO) {
            for (id in threadIds) {
                try {
                    val c = db.conversationDao().getById(id) ?: continue
                    val updated = c.copy(trashedAt = null)
                    db.conversationDao().update(updated)
                    com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
                } catch (e: Exception) {
                    Log.e(TAG, "restoreThreads failed", e)
                }
            }
        }
    }

    fun markReadThreads(threadIds: List<Long>) {
        threadIds.forEach { markRead(it) }
    }

    fun markUnreadThreads(threadIds: List<Long>) {
        threadIds.forEach { markUnread(it) }
    }

    fun markSpamThreads(threadIds: List<Long>) {
        viewModelScope.launch(Dispatchers.IO) {
            for (id in threadIds) {
                try {
                    val c = db.conversationDao().getById(id) ?: continue
                    val updated = c.copy(isSpam = true, spamSource = "manual_mark")
                    db.conversationDao().update(updated)
                    com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
                    com.smsnova.messenger.data.db.SpamEventLogger.recordManualAction(db, id, "manual_mark", true)
                } catch (e: Exception) {
                    Log.e(TAG, "markSpamThreads failed", e)
                }
            }
        }
    }

    fun setPinnedThreads(threadIds: List<Long>, pinned: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            for (id in threadIds) {
                try {
                    val c = db.conversationDao().getById(id) ?: continue
                    val updated = c.copy(isPinned = pinned)
                    db.conversationDao().update(updated)
                    com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
                } catch (e: Exception) {
                    Log.e(TAG, "setPinnedThreads failed", e)
                }
            }
        }
    }

    fun setMutedThreads(threadIds: List<Long>, muted: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            for (id in threadIds) {
                try {
                    val c = db.conversationDao().getById(id) ?: continue
                    val updated = c.copy(isMuted = muted)
                    db.conversationDao().update(updated)
                    com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
                } catch (e: Exception) {
                    Log.e(TAG, "setMutedThreads failed", e)
                }
            }
        }
    }

    fun setHiddenThreads(threadIds: List<Long>, hidden: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            for (id in threadIds) {
                try {
                    val c = db.conversationDao().getById(id) ?: continue
                    val updated = c.copy(isHidden = hidden)
                    db.conversationDao().update(updated)
                    com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
                } catch (e: Exception) {
                    Log.e(TAG, "setHiddenThreads failed", e)
                }
            }
        }
    }
}
