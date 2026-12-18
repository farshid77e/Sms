package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.ui.designsystem.NovaText

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.smsnova.messenger.R
import com.smsnova.messenger.SMSNovaApp
import com.smsnova.messenger.ui.designsystem.SettingsCard
import com.smsnova.messenger.ui.designsystem.NovaEmptyState
import com.smsnova.messenger.ui.designsystem.NovaTile
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import com.smsnova.messenger.util.NovaDate
import com.smsnova.messenger.util.NovaText
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduledScreen(navController: NavController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val db = (context.applicationContext as SMSNovaApp).database
    val scheduled by db.messageDao().getScheduled().collectAsState(initial = emptyList())
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            val am = context.getSystemService(android.app.AlarmManager::class.java)
            if (am != null && !am.canScheduleExactAlarms()) {
                try {
                    val i = android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    context.startActivity(i)
                } catch (e: Exception) { android.util.Log.e("SMSNova", "exact alarm intent failed", e) }
            }
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NovaTopBar(
                title = stringResource(R.string.scheduled),
                subtitle = stringResource(R.string.scheduled_subtitle),
                onBack = { navController.popBackStack() },
            )
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val needsNotif = android.os.Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
            val needsExact = android.os.Build.VERSION.SDK_INT >= 31 && !(ctx.getSystemService(android.app.AlarmManager::class.java)?.canScheduleExactAlarms() ?: true)
            if (needsNotif || needsExact) {
                com.smsnova.messenger.ui.designsystem.SettingsCard {
                    Column(Modifier.padding(12.dp)) {
                        com.smsnova.messenger.ui.designsystem.NovaText(text = "برای زمان‌بندی دقیق، مجوزها لازم است.", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            val i = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", ctx.packageName, null))
                            ctx.startActivity(i)
                        }) { com.smsnova.messenger.ui.designsystem.NovaText(text = "رفتن به مجوزها") }
                    }
                }
            }
            if (scheduled.isEmpty()) {
                NovaEmptyState(
                    androidx.compose.ui.res.painterResource(R.drawable.ic_schedule),
                    stringResource(R.string.scheduled_empty),
                    stringResource(R.string.scheduled_empty_body),
                    Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(scheduled) { m ->
                        com.smsnova.messenger.ui.designsystem.SettingsCard {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                NovaTile(androidx.compose.ui.res.painterResource(R.drawable.ic_schedule), index = 4, size = 42.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    NovaText(
                                        NovaText.bidi(m.body),
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val stamp = NovaDate.dateTime(m.scheduledTimestamp ?: m.date)
                                    NovaText(
                                        stringResource(R.string.scheduled_to, NovaText.bidi(m.address), stamp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (m.status == 4) {
                                        NovaText(text = "لغو شد", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                                IconButton(onClick = {
                                    kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                        db.messageDao().update(m.copy(status = 4))
                                        androidx.work.WorkManager.getInstance(context).cancelUniqueWork("scheduled_msg_${m.id}")
                                        try {
                                            val am = context.getSystemService(android.app.AlarmManager::class.java)
                                            val intent = android.content.Intent(context, com.smsnova.messenger.worker.ScheduledSmsWorker::class.java)
                                            val pi = android.app.PendingIntent.getBroadcast(context, m.id.toInt(), intent, android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
                                            am?.cancel(pi)
                                        } catch (e: Exception) { android.util.Log.e("SMSNova", "cancel alarm failed", e) }
                                    }
                                }) {
                                    Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_close), contentDescription = "لغو")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
