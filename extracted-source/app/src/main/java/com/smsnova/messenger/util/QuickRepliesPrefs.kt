package com.smsnova.messenger.util

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object QuickRepliesPrefs {
    private const val KEY = "quick_replies_list"

    data class Item(val title: String, val content: String)

    fun load(context: Context): MutableList<Item> {
        val raw = AppSettings.prefs(context).getString(KEY, null) ?: return mutableListOf()
        val list = mutableListOf<Item>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(Item(o.optString("title"), o.optString("content")))
            }
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "quick replies load failed", e)
        }
        return list
    }

    fun save(context: Context, items: List<Item>) {
        val arr = JSONArray()
        items.forEach { item ->
            val o = JSONObject()
            o.put("title", item.title)
            o.put("content", item.content)
            arr.put(o)
        }
        AppSettings.prefs(context).edit().putString(KEY, arr.toString()).apply()
    }
}