package com.smsnova.messenger.util


import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject

/** A user-made inbox tab. An empty keyword matches every conversation. */
data class CustomTab(val id: String, val name: String, val keyword: String)

object NovaTabs {
    private const val TAG = "SMSNova"

    val tabs = mutableStateListOf<CustomTab>()

    fun load(context: Context) {
        tabs.clear()
        val raw = AppSettings.prefs(context).getString(AppSettings.KEY_CUSTOM_TABS, null) ?: return
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                tabs.add(
                    CustomTab(
                        id = o.optString("id", i.toString()),
                        name = o.optString("name"),
                        keyword = o.optString("keyword"),
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "load tabs failed", e)
        }
    }

    fun add(context: Context, name: String, keyword: String) {
        if (name.isBlank()) return
        tabs.add(CustomTab(System.currentTimeMillis().toString(), name.trim(), keyword.trim()))
        save(context)
    }

    fun remove(context: Context, id: String) {
        tabs.removeAll { it.id == id }
        save(context)
    }

    fun save(context: Context) {
        val array = JSONArray()
        tabs.forEach { tab ->
            array.put(
                JSONObject()
                    .put("id", tab.id)
                    .put("name", tab.name)
                    .put("keyword", tab.keyword)
            )
        }
        AppSettings.prefs(context).edit()
            .putString(AppSettings.KEY_CUSTOM_TABS, array.toString())
            .apply()
    }
}
