package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.ui.designsystem.NovaText

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.smsnova.messenger.R
import com.smsnova.messenger.SMSNovaApp
import com.smsnova.messenger.data.db.Conversation
import com.smsnova.messenger.data.db.Message
import com.smsnova.messenger.ui.designsystem.NovaAvatar
import com.smsnova.messenger.ui.designsystem.SettingsCard
import com.smsnova.messenger.ui.designsystem.NovaEmptyState
import com.smsnova.messenger.ui.designsystem.NovaSectionLabel
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import com.smsnova.messenger.util.NovaText
import com.smsnova.messenger.util.NovaDigits
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(navController: NavController) {
    val context = LocalContext.current
    val db = (context.applicationContext as SMSNovaApp).database
    var query by remember { mutableStateOf("") }
    val results = remember { mutableStateOf<List<Conversation>>(emptyList()) }
    val msgResults = remember { mutableStateOf<List<Message>>(emptyList()) }

    LaunchedEffect(query) {
        results.value = emptyList()
        msgResults.value = emptyList()
        if (query.isBlank()) return@LaunchedEffect
        kotlinx.coroutines.delay(250)
        val nq = NovaDigits.toLatin(query).replace(" ", "").replace("-", "").replace("+", "")

        // Conversation and message searches are independent streams. Collecting one
        // Room Flow directly here would suspend forever and prevent the other search.
        launch {
            if (nq.length >= 4 && nq.all { it.isDigit() }) {
                val all = db.conversationDao().allOnce()
                results.value = all.filter { conv ->
                    val addrDigits = NovaDigits.toLatin(conv.address).filter { it.isDigit() }
                    addrDigits.contains(nq) || (addrDigits.length >= 7 && nq.contains(addrDigits.takeLast(7)))
                }
            } else {
                try {
                    db.conversationDao().searchFts(query).collectLatest { results.value = it }
                } catch (_: Exception) {
                    db.conversationDao().search(query).collectLatest { results.value = it }
                }
            }
        }
        launch {
            try {
                db.messageDao().searchFts(query).collectLatest { msgResults.value = it }
            } catch (_: Exception) {
                db.messageDao().search(query).collectLatest { msgResults.value = it }
            }
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NovaTopBar(title = stringResource(R.string.search), onBack = { navController.popBackStack() })
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { NovaText(stringResource(R.string.search_placeholder)) },
                leadingIcon = { Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_search), contentDescription = null) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = CircleShape,
                singleLine = true,
                textStyle = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (results.value.isNotEmpty()) {
                    item { NovaSectionLabel(stringResource(R.string.conversations)) }
                    items(results.value) { conv ->
                        val name = (conv.recipientName ?: conv.address).ifBlank { stringResource(R.string.unknown) }
                        com.smsnova.messenger.ui.designsystem.SettingsCard(onClick = { navController.navigate("chat/${conv.threadId}") }) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            ) {
                                NovaAvatar(name, 42.dp)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    NovaText(name, style = MaterialTheme.typography.titleMedium)
                                    NovaText(
                                        conv.snippet?.let { NovaText.format(it) } ?: AnnotatedString(""),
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
                if (msgResults.value.isNotEmpty()) {
                    item { NovaSectionLabel(stringResource(R.string.messages)) }
                    items(msgResults.value) { msg ->
                        com.smsnova.messenger.ui.designsystem.SettingsCard(onClick = { navController.navigate("chat/${msg.threadId}") }) {
                            NovaText(
                                NovaText.format(msg.body),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (query.isNotBlank() && results.value.isEmpty() && msgResults.value.isEmpty()) {
                    item {
                        NovaEmptyState(
                            androidx.compose.ui.res.painterResource(R.drawable.ic_search),
                            stringResource(R.string.no_results),
                            stringResource(R.string.no_results_body),
                            Modifier.fillMaxWidth().padding(top = 40.dp),
                        )
                    }
                }
            }
        }
    }
}
