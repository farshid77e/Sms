package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.ui.designsystem.NovaText

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.smsnova.messenger.R
import com.smsnova.messenger.ui.theme.RCS
import com.smsnova.messenger.ui.designsystem.NovaDialog
import com.smsnova.messenger.ui.designsystem.SettingsCard
import com.smsnova.messenger.ui.designsystem.NovaEmptyState
import com.smsnova.messenger.ui.designsystem.NovaTile
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import com.smsnova.messenger.util.QuickRepliesPrefs
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickRepliesScreen(navController: NavController) {
    val context = LocalContext.current
    var items by remember { mutableStateOf(QuickRepliesPrefs.load(context)) }
    var showAdd by remember { mutableStateOf(false) }
    var editIndex by remember { mutableStateOf<Int?>(null) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun persist(list: List<QuickRepliesPrefs.Item>) {
        QuickRepliesPrefs.save(context, list)
        items = list.toMutableList()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editIndex = null; title = ""; content = ""; showAdd = true },
                containerColor = com.smsnova.messenger.ui.designsystem.NovaBrandColors.first(),
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
            ) { Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.new_quick_reply)) }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NovaTopBar(
                title = stringResource(R.string.quick_replies),
                subtitle = stringResource(R.string.quick_replies_subtitle),
                onBack = { navController.popBackStack() },
            )
            if (items.isEmpty()) {
                NovaEmptyState(
                    androidx.compose.ui.res.painterResource(R.drawable.ic_chat),
                    stringResource(R.string.quick_replies_empty),
                    stringResource(R.string.quick_replies_empty_body),
                    Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(items, key = { it.hashCode() }) { t ->
                        val idx = items.indexOf(t)
                        com.smsnova.messenger.ui.designsystem.SettingsCard {
                            Row(
                                Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                NovaTile(androidx.compose.ui.res.painterResource(R.drawable.ic_chat), index = 0, size = 42.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    if (t.title.isNotBlank()) NovaText(t.title, style = MaterialTheme.typography.titleMedium)
                                    NovaText(
                                        t.content,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                TextButton(onClick = {
                                    editIndex = idx
                                    title = t.title
                                    content = t.content
                                    showAdd = true
                                }) { NovaText(stringResource(R.string.edit)) }
                                TextButton(onClick = {
                                    val newList = items.toMutableList().apply { removeAt(idx) }
                                    persist(newList)
                                }) { NovaText(stringResource(R.string.delete)) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        NovaDialog(
            onDismissRequest = { showAdd = false },
            shape = RCS(26.dp),
            title = { NovaText(if (editIndex == null) stringResource(R.string.new_quick_reply) else stringResource(R.string.edit_quick_reply)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { NovaText(stringResource(R.string.title_label)) },
                        shape = RCS(16.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { NovaText(stringResource(R.string.content_label)) },
                        shape = RCS(16.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (content.isNotBlank()) {
                        val newList = items.toMutableList()
                        val item = QuickRepliesPrefs.Item(title, content)
                        val idx = editIndex
                        if (idx == null) newList.add(item) else if (idx in newList.indices) newList[idx] = item
                        persist(newList)
                        showAdd = false
                        title = ""
                        content = ""
                        editIndex = null
                    }
                }) { NovaText(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false; title = ""; content = ""; editIndex = null }) { NovaText(stringResource(R.string.cancel)) } },
        )
    }
}
