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
import com.smsnova.messenger.ui.designsystem.NovaAvatar
import com.smsnova.messenger.ui.designsystem.SettingsCard
import com.smsnova.messenger.ui.designsystem.NovaEmptyState
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import com.smsnova.messenger.ui.viewmodel.ConversationListViewModel

/** Archived chats were hidden with no way back; this screen lists them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveScreen(navController: NavController) {
    val vm: ConversationListViewModel = viewModel()
    val archived by vm.archived.collectAsStateWithLifecycle()

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NovaTopBar(
                title = stringResource(R.string.menu_archive),
                subtitle = stringResource(R.string.archive_subtitle),
                onBack = { navController.popBackStack() },
            )
            if (archived.isEmpty()) {
                NovaEmptyState(
                    androidx.compose.ui.res.painterResource(R.drawable.ic_archive),
                    stringResource(R.string.archive_empty),
                    stringResource(R.string.archive_empty_body),
                    Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(archived, key = { it.threadId }, contentType = { "conv" }) { conv ->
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
                                TextButton(onClick = { vm.unarchive(conv.threadId) }) {
                                    NovaText(stringResource(R.string.restore))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
