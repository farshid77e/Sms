package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.ui.designsystem.NovaText

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.smsnova.messenger.R
import com.smsnova.messenger.SMSNovaApp
import com.smsnova.messenger.ui.designsystem.NovaDialog
import com.smsnova.messenger.ui.designsystem.SettingsDialogButton
import com.smsnova.messenger.ui.designsystem.SettingsSliderRow
import com.smsnova.messenger.ui.designsystem.SettingsSwitchRow
import com.smsnova.messenger.data.db.ConversationState
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import com.smsnova.messenger.ui.designsystem.overlay.NovaSnackbarHost
import com.smsnova.messenger.ui.designsystem.menu.NovaMenuIcons
import com.smsnova.messenger.ui.designsystem.menu.NovaMenuRowView
import com.smsnova.messenger.ui.designsystem.menu.NovaMenuItem
import com.smsnova.messenger.ui.designsystem.menu.NovaTint
import com.smsnova.messenger.ui.theme.NovaBubbleColors
import com.smsnova.messenger.perf.InAppLog
import com.smsnova.messenger.util.NovaSettingsHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationSettingsScreen(threadId: Long, navController: NavController) {
    val context = LocalContext.current
    val db = remember { (context.applicationContext as SMSNovaApp).database }
    val prefs = remember { context.getSharedPreferences("conv_settings_$threadId", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val settings = NovaSettingsHolder.current

    var muted by remember { mutableStateOf(settings.defaultConversationMuted) }
    var fontScaleOverride by remember { mutableStateOf(0f) } // 0 means app default
    var sentColorOverride by remember { mutableStateOf<Long?>(null) }
    var receivedColorOverride by remember { mutableStateOf<Long?>(null) }
    var wallpaperTypeOverride by remember { mutableStateOf(0) }
    var preview by remember { mutableStateOf(true) }

    var showClearConfirm by remember { mutableStateOf(false) }
    var showExportConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(threadId) {
        withContext(Dispatchers.IO) {
            val c = db.conversationDao().getById(threadId)
            val st = db.conversationStateDao().get(threadId)
            muted = c?.isMuted ?: st?.isMuted ?: settings.defaultConversationMuted
            fontScaleOverride = c?.fontScale ?: 0f
            sentColorOverride = st?.sentBubbleColor
            receivedColorOverride = st?.receivedBubbleColor
            wallpaperTypeOverride = st?.wallpaperType ?: 0
            preview = prefs.getBoolean("preview", true)
        }
    }

    val effectiveFontScale = if (fontScaleOverride == 0f) settings.fontScale else fontScaleOverride

    Scaffold(containerColor = MaterialTheme.colorScheme.background, snackbarHost = { NovaSnackbarHost(snackbarHostState) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NovaTopBar(title = "تنظیمات گفتگو", onBack = { navController.popBackStack() })
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Mute
                SettingsSwitchRow(
                    title = stringResource(R.string.conv_mute),
                    checked = muted,
                    onCheckedChange = { v ->
                        muted = v
                        scope.launch(Dispatchers.IO) {
                            try {
                                val c = db.conversationDao().getById(threadId)
                                c?.let { db.conversationDao().update(it.copy(isMuted = v)) }
                                val st = db.conversationStateDao().get(threadId)
                                if (st != null) db.conversationStateDao().upsert(st.copy(isMuted = v))
                                else db.conversationStateDao().upsert(ConversationState(threadId = threadId, isMuted = v))
                            } catch (e: Exception) { InAppLog.log("mute failed: ${e.message}") }
                        }
                    },
                )
                OutlinedButton(onClick = {
                    muted = settings.defaultConversationMuted
                    scope.launch(Dispatchers.IO) {
                        try {
                            val c = db.conversationDao().getById(threadId)
                            c?.let { db.conversationDao().update(it.copy(isMuted = settings.defaultConversationMuted)) }
                            val st = db.conversationStateDao().get(threadId)
                            if (st != null) db.conversationStateDao().upsert(st.copy(isMuted = settings.defaultConversationMuted))
                        } catch (e: Exception) { InAppLog.log("reset mute failed: ${e.message}") }
                    }
                }) { NovaText(stringResource(R.string.conv_reset_mute)) }

                // Font scale
                SettingsSliderRow(
                    title = "",
                    valueText = stringResource(R.string.conv_font_size_fmt, "%.1f".format(effectiveFontScale)),
                    value = effectiveFontScale,
                    valueRange = 0.8f..1.5f,
                    decimals = 1,
                    onValueChange = { v ->
                        fontScaleOverride = v
                        scope.launch(Dispatchers.IO) {
                            try {
                                val c = db.conversationDao().getById(threadId) ?: return@launch
                                db.conversationDao().update(c.copy(fontScale = v))
                            } catch (e: Exception) { InAppLog.log("font scale failed: ${e.message}") }
                        }
                    },
                )
                OutlinedButton(onClick = {
                    fontScaleOverride = 0f
                    scope.launch(Dispatchers.IO) {
                        try {
                            val c = db.conversationDao().getById(threadId) ?: return@launch
                            db.conversationDao().update(c.copy(fontScale = 0f))
                        } catch (e: Exception) { InAppLog.log("reset font failed: ${e.message}") }
                    }
                }) { NovaText(stringResource(R.string.conv_reset_font)) }

                // Bubble colors
                NovaText(stringResource(R.string.chat_defaults_sent_color), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NovaBubbleColors.forEachIndexed { i, c ->
                        Button(onClick = {
                            sentColorOverride = c.value.toLong()
                            scope.launch(Dispatchers.IO) {
                                try {
                                    val st = db.conversationStateDao().get(threadId) ?: ConversationState(threadId = threadId)
                                    db.conversationStateDao().upsert(st.copy(sentBubbleColor = c.value.toLong()))
                                } catch (e: Exception) { InAppLog.log("sent color failed: ${e.message}") }
                            }
                        }) { NovaText("${i + 1}") }
                    }
                    OutlinedButton(onClick = {
                        sentColorOverride = null
                        scope.launch(Dispatchers.IO) {
                            try {
                                val st = db.conversationStateDao().get(threadId)
                                if (st != null) db.conversationStateDao().upsert(st.copy(sentBubbleColor = null))
                            } catch (e: Exception) { InAppLog.log("reset sent color failed: ${e.message}") }
                        }
                    }) { NovaText(stringResource(R.string.reset_to_default)) }
                }

                NovaText(stringResource(R.string.chat_defaults_received_color), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NovaBubbleColors.forEachIndexed { i, c ->
                        Button(onClick = {
                            receivedColorOverride = c.value.toLong()
                            scope.launch(Dispatchers.IO) {
                                try {
                                    val st = db.conversationStateDao().get(threadId) ?: ConversationState(threadId = threadId)
                                    db.conversationStateDao().upsert(st.copy(receivedBubbleColor = c.value.toLong()))
                                } catch (e: Exception) { InAppLog.log("recv color failed: ${e.message}") }
                            }
                        }) { NovaText("${i + 1}") }
                    }
                    OutlinedButton(onClick = {
                        receivedColorOverride = null
                        scope.launch(Dispatchers.IO) {
                            try {
                                val st = db.conversationStateDao().get(threadId)
                                if (st != null) db.conversationStateDao().upsert(st.copy(receivedBubbleColor = null))
                            } catch (e: Exception) { InAppLog.log("reset recv color failed: ${e.message}") }
                        }
                    }) { NovaText(stringResource(R.string.reset_to_default)) }
                }

                // Wallpaper
                NovaText(stringResource(R.string.chat_defaults_bg), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0..4).forEach { t ->
                        Button(onClick = {
                            wallpaperTypeOverride = t
                            scope.launch(Dispatchers.IO) {
                                try {
                                    val st = db.conversationStateDao().get(threadId) ?: ConversationState(threadId = threadId)
                                    db.conversationStateDao().upsert(st.copy(wallpaperType = t))
                                } catch (e: Exception) { InAppLog.log("wallpaper failed: ${e.message}") }
                            }
                        }) { NovaText("$t") }
                    }
                    OutlinedButton(onClick = {
                        wallpaperTypeOverride = 0
                        scope.launch(Dispatchers.IO) {
                            try {
                                val st = db.conversationStateDao().get(threadId)
                                if (st != null) db.conversationStateDao().upsert(st.copy(wallpaperType = 0))
                            } catch (e: Exception) { InAppLog.log("reset wallpaper failed: ${e.message}") }
                        }
                    }) { NovaText(stringResource(R.string.reset_to_default)) }
                }

                // Preview
                SettingsSwitchRow(
                    title = stringResource(R.string.conv_preview),
                    checked = preview,
                    onCheckedChange = { v ->
                        preview = v
                        prefs.edit().putBoolean("preview", v).apply()
                    },
                )
                OutlinedButton(onClick = {
                    preview = true
                    prefs.edit().putBoolean("preview", true).apply()
                }) { NovaText(stringResource(R.string.conv_reset_preview)) }

                // Export
                Button(onClick = { showExportConfirm = true }) { NovaText(stringResource(R.string.conv_export)) }
                // Clear
                Button(onClick = { showClearConfirm = true }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                    NovaText(stringResource(R.string.conv_clear))
                }
            }
        }
    }

    if (showClearConfirm) {
        NovaDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { NovaText(stringResource(R.string.confirm_title)) },
            text = { NovaText(stringResource(R.string.conv_clear_confirm)) },
            confirmButton = {
                SettingsDialogButton(text = stringResource(R.string.yes), onClick = {
                    showClearConfirm = false
                    scope.launch(Dispatchers.IO) {
                        try {
                            db.messageDao().deleteForThread(threadId)
                            withContext(Dispatchers.Main) { snackbarHostState.showSnackbar(context.getString(R.string.cleared)) }
                        } catch (e: Exception) {
                            InAppLog.log("clear messages failed: ${e.message}")
                            withContext(Dispatchers.Main) { snackbarHostState.showSnackbar(context.getString(R.string.error)) }
                        }
                    }
                })
            },
            dismissButton = {
                SettingsDialogButton(text = stringResource(R.string.no), primary = false, onClick = { showClearConfirm = false })
            },
        )
    }

    if (showExportConfirm) {
        NovaDialog(
            onDismissRequest = { showExportConfirm = false },
            title = { NovaText(stringResource(R.string.confirm_title)) },
            text = { NovaText(stringResource(R.string.conv_export_confirm)) },
            confirmButton = {
                SettingsDialogButton(text = stringResource(R.string.yes), onClick = {
                    showExportConfirm = false
                    scope.launch(Dispatchers.IO) {
                        try {
                            val msgs = db.messageDao().getActiveForThread(threadId)
                            val text = msgs.joinToString("\n") { "${it.address}: ${it.body}" }
                            withContext(Dispatchers.Main) {
                                val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, text) }
                                context.startActivity(android.content.Intent.createChooser(i, null))
                                snackbarHostState.showSnackbar(context.getString(R.string.ready))
                            }
                        } catch (e: Exception) {
                            InAppLog.log("export messages failed: ${e.message}")
                            withContext(Dispatchers.Main) { snackbarHostState.showSnackbar(context.getString(R.string.error)) }
                        }
                    }
                })
            },
            dismissButton = {
                SettingsDialogButton(text = stringResource(R.string.no), primary = false, onClick = { showExportConfirm = false })
            },
        )
    }
}
