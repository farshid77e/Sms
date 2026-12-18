package com.smsnova.messenger.widget


import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Column
import androidx.glance.layout.padding
import androidx.glance.layout.Row
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import com.smsnova.messenger.SMSNovaApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class SmsNovaWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as SMSNovaApp
        val convs = runBlocking { app.database.conversationDao().getAll().first().take(3) }
        provideContent {
            Column(modifier = GlanceModifier.padding(12.dp)) {
                Text("SMS Nova")
                convs.forEach { c ->
                    Row(modifier = GlanceModifier.padding(vertical = 4.dp)) {
                        Text(c.recipientName ?: c.address)
                    }
                }
                if (convs.isEmpty()) {
                    Text("No conversations")
                }
            }
        }
    }
}

class SmsNovaWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SmsNovaWidget()
}