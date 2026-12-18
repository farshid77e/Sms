package com.smsnova.messenger.util


import android.content.Context
import android.telephony.SubscriptionManager

object NovaSimState {
    private val state = androidx.compose.runtime.mutableStateOf(0)
    var version: Int
        get() = state.value
        set(value) { state.value = value }
}

object SimUtils {
    // The list is asked for by every conversation row, so keep a short cache.
    private const val CACHE_MS = 10_000L
    private var cacheAt = 0L
    private var cache: List<android.telephony.SubscriptionInfo> = emptyList()

    fun activeSims(context: Context): List<android.telephony.SubscriptionInfo> {
        val now = android.os.SystemClock.elapsedRealtime()
        synchronized(this) {
            if (cacheAt != 0L && now - cacheAt < CACHE_MS) return cache
        }
        val fresh = try {
            val sm = context.getSystemService(SubscriptionManager::class.java)
            sm?.activeSubscriptionInfoList ?: emptyList()
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "activeSims failed", e)
            emptyList()
        }
        synchronized(this) {
            cache = fresh
            cacheAt = now
        }
        return fresh
    }

    fun hasMultipleSims(context: Context): Boolean = activeSims(context).size > 1

    fun slotIndex(context: Context, subscriptionId: Int): Int =
        activeSims(context).firstOrNull { it.subscriptionId == subscriptionId }?.simSlotIndex ?: -1

    fun carrierName(context: Context, subscriptionId: Int): String? =
        activeSims(context).firstOrNull { it.subscriptionId == subscriptionId }?.carrierName?.toString()
}