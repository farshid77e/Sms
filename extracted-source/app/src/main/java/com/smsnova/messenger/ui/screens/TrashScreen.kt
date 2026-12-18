package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.ui.designsystem.NovaText

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.smsnova.messenger.R
import com.smsnova.messenger.data.db.Conversation
import com.smsnova.messenger.ui.designsystem.NovaAvatar
import com.smsnova.messenger.ui.designsystem.SettingsCard
import com.smsnova.messenger.ui.designsystem.NovaEmptyState
import com.smsnova.messenger.SMSNovaApp
import com.smsnova.messenger.data.db.Message
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import com.smsnova.messenger.util.NovaDate
import com.smsnova.messenger.ui.viewmodel.ConversationListViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(navController: NavController) {
    val vm: ConversationListViewModel = viewModel()
    val trashed by vm.trashed.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val db = (context.applicationContext as SMSNovaApp).database
    val trashedMessages by db.messageDao().getTrashed().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NovaTopBar(
                title = stringResource(R.string.trash),
                subtitle = stringResource(R.string.trash_subtitle),
                onBack = { navController.popBackStack() },
            )
            if (trashed.isEmpty() && trashedMessages.isEmpty()) {
                NovaEmptyState(
                    androidx.compose.ui.res.painterResource(R.drawable.ic_delete),
                    stringResource(R.string.trash_empty),
                    stringResource(R.string.trash_empty_body),
                    Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (trashed.isNotEmpty()) {
                        item { NovaText(stringResource(R.string.conversations), style = MaterialTheme.typography.titleMedium) }
                        items(trashed, key = { it.threadId }, contentType = { "conv" }) { conv -> TrashRow(conv) { vm.restore(conv.threadId) } }
                    }
                    if (trashedMessages.isNotEmpty()) {
                        item { NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_39), style = MaterialTheme.typography.titleMedium) }
                        items(trashedMessages, key = { it.id }, contentType = { "msg" }) { msg ->
                            com.smsnova.messenger.ui.designsystem.SettingsCard {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        NovaText(msg.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        NovaText(NovaDate.dateTime(msg.date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = { scope.launch { db.messageDao().restore(msg.id) } }) { NovaText(stringResource(R.string.restore)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TrashRow(conv: Conversation, onRestore: () -> Unit) {
    val name = (conv.recipientName ?: conv.address).ifBlank { stringResource(R.string.unknown) }
    com.smsnova.messenger.ui.designsystem.SettingsCard {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NovaAvatar(name, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                NovaText(name, style = MaterialTheme.typography.titleMedium)
                NovaText(
                    conv.snippet ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onRestore) { NovaText(stringResource(R.string.restore)) }
        }
    }
}
