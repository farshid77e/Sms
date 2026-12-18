package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.ui.designsystem.NovaText

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.smsnova.messenger.SMSNovaApp
import com.smsnova.messenger.ui.designsystem.SettingsCard
import com.smsnova.messenger.ui.designsystem.NovaEmptyState
import com.smsnova.messenger.ui.designsystem.NovaTile
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import com.smsnova.messenger.ui.theme.LocalNova
import com.smsnova.messenger.ui.theme.RCS
import com.smsnova.messenger.util.NovaDate
import com.smsnova.messenger.util.NovaText
import com.smsnova.messenger.bank.BankMessageParser

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankingScreen(navController: NavController) {
    val context = LocalContext.current
    val db = (context.applicationContext as SMSNovaApp).database
    val msgs by db.messageDao().getBanking().collectAsState(initial = emptyList())

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NovaTopBar(
                title = stringResource(R.string.banking),
                subtitle = stringResource(R.string.banking_subtitle),
                onBack = { navController.popBackStack() },
            )
            if (msgs.isEmpty()) {
                NovaEmptyState(
                    androidx.compose.ui.res.painterResource(R.drawable.ic_account_balance),
                    stringResource(R.string.banking_empty),
                    stringResource(R.string.banking_empty_body),
                    Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(msgs) { m ->
                        val tx = remember(m.body) { BankMessageParser.parse(m.body) }
                        val tokens = LocalNova.current
                        com.smsnova.messenger.ui.designsystem.SettingsCard(onClick = { navController.navigate("chat/${m.threadId}") }) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                NovaTile(androidx.compose.ui.res.painterResource(R.drawable.ic_account_balance), index = 6, size = 42.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (tx != null && tx.amount != null) {
                                            val color = if (tx.direction == com.smsnova.messenger.bank.Direction.DEBIT) tokens.debit else tokens.credit
                                            val sign = if (tx.direction == com.smsnova.messenger.bank.Direction.DEBIT) "−" else "+"
                                            Surface(shape = RCS(8.dp), color = color.copy(alpha = 0.14f)) {
                                                NovaText(
                                                    "$sign${String.format("%,d", tx.amount)}",
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    color = color,
                                                    style = MaterialTheme.typography.labelMedium,
                                                )
                                            }
                                        }
                                        NovaText(
                                            tx?.bankName ?: NovaText.bidi(m.address),
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (!tx?.card.isNullOrBlank()) {
                                        NovaText("کارت ${tx?.card}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    NovaText(
                                        remember(m.body) { NovaText.format(m.body, signedColors = true) },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val ds = NovaDate.dateTime(m.date)
                                    NovaText(
                                        "${NovaText.bidi(m.address)} · $ds",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
