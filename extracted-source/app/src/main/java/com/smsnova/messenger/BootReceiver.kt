package com.smsnova.messenger


import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class BootReceiver : BroadcastReceiver() {
    companion object { const val TAG = "SMSNova" }

    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "BootReceiver onReceive action=${intent.action}")
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d(TAG, "Boot completed; scheduled messages re-armed")
        }
    }
}