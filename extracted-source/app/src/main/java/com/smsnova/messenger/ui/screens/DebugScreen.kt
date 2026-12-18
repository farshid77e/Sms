package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.ui.designsystem.NovaText

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.smsnova.messenger.R
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import com.smsnova.messenger.ui.viewmodel.ConversationListViewModel
import com.smsnova.messenger.util.DebugLog
import com.smsnova.messenger.util.SpamModelProvider
import com.smsnova.messenger.util.SpamModelDiagnosticSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DebugScreen(navController: NavController) {
    val vm: ConversationListViewModel = viewModel()
    val debug by vm.debug.collectAsStateWithLifecycle()
    var snapshot by remember { mutableStateOf(DebugLog.snapshot()) }
    val context = LocalContext.current

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NovaTopBar(title = "Debug", onBack = { navController.popBackStack() })
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                NovaText("Default SMS: ${debug.isDefaultSms}")
                NovaText("SMS permission: ${debug.hasSmsPermission}")
                NovaText("Rows read: ${debug.rowsRead}")
                NovaText("Conversations: ${debug.conversationsInRoom}")
                NovaText("Syncing: ${debug.syncing}")
                debug.lastError?.let { NovaText("Last error: $it", color = MaterialTheme.colorScheme.error) }
                NovaText("Frame stats: avg ${"%.2f".format(com.smsnova.messenger.util.JankStatsHolder.averageMs())} ms/frame, janky ${"%.1f".format(com.smsnova.messenger.util.JankStatsHolder.jankyPercent())}%")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.syncNow(); snapshot = DebugLog.snapshot() }) { NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_40)) }
                    OutlinedButton(onClick = { DebugLog.clear(); snapshot = DebugLog.snapshot() }) { NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_41)) }
                    OutlinedButton(onClick = { snapshot = DebugLog.snapshot() }) { NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_42)) }
                }
            }
            HorizontalDivider()
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { SpamEngineDiagnostics(context) }
                item { NovaText(androidx.compose.ui.res.stringResource(R.string.debug_application_logs), style = MaterialTheme.typography.titleSmall) }
                items(snapshot) { line ->
                    NovaText(line, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun SpamEngineDiagnostics(context: android.content.Context) {
    var refresh by remember { mutableIntStateOf(0) }
    var sample by remember { mutableStateOf("فروش ویژه محصولات، تخفیف استثنایی، ارسال رایگان، فرصت محدود برای سفارش") }
    var testScore by remember { mutableStateOf<Float?>(null) }
    var testError by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<SpamModelDiagnosticSnapshot?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(refresh) {
        status = withContext(Dispatchers.IO) { SpamModelProvider.diagnostics(context) }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NovaText(androidx.compose.ui.res.stringResource(R.string.debug_spam_engine_diagnostics), style = MaterialTheme.typography.titleMedium)
            val current = status
            if (current == null) {
                NovaText(androidx.compose.ui.res.stringResource(R.string.debug_checking_model), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = { refresh++ },
                        label = { NovaText(if (current.loaded) "MODEL LOADED" else "RULE FALLBACK") },
                        leadingIcon = { NovaText(if (current.loaded) "●" else "○") },
                    )
                    NovaText("Load attempted: ${current.loadAttempted}", style = MaterialTheme.typography.bodySmall)
                }
                NovaText("Threshold: ${current.threshold?.let { "%.5f".format(it) } ?: "—"}")
                NovaText("Vocabulary: ${current.vocabularySize?.toString() ?: "—"} terms")
                NovaText("Model asset: ${current.modelSizeBytes?.let { "%,d bytes".format(it) } ?: "—"}")
                NovaText("Real SMS model evaluations: ${current.productionEvaluations}")
                NovaText("Manual diagnostic tests: ${current.diagnosticEvaluations}")
                NovaText("Last model score: ${current.lastScore?.let { "%.5f".format(it) } ?: "Not evaluated yet"}")
                current.sha256?.let { hash ->
                    NovaText("SHA-256: $hash", style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                current.error?.let { NovaText("Load error: $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
            HorizontalDivider()
            NovaText(androidx.compose.ui.res.stringResource(R.string.debug_test_model_sample), style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = sample,
                onValueChange = { sample = it; testScore = null; testError = null },
                modifier = Modifier.fillMaxWidth(),
                label = { NovaText(androidx.compose.ui.res.stringResource(R.string.debug_sms_text)) },
                minLines = 2,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = status?.loaded == true,
                    onClick = {
                        scope.launch {
                            val model = withContext(Dispatchers.IO) { SpamModelProvider.get(context) }
                            if (model == null) {
                                testScore = null
                                testError = status?.error ?: "Model is not available; rule fallback is active."
                            } else {
                                testError = null
                                testScore = withContext(Dispatchers.Default) { model.score(sample, countAsProduction = false) }
                                refresh++
                            }
                        }
                    },
                ) { NovaText(androidx.compose.ui.res.stringResource(R.string.debug_run_model_test)) }
                OutlinedButton(onClick = { refresh++; testScore = null; testError = null }) { NovaText(androidx.compose.ui.res.stringResource(R.string.debug_refresh)) }
            }
            testScore?.let { score ->
                val threshold = status?.threshold ?: 0.85f
                NovaText("Model score: ${"%.5f".format(score)}")
                NovaText(if (score >= threshold) "Model result: SPAM (threshold reached)" else "Model result: NOT SPAM (below threshold)", color = if (score >= threshold) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
            testError?.let { NovaText(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            NovaText(androidx.compose.ui.res.stringResource(R.string.debug_real_sms_count_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
