package com.smsnova.messenger.util


import android.content.Context
import org.json.JSONObject

/** Per-conversation avatar color override, stored in prefs (avoids DB migration). */
object AvatarColors {
    private const val KEY = "avatar_colors"

    // Parsing the JSON for every row on every redraw was slow; keep it in memory.
    private var cachedRaw: String? = null
    private var cachedJson: JSONObject? = null

    private fun json(context: Context): JSONObject {
        val raw = AppSettings.prefs(context).getString(KEY, null)
        synchronized(this) {
            if (raw == cachedRaw && cachedJson != null) return cachedJson!!
            val parsed = try { if (raw != null) JSONObject(raw) else JSONObject() } catch (e: Exception) { JSONObject() }
            cachedRaw = raw
            cachedJson = parsed
            return parsed
        }
    }

    fun get(context: Context, threadId: Long): Int? {
        return try {
            val o = json(context)
            if (o.has(threadId.toString())) o.getInt(threadId.toString()) else null
        } catch (e: Exception) { null }
    }

    fun set(context: Context, threadId: Long, index: Int?) {
        val prefs = AppSettings.prefs(context)
        val o = try { JSONObject(json(context).toString()) } catch (e: Exception) { JSONObject() }
        if (index == null) o.remove(threadId.toString()) else o.put(threadId.toString(), index)
        val encoded = o.toString()
        synchronized(this) {
            cachedRaw = encoded
            cachedJson = o
        }
        prefs.edit().putString(KEY, encoded).apply()
    }
}