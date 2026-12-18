package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.ui.designsystem.NovaText


import android.Manifest
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.smsnova.messenger.R
import com.smsnova.messenger.ui.theme.RCS
import com.smsnova.messenger.SMSNovaApp
import com.smsnova.messenger.data.db.Conversation
import com.smsnova.messenger.data.repository.SmsRepository
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComposeScreen(navController: NavController) {
    val context = LocalContext.current
    val app = context.applicationContext as SMSNovaApp
    val db = app.database
    var address by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    var hasContacts by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasContacts = granted
        if (granted) com.smsnova.messenger.util.ContactsRepository.onPermissionGranted(context) {}
    }

    val recent by db.conversationDao().getAll().collectAsState(initial = emptyList())
    var suggestions by remember { mutableStateOf<List<ContactSuggestion>>(emptyList()) }

    LaunchedEffect(address, hasContacts) {
        if (!hasContacts || address.isBlank()) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(200)
        scope.launch {
            val list = withContext(Dispatchers.IO) {
                queryContacts(context, address)
            }
            suggestions = list
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NovaTopBar(
                title = stringResource(R.string.new_message),
                subtitle = stringResource(R.string.new_message_subtitle),
                onBack = { navController.popBackStack() },
            )
            Column(
                Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                if (!hasContacts) {
                    Card {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_35))
                            Button(onClick = { permissionLauncher.launch(Manifest.permission.READ_CONTACTS) }) {
                                NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_36))
                            }
                            TextButton(onClick = {
                                val intent = android.content.Intent(android.content.Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                                // no inline launcher; keep simple
                            }) { NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_37)) }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { NovaText(stringResource(R.string.compose_to)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RCS(20.dp),
                )

                if (suggestions.isNotEmpty()) {
                    LazyColumn(Modifier.heightIn(max = 220.dp)) {
                        items(suggestions) { c ->
                            ListItem(
                                headlineContent = { NovaText(c.name) },
                                supportingContent = {
                                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
                                        NovaText(com.smsnova.messenger.util.ContactsRepository.formatPhoneForDisplay(c.number))
                                    }
                                },
                                modifier = Modifier.clickable { address = c.number },
                            )
                        }
                    }
                } else if (address.isBlank() && recent.isNotEmpty()) {
                    NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_38), style = MaterialTheme.typography.labelLarge)
                    LazyColumn(Modifier.heightIn(max = 180.dp)) {
                        items(recent.take(8)) { conv ->
                            ListItem(
                                headlineContent = { NovaText(conv.recipientName ?: conv.address) },
                                supportingContent = { NovaText(conv.address) },
                                modifier = Modifier.clickable { address = conv.address },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { NovaText(stringResource(R.string.message)) },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    shape = RCS(20.dp),
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (address.isNotBlank() && body.isNotBlank()) {
                            sending = true
                            scope.launch {
                                try {
                                    val repo = SmsRepository(context, app.database)
                                    val threadId = repo.sendSms(address.trim(), body.trim())
                                    sending = false
                                    navController.navigate("chat/$threadId") { popUpTo("conversations") }
                                } catch (e: Exception) {
                                    android.util.Log.e("SMSNova", "compose send failed", e)
                                    sending = false
                                }
                            }
                        }
                    },
                    enabled = !sending && address.isNotBlank() && body.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RCS(20.dp),
                ) {
                    Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_send), contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    NovaText(stringResource(if (sending) R.string.sending else R.string.send_message))
                }
            }
        }
    }
}

private data class ContactSuggestion(val name: String, val number: String)

private fun queryContacts(context: android.content.Context, query: String): List<ContactSuggestion> {
    val results = mutableListOf<ContactSuggestion>()
    val q = com.smsnova.messenger.util.ContactNumber.toLatinDigits(query).replace(Regex("[\\s\\-()]"), "")
    if (q.isBlank()) return results
    try {
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI.buildUpon()
            .appendPath(q).build()
        context.contentResolver.query(
            uri,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
            ),
            null, null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC",
        )?.use { c ->
            val nameIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val seen = mutableSetOf<String>()
            while (c.moveToNext()) {
                val name = if (nameIdx >= 0) c.getString(nameIdx) ?: "" else ""
                val number = if (numIdx >= 0) c.getString(numIdx) ?: "" else ""
                val key = "$name|$number"
                if (number.isNotBlank() && seen.add(key)) {
                    results.add(ContactSuggestion(name.ifBlank { number }, number))
                }
                if (results.size >= 20) return results
            }
        }
    } catch (e: Exception) {
        android.util.Log.e("SMSNova", "queryContacts failed", e)
    }
    return results
}
