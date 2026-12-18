package com.smsnova.messenger.data.settings


import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class AppSettings(
    // Colors
    val dynamicColor: Boolean = false,
    val paletteIndex: Int = 0,
    val customAccent: Long = 0L,
    val darkMode: Int = 0, // 0 system, 1 dark, 2 light, 3 amoled, 4 scheduled
    val scheduledDarkStart: String = "22:00",
    val scheduledDarkEnd: String = "07:00",
    // Typography
    val fontFamily: Int = 0,
    val fontScale: Float = 1f,
    val lineHeight: Float = 1.3f,
    val bold: Boolean = false,
    val digitMode: Int = 0, // 0 Latin, 1 Persian, 2 keep
    val colorTransactionAmounts: Boolean = true,
    val tabSwipe: Boolean = true,
    // Bubbles
    val bubbleShape: Int = 0,
    val bubbleRadius: Int = 22,
    val bubbleTail: Boolean = true,
    val bubbleMaxWidth: Int = 80,
    val bubbleMinWidth: Int = 15,
    val bubbleDensity: Int = 1,
    val bubbleBorder: Boolean = true,
    val bubbleShadow: Boolean = false,
    val bubbleOpacity: Float = 1f,
    val bubbleGradient: Boolean = false,
    val sentBubbleColor: Long = 0L,
    val receivedBubbleColor: Long = 0L,
    val bubbleTextAuto: Boolean = true,
    val sentTextColor: Long = 0L,
    val receivedTextColor: Long = 0L,
    val linkColor: Long = 0L,
    val bubbleGrouping: Boolean = true,
    // Backgrounds
    val chatBgType: Int = 0,
    val chatBgColor: Long = 0L,
    val chatBgGradient: String = "",
    val chatBgPattern: Int = 0,
    val chatBgImageUri: String = "",
    val chatBgBlur: Int = 0,
    val chatBgDim: Int = 0,
    val chatBgParallax: Boolean = false,
    val listBgType: Int = 0,
    val listBgColor: Long = 0L,
    val listBgImageUri: String = "",
    // List style
    val listStyle: Int = 0,
    val avatarShape: Int = 0,
    val avatarSize: Int = 48,
    val snippetLines: Int = 2,
    val listRowBorder: Boolean = false,
    val showSimChip: Boolean = true,
    val timeStyle: Int = 0,
    // Interaction
    val doubleTapReact: String = "\u2764\uFE0F",
    val haptics: Int = 1,
    val tabsBottom: Boolean = true,
    val tabOrder: String = "all,unread,pinned,banking,otp",
    val tabVisibility: String = "all,banking,operator,personal,promo,pinned,unread",
    // Messaging
    val messageStatusStyle: Int = 0,
    val deliveryReports: Boolean = true,
    val longMessageMode: Int = 0,
    val defaultSim: Int = -1,
    val enterSends: Boolean = false,
    val draftAutoSave: Boolean = true,
    val linkPreview: Boolean = false,
    val autoCopyOtp: Boolean = false,
    // Sounds
    val notificationSound: String = "",
    val vibration: Int = 1,
    val ledColor: Long = 0L,
    val headsUp: Boolean = true,
    val previewMode: Int = 0,
    val defaultConversationMuted: Boolean = false,
    val sendSound: Boolean = true,
    val receiveSound: Boolean = true,
    val quietStart: String = "",
    val quietEnd: String = "",
    // App
    val appIcon: Int = 0,
    val language: String = "system",
    val appLook: Int = 0, // 0 Aurora Glass, 1 Clean Tonal, 2 Compact Pro
) {
    fun toJson(): String {
        val o = JSONObject()
        o.put("dynamicColor", dynamicColor)
        o.put("paletteIndex", paletteIndex)
        o.put("customAccent", customAccent)
        o.put("darkMode", darkMode)
        o.put("scheduledDarkStart", scheduledDarkStart)
        o.put("scheduledDarkEnd", scheduledDarkEnd)
        o.put("fontFamily", fontFamily)
        o.put("fontScale", fontScale.toDouble())
        o.put("lineHeight", lineHeight.toDouble())
        o.put("bold", bold)
        o.put("digitMode", digitMode)
        o.put("colorTransactionAmounts", colorTransactionAmounts)
        o.put("tabSwipe", tabSwipe)
        o.put("bubbleShape", bubbleShape)
        o.put("bubbleRadius", bubbleRadius)
        o.put("bubbleTail", bubbleTail)
        o.put("bubbleMaxWidth", bubbleMaxWidth)
        o.put("bubbleMinWidth", bubbleMinWidth)
        o.put("bubbleDensity", bubbleDensity)
        o.put("bubbleBorder", bubbleBorder)
        o.put("bubbleShadow", bubbleShadow)
        o.put("bubbleOpacity", bubbleOpacity.toDouble())
        o.put("bubbleGradient", bubbleGradient)
        o.put("sentBubbleColor", sentBubbleColor)
        o.put("receivedBubbleColor", receivedBubbleColor)
        o.put("bubbleTextAuto", bubbleTextAuto)
        o.put("sentTextColor", sentTextColor)
        o.put("receivedTextColor", receivedTextColor)
        o.put("linkColor", linkColor)
        o.put("bubbleGrouping", bubbleGrouping)
        o.put("chatBgType", chatBgType)
        o.put("chatBgColor", chatBgColor)
        o.put("chatBgGradient", chatBgGradient)
        o.put("chatBgPattern", chatBgPattern)
        o.put("chatBgImageUri", chatBgImageUri)
        o.put("chatBgBlur", chatBgBlur)
        o.put("chatBgDim", chatBgDim)
        o.put("chatBgParallax", chatBgParallax)
        o.put("listBgType", listBgType)
        o.put("listBgColor", listBgColor)
        o.put("listBgImageUri", listBgImageUri)
        o.put("listStyle", listStyle)
        o.put("avatarShape", avatarShape)
        o.put("avatarSize", avatarSize)
        o.put("snippetLines", snippetLines)
        o.put("listRowBorder", listRowBorder)
        o.put("showSimChip", showSimChip)
        o.put("timeStyle", timeStyle)
        o.put("doubleTapReact", doubleTapReact)
        o.put("haptics", haptics)
        o.put("tabsBottom", tabsBottom)
        o.put("tabOrder", tabOrder)
        o.put("tabVisibility", tabVisibility)
        o.put("messageStatusStyle", messageStatusStyle)
        o.put("deliveryReports", deliveryReports)
        o.put("longMessageMode", longMessageMode)
        o.put("defaultSim", defaultSim)
        o.put("enterSends", enterSends)
        o.put("draftAutoSave", draftAutoSave)
        o.put("linkPreview", linkPreview)
        o.put("autoCopyOtp", autoCopyOtp)
        o.put("notificationSound", notificationSound)
        o.put("vibration", vibration)
        o.put("ledColor", ledColor)
        o.put("headsUp", headsUp)
        o.put("previewMode", previewMode)
        o.put("defaultConversationMuted", defaultConversationMuted)
        o.put("sendSound", sendSound)
        o.put("receiveSound", receiveSound)
        o.put("quietStart", quietStart)
        o.put("quietEnd", quietEnd)
        o.put("appIcon", appIcon)
        o.put("language", language)
        o.put("appLook", appLook)
        return o.toString()
    }

    companion object {
        fun fromJson(s: String?): AppSettings {
            if (s.isNullOrBlank()) return AppSettings()
            return try {
                val o = JSONObject(s)
                AppSettings(
                    dynamicColor = o.optBoolean("dynamicColor", false),
                    paletteIndex = o.optInt("paletteIndex", 0).coerceIn(0, 6),
                    customAccent = o.optLong("customAccent", 0L),
                    darkMode = o.optInt("darkMode", 0),
                    scheduledDarkStart = o.optString("scheduledDarkStart", "22:00"),
                    scheduledDarkEnd = o.optString("scheduledDarkEnd", "07:00"),
                    fontFamily = o.optInt("fontFamily", 0),
                    fontScale = o.optDouble("fontScale", 1.0).toFloat(),
                    lineHeight = o.optDouble("lineHeight", 1.3).toFloat(),
                    bold = o.optBoolean("bold", false),
                    digitMode = if (o.has("persianDigits")) (if (o.optBoolean("persianDigits", false)) 1 else 0) else o.optInt("digitMode", 0),
                    colorTransactionAmounts = o.optBoolean("colorTransactionAmounts", true),
                    tabSwipe = o.optBoolean("tabSwipe", true),
                    bubbleShape = o.optInt("bubbleShape", 0),
                    bubbleRadius = o.optInt("bubbleRadius", 22),
                    bubbleTail = o.optBoolean("bubbleTail", true),
                    bubbleMaxWidth = o.optInt("bubbleMaxWidth", 80),
                    bubbleMinWidth = o.optInt("bubbleMinWidth", 15),
                    bubbleDensity = o.optInt("bubbleDensity", 1),
                    bubbleBorder = o.optBoolean("bubbleBorder", true),
                    bubbleShadow = o.optBoolean("bubbleShadow", false),
                    bubbleOpacity = o.optDouble("bubbleOpacity", 1.0).toFloat(),
                    bubbleGradient = o.optBoolean("bubbleGradient", false),
                    sentBubbleColor = o.optLong("sentBubbleColor", 0L),
                    receivedBubbleColor = o.optLong("receivedBubbleColor", 0L),
                    bubbleTextAuto = o.optBoolean("bubbleTextAuto", true),
                    sentTextColor = o.optLong("sentTextColor", 0L),
                    receivedTextColor = o.optLong("receivedTextColor", 0L),
                    linkColor = o.optLong("linkColor", 0L),
                    bubbleGrouping = o.optBoolean("bubbleGrouping", true),
                    chatBgType = o.optInt("chatBgType", 0),
                    chatBgColor = o.optLong("chatBgColor", 0L),
                    chatBgGradient = o.optString("chatBgGradient", ""),
                    chatBgPattern = o.optInt("chatBgPattern", 0),
                    chatBgImageUri = o.optString("chatBgImageUri", ""),
                    chatBgBlur = o.optInt("chatBgBlur", 0),
                    chatBgDim = o.optInt("chatBgDim", 0),
                    chatBgParallax = o.optBoolean("chatBgParallax", false),
                    listBgType = o.optInt("listBgType", 0),
                    listBgColor = o.optLong("listBgColor", 0L),
                    listBgImageUri = o.optString("listBgImageUri", ""),
                    listStyle = o.optInt("listStyle", 0),
                    avatarShape = o.optInt("avatarShape", 0),
                    avatarSize = o.optInt("avatarSize", 48),
                    snippetLines = o.optInt("snippetLines", 2),
                    listRowBorder = o.optBoolean("listRowBorder", false),
                    showSimChip = o.optBoolean("showSimChip", true),
                    timeStyle = o.optInt("timeStyle", 0),
                    doubleTapReact = o.optString("doubleTapReact", "\u2764\uFE0F"),
                    haptics = o.optInt("haptics", 1),
                    tabsBottom = o.optBoolean("tabsBottom", true),
                    tabOrder = o.optString("tabOrder", "all,unread,pinned,banking,otp"),
                    tabVisibility = o.optString("tabVisibility", "all,banking,operator,personal,promo,pinned,unread"),
                    messageStatusStyle = run { val m = o.optInt("messageStatusStyle", 0); if (m in 0..4) m else 0 },
                    deliveryReports = o.optBoolean("deliveryReports", true),
                    longMessageMode = o.optInt("longMessageMode", 0),
                    defaultSim = o.optInt("defaultSim", -1),
                    enterSends = o.optBoolean("enterSends", false),
                    draftAutoSave = o.optBoolean("draftAutoSave", true),
                    linkPreview = o.optBoolean("linkPreview", false),
                    autoCopyOtp = o.optBoolean("autoCopyOtp", false),
                    notificationSound = o.optString("notificationSound", ""),
                    vibration = o.optInt("vibration", 1),
                    ledColor = o.optLong("ledColor", 0L),
                    headsUp = o.optBoolean("headsUp", true),
                    previewMode = o.optInt("previewMode", 0),
                    defaultConversationMuted = o.optBoolean("defaultConversationMuted", false),
                    sendSound = o.optBoolean("sendSound", true),
                    receiveSound = o.optBoolean("receiveSound", true),
                    quietStart = o.optString("quietStart", ""),
                    quietEnd = o.optString("quietEnd", ""),
                    appIcon = o.optInt("appIcon", 0),
                    language = o.optString("language", "system"),
                    appLook = o.optInt("appLook", 0),
                )
            } catch (e: Exception) {
                AppSettings()
            }
        }
    }
}

