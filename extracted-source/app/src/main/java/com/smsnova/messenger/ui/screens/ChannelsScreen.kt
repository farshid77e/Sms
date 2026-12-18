package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.ui.designsystem.NovaText


import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.smsnova.messenger.R
import com.smsnova.messenger.ui.theme.RCS
import com.smsnova.messenger.SMSNovaApp
import com.smsnova.messenger.data.db.Channel
import com.smsnova.messenger.data.db.ChannelMessage
import com.smsnova.messenger.ui.designsystem.NovaDialog
import com.smsnova.messenger.ui.designsystem.NovaAvatar
import com.smsnova.messenger.ui.designsystem.SettingsCard
import com.smsnova.messenger.ui.designsystem.NovaEmptyState
import com.smsnova.messenger.ui.designsystem.NovaTile
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelsScreen(navController: NavController) {
    val context = LocalContext.current
    val db = (context.applicationContext as SMSNovaApp).database
    val channels by db.channelDao().getAll().collectAsState(initial = emptyList())
    var showCreate by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var recipients by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Channel?>(null) }
    var broadcastText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val msgs by remember(selected) {
        selected?.let { db.channelDao().getMessages(it.id) } ?: kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    if (selected == null) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showCreate = true },
                    containerColor = com.smsnova.messenger.ui.designsystem.NovaBrandColors.first(),
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape,
                ) { Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.new_channel)) }
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                NovaTopBar(
                    title = stringResource(R.string.channels),
                    subtitle = stringResource(R.string.channels_subtitle),
                    onBack = { navController.popBackStack() },
                )
                if (channels.isEmpty()) {
                    NovaEmptyState(
                        androidx.compose.ui.res.painterResource(R.drawable.ic_campaign),
                        stringResource(R.string.channels_empty),
                        stringResource(R.string.channels_empty_body),
                        Modifier.fillMaxSize(),
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(channels) { ch ->
                            com.smsnova.messenger.ui.designsystem.SettingsCard(onClick = { selected = ch }) {
                                Row(
                                    Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    NovaTile(androidx.compose.ui.res.painterResource(R.drawable.ic_campaign), index = 5, size = 44.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        NovaText(ch.name, style = MaterialTheme.typography.titleMedium)
                                        NovaText(
                                            ch.description ?: stringResource(R.string.broadcast_channel),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        val ch = selected!!
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                NovaTopBar(
                    title = ch.name,
                    subtitle = ch.description ?: stringResource(R.string.broadcast_channel),
                    onBack = { selected = null },
                )
                LazyColumn(
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(msgs) { m ->
                        val mine = m.sender == "me"
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(0.85f)
                                    .clip(RCS(18.dp))
                                    .background(
                                        if (mine) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Column {
                                    NovaText(
                                        m.sender ?: stringResource(R.string.broadcast_sender),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    NovaText(m.body, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                    if (msgs.isEmpty()) {
                        item {
                            NovaEmptyState(
                                androidx.compose.ui.res.painterResource(R.drawable.ic_campaign),
                                stringResource(R.string.no_messages_yet),
                                stringResource(R.string.broadcast_first),
                                Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = broadcastText,
                        onValueChange = { broadcastText = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { NovaText(stringResource(R.string.broadcast_hint)) },
                        shape = RCS(22.dp),
                        maxLines = 3,
                    )
                    Spacer(Modifier.width(8.dp))
                    FilledIconButton(
                        onClick = {
                            if (broadcastText.isNotBlank()) {
                                val text = broadcastText
                                scope.launch {
                                    db.channelDao().insertMessage(
                                        ChannelMessage(channelId = ch.id, body = text, sender = "me")
                                    )
                                    val repo = com.smsnova.messenger.data.repository.SmsRepository(context, db)
                                    ch.recipients?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }
                                        ?.forEach { num ->
                                            try {
                                                repo.sendSms(num, text)
                                            } catch (e: Exception) {
                                                android.util.Log.e("SMSNova", "broadcast send failed", e)
                                            }
                                        }
                                    broadcastText = ""
                                }
                            }
                        },
                        modifier = Modifier.size(48.dp),
                    ) { Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_send), contentDescription = stringResource(R.string.send_broadcast)) }
                }
            }
        }
    }

    if (showCreate) {
        NovaDialog(
            onDismissRequest = { showCreate = false },
            shape = RCS(26.dp),
            title = { NovaText(stringResource(R.string.new_channel)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { NovaText(stringResource(R.string.name_label)) },
                        shape = RCS(16.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { NovaText(stringResource(R.string.description_label)) },
                        shape = RCS(16.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = recipients,
                        onValueChange = { recipients = it },
                        label = { NovaText(stringResource(R.string.recipients_label)) },
                        shape = RCS(16.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        scope.launch {
                            db.channelDao().insert(Channel(name = name, description = desc, recipients = recipients))
                            name = ""; desc = ""; recipients = ""; showCreate = false
                        }
                    }
                }) { NovaText(stringResource(R.string.create)) }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { NovaText(stringResource(R.string.cancel)) } },
        )
    }
}
