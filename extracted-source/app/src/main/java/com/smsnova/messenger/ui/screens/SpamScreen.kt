package com.smsnova.messenger.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.smsnova.messenger.R
import com.smsnova.messenger.SMSNovaApp
import com.smsnova.messenger.data.db.SpamNumber
import com.smsnova.messenger.data.db.SpamWord
import com.smsnova.messenger.data.db.WhitelistEntry
import com.smsnova.messenger.ui.designsystem.NovaAvatar
import com.smsnova.messenger.ui.designsystem.NovaEmptyState
import com.smsnova.messenger.ui.designsystem.NovaFilterPill
import com.smsnova.messenger.ui.designsystem.NovaMenu
import com.smsnova.messenger.ui.designsystem.NovaText
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import com.smsnova.messenger.ui.theme.RCS
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpamScreen(navController: NavController) {
    val context = LocalContext.current
    val db = (context.applicationContext as SMSNovaApp).database
    val spamConvs by db.conversationDao().getSpam().collectAsState(initial = emptyList())
    val blocked by db.spamNumberDao().getAll().collectAsState(initial = emptyList())
    val words by db.spamWordDao().getAll().collectAsState(initial = emptyList())
    val trusted by db.whitelistDao().getAll().collectAsState(initial = emptyList())
    val modelCount by db.spamClassificationEventDao().observeSpamCountBySource("model").collectAsState(initial = 0)
    val blockedCount by db.spamClassificationEventDao().observeSpamCountBySource("blocked_number").collectAsState(initial = 0)
    val keywordCount by db.spamClassificationEventDao().observeSpamCountBySource("user_keyword").collectAsState(initial = 0)
    val manualMarkCount by db.spamClassificationEventDao().observeManualMarkCount().collectAsState(initial = 0)
    val builtInCount by db.spamClassificationEventDao().observeSpamCountBySource("built_in").collectAsState(initial = 0)
    val spamClassifiedThreadIds by db.spamClassificationEventDao().observeSpamClassifiedThreadIds().collectAsState(initial = emptyList())
    val classifiedSpamMessageCount by db.spamClassificationEventDao().observeTotalSpamMessageCount().collectAsState(initial = 0)
    val spamClassifiedThreadIdSet = remember(spamClassifiedThreadIds) { spamClassifiedThreadIds.toHashSet() }
    var tab by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var newNumber by remember { mutableStateOf("") }
    var newWord by remember { mutableStateOf("") }

    // These are unique, persisted incoming-message evaluations, not guesses based
    // on a conversation's latest snippet. Old conversations remain explicitly unknown.
    val manualCount = blockedCount + keywordCount
    // A conversation is historically classified only when it has at least one
    // persisted per-message evaluation. A later rule edit must not rewrite history.
    val legacyCount = spamConvs.count {
        it.threadId !in spamClassifiedThreadIdSet || it.spamSource == null || it.spamSource == "legacy"
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NovaTopBar(
                title = stringResource(R.string.spam_blocking),
                subtitle = stringResource(R.string.spam_dashboard_subtitle),
                onBack = { navController.popBackStack() },
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        NovaText(stringResource(R.string.spam_overview), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile(stringResource(R.string.spam_total), spamConvs.size.toString(), Modifier.weight(1f))
                            StatTile(stringResource(R.string.spam_classified_messages), classifiedSpamMessageCount.toString(), Modifier.weight(1f))
                            StatTile(stringResource(R.string.spam_legacy), legacyCount.toString(), Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile(stringResource(R.string.spam_by_model), modelCount.toString(), Modifier.weight(1f))
                            StatTile(stringResource(R.string.spam_by_rules), manualCount.toString(), Modifier.weight(1f))
                            StatTile(stringResource(R.string.spam_by_builtin), builtInCount.toString(), Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile(stringResource(R.string.spam_manual_marks), manualMarkCount.toString(), Modifier.weight(1f))
                            StatTile(stringResource(R.string.spam_blocked_numbers), blocked.size.toString(), Modifier.weight(1f))
                            StatTile(stringResource(R.string.spam_keywords), words.size.toString(), Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile(stringResource(R.string.spam_trusted), trusted.size.toString(), Modifier.weight(1f))
                            Spacer(Modifier.weight(1f))
                            Spacer(Modifier.weight(1f))
                        }
                        NovaText(stringResource(R.string.spam_dashboard_units_note), modifier = Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (legacyCount > 0) {
                            Spacer(Modifier.height(6.dp))
                            NovaText(stringResource(R.string.spam_legacy_count, legacyCount), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NovaFilterPill(stringResource(R.string.tab_messages), tab == 0, { tab = 0 }, spamConvs.size)
                        NovaFilterPill(stringResource(R.string.tab_numbers), tab == 1, { tab = 1 }, blocked.size)
                        NovaFilterPill(stringResource(R.string.tab_keywords), tab == 2, { tab = 2 }, words.size)
                        NovaFilterPill(stringResource(R.string.spam_trusted_tab), tab == 3, { tab = 3 }, trusted.size)
                    }
                }
                when (tab) {
                    0 -> {
                        if (spamConvs.isEmpty()) item {
                            NovaEmptyState(androidx.compose.ui.res.painterResource(R.drawable.ic_block), stringResource(R.string.no_spam), stringResource(R.string.spam_empty_body), Modifier.fillMaxWidth().padding(24.dp))
                        }
                        items(spamConvs, key = { it.threadId }, contentType = { "spam-conversation" }) { c ->
                            var menuOpen by remember(c.threadId) { mutableStateOf(false) }
                            val sourceLabel = when {
                                c.threadId !in spamClassifiedThreadIdSet -> stringResource(R.string.spam_source_legacy)
                                c.spamSource == "model" -> stringResource(R.string.spam_source_model)
                                c.spamSource == "blocked_number" -> stringResource(R.string.spam_source_blocked)
                                c.spamSource == "user_keyword" -> stringResource(R.string.spam_source_keyword)
                                c.spamSource == "built_in" -> stringResource(R.string.spam_source_builtin)
                                c.spamSource == "manual_mark" -> stringResource(R.string.spam_source_manual)
                                else -> stringResource(R.string.spam_source_legacy)
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                shape = RCS(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            ) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    NovaAvatar(c.recipientName ?: c.address, 46.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        NovaText(c.recipientName?.takeIf { it.isNotBlank() } ?: c.address, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        NovaText(c.snippet.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.height(5.dp))
                                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.errorContainer) {
                                            NovaText(sourceLabel, modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                        }
                                    }
                                    Box {
                                        IconButton(onClick = { menuOpen = true }) { Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_more_vert), contentDescription = null) }
                                        NovaMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                            TextButton(onClick = { menuOpen = false; navController.navigate("chat/${c.threadId}") }) { NovaText(stringResource(R.string.spam_open_conversation)) }
                                            TextButton(onClick = {
                                                menuOpen = false
                                                scope.launch {
                                                    val latest = db.conversationDao().getById(c.threadId) ?: return@launch
                                                    val restored = latest.copy(isSpam = false, spamSource = "manual_restore")
                                                    db.conversationDao().update(restored)
                                                    com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, restored)
                                                    db.listChangeDao().insert(com.smsnova.messenger.data.db.ListChange(threadId = c.threadId, action = "removed_from_spam", reason = "manually restored by user"))
                                                }
                                            }) { NovaText(stringResource(R.string.spam_restore_once)) }
                                            TextButton(onClick = {
                                                menuOpen = false
                                                scope.launch {
                                                    db.whitelistDao().insert(WhitelistEntry(c.address))
                                                    val latest = db.conversationDao().getById(c.threadId) ?: return@launch
                                                    val restored = latest.copy(isSpam = false, spamSource = "whitelist")
                                                    db.conversationDao().update(restored)
                                                    com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, restored)
                                                }
                                            }) { NovaText(stringResource(R.string.spam_trust_sender)) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        item {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                EntryRow(value = newNumber, onValue = { newNumber = it }, label = stringResource(R.string.number), action = stringResource(R.string.block)) {
                                    val number = newNumber.trim()
                                    if (number.isNotBlank()) scope.launch {
                                        db.spamNumberDao().insert(SpamNumber(number = number))
                                        // Apply a newly-added block rule to an existing matching conversation too.
                                        db.conversationDao().allOnce()
                                            .filter { com.smsnova.messenger.util.PhoneNumberMatcher.matches(it.address, number) }
                                            .forEach { conversation ->
                                                val updated = conversation.copy(isSpam = true, spamSource = "blocked_number")
                                                db.conversationDao().update(updated)
                                                com.smsnova.messenger.data.db.ConversationStateSync.mirror(db, updated)
                                            }
                                        newNumber = ""
                                    }
                                }
                            }
                        }
                        items(blocked, key = { it.number }) { b ->
                            RuleRow(title = b.number, action = stringResource(R.string.unblock)) { scope.launch { db.spamNumberDao().delete(b.number) } }
                        }
                        if (blocked.isEmpty()) item { EmptyRule(stringResource(R.string.no_blocked_numbers), stringResource(R.string.no_blocked_numbers_body)) }
                    }
                    2 -> {
                        item {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                EntryRow(value = newWord, onValue = { newWord = it }, label = stringResource(R.string.keyword), action = stringResource(R.string.add)) {
                                    if (newWord.isNotBlank()) scope.launch { db.spamWordDao().insert(SpamWord(word = newWord.trim())); newWord = "" }
                                }
                            }
                        }
                        items(words, key = { it.id }) { w -> RuleRow(title = w.word, action = stringResource(R.string.delete)) { scope.launch { db.spamWordDao().delete(w.id) } } }
                    }
                    else -> {
                        if (trusted.isEmpty()) item { EmptyRule(stringResource(R.string.spam_no_trusted), stringResource(R.string.spam_no_trusted_body)) }
                        items(trusted, key = { it.number }) { entry ->
                            RuleRow(title = entry.number, action = stringResource(R.string.spam_remove_trust)) { scope.launch { db.whitelistDao().delete(entry.number) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RCS(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f))) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
            NovaText(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            NovaText(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EntryRow(value: String, onValue: (String) -> Unit, label: String, action: String, onAction: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(value = value, onValueChange = onValue, label = { NovaText(label) }, singleLine = true, shape = RCS(16.dp), modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Button(onClick = onAction, shape = CircleShape) { NovaText(action) }
    }
}

@Composable
private fun RuleRow(title: String, action: String, onAction: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = RCS(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            NovaText(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = onAction) { NovaText(action) }
        }
    }
}

@Composable
private fun EmptyRule(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        NovaText(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        NovaText(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
