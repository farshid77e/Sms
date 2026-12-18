package com.smsnova.messenger


import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log

class MmsReceiver : BroadcastReceiver() {
    companion object { const val TAG = "SMSNova" }

    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "MmsReceiver onReceive action=${intent.action}")
        if (intent.action == Telephony.Mms.Intents.CONTENT_CHANGED_ACTION ||
            intent.action == "android.provider.Telephony.MMS_RECEIVED"
        ) {
            Log.d(TAG, "MMS received")
        }
    }
}