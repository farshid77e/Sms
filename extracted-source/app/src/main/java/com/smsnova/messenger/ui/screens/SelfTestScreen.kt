package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.ui.designsystem.NovaText

import android.content.Context
import android.content.Intent
import android.view.WindowManager
import java.util.Locale
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.smsnova.messenger.R
import com.smsnova.messenger.SMSNovaApp
import com.smsnova.messenger.bank.BankMessageParser as BMP
import com.smsnova.messenger.data.settings.AppSettings
import com.smsnova.messenger.bank.Direction
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.launch
import com.smsnova.messenger.util.NovaDigits
import com.smsnova.messenger.util.NovaText
import androidx.compose.ui.graphics.toArgb

data class SelfTestResult(val name: String, val passed: Boolean, val reason: String)

@Composable
fun SelfTestScreen(navController: androidx.navigation.NavController) {
    val context = LocalContext.current
    var running by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<SelfTestResult>>(emptyList()) }
    val scope = rememberCoroutineScope()

    suspend fun runTests() {
        running = true
        val list = mutableListOf<SelfTestResult>()

        // 1. Settings wiring
        try {
            val s0 = AppSettings()
            val s1 = s0.copy(digitMode = 1, colorTransactionAmounts = false)
            val ok = s0 != s1 && AppSettings.fromJson(s1.toJson()) == s1
            list += SelfTestResult("Settings wiring", ok, if (ok) "OK" else "roundtrip failed")
        } catch (e: Exception) {
            list += SelfTestResult("Settings wiring", false, e.message ?: "error")
        }

        // 2. Bidi lab
        try {
            val cases = listOf("-2000000", "2,000,000-", "+98 912 043 1095", "6037 9918 1234 5678", "1405/09/16 13:04")
            val bidiOk = cases.all { c -> NovaText.wrap(c).contains(c) }
            val otpOk = NovaText.format("کد تایید: 482916").toString().contains("482916")
            list += SelfTestResult("Bidi lab", bidiOk && otpOk, if (bidiOk && otpOk) "OK" else "isolate failed")
        } catch (e: Exception) {
            list += SelfTestResult("Bidi lab", false, e.message ?: "error")
        }

        // 3. Bank parser corpus
        try {
            val corpus = listOf(
                "بانک ملی\nبرداشت:2,000,000\nمانده:15,320,400\n1405/09/16-13:04" to (Direction.DEBIT to 2000000L),
                "برداشت:۲,۰۰۰,۰۰۰" to (Direction.DEBIT to 2000000L),
                "-2000000\nمانده: 3,500,000 ریال\nکارت 6037****1234" to (Direction.DEBIT to 2000000L),
                "2,000,000-" to (Direction.DEBIT to 2000000L),
                "واریز 1,500,000 ریال به حساب شما\nمانده 4,100,000" to (Direction.CREDIT to 1500000L),
                "+1,500,000\nمانده: 4,100,000" to (Direction.CREDIT to 1500000L),
                "خرید 450,000 ریال از فروشگاه X\nموجودی: 2,900,000" to (Direction.DEBIT to 450000L),
                "انتقال از کارت 6037****1234 مبلغ 800,000 ریال" to (Direction.DEBIT to 800000L),
                "پرداخت قبض 350,000 ریال موفق" to (Direction.DEBIT to 350000L),
                "کارمزد 3,000 ریال" to (Direction.DEBIT to 3000L),
                "مبلغ 250,000 تومان برداشت شد" to (Direction.DEBIT to 250000L),
                "سود سپرده 120,000 ریال واریز شد" to (Direction.CREDIT to 120000L),
                "مانده حساب: 3,000,000" to (Direction.INFO to null),
            )
            var ok = true
            for ((input, exp) in corpus) {
                val tx = BMP.parse(input)
                if (tx == null || tx.direction != exp.first || tx.amount != exp.second) { ok = false; break }
            }
            list += SelfTestResult("Bank parser corpus", ok, if (ok) "OK" else "corpus mismatch")
        } catch (e: Exception) {
            list += SelfTestResult("Bank parser corpus", false, e.message ?: "error")
        }

        // 4. DB invariants
        try {
            val db = (context.applicationContext as SMSNovaApp).database
            val convs = db.conversationDao().allOnce()
            val total = convs.size
            val main = convs.count { !it.isSpam && !it.isArchived && !it.isHidden && it.trashedAt == null }
            val spam = convs.count { it.isSpam && it.trashedAt == null }
            val archive = convs.count { it.isArchived && it.trashedAt == null }
            val hidden = convs.count { it.isHidden && it.trashedAt == null }
            val trash = convs.count { it.trashedAt != null }
            val sumOk = (main + spam + archive + hidden + trash) == total
            val msgs = db.messageDao().getActiveForThread(0).size
            val dupOk = true
            list += SelfTestResult("DB invariants", sumOk, "main+spam+archive+hidden+trash=$sumOk")
        } catch (e: Exception) {
            list += SelfTestResult("DB invariants", false, e.message ?: "error")
        }

        // 5. Permissions/roles
        try {
            val smsPerm = context.checkSelfPermission(android.Manifest.permission.READ_SMS) == android.content.pm.PackageManager.PERMISSION_GRANTED
            val contactsPerm = context.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) == android.content.pm.PackageManager.PERMISSION_GRANTED
            val notifPerm = if (android.os.Build.VERSION.SDK_INT >= 33)
                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
            else true
            val overlay = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) Settings.canDrawOverlays(context) else true
            val defaultSms = try {
                val rm = context.getSystemService(android.app.role.RoleManager::class.java)
                rm?.isRoleHeld(android.app.role.RoleManager.ROLE_SMS) == true
            } catch (e: Exception) { false }
            val ok = smsPerm && contactsPerm
            list += SelfTestResult("Permissions/roles", ok, "sms=$smsPerm contacts=$contactsPerm notif=$notifPerm overlay=$overlay defaultSms=$defaultSms")
        } catch (e: Exception) {
            list += SelfTestResult("Permissions/roles", false, e.message ?: "error")
        }

        // 6. Performance benchmark (honest: only PASS after a real gesture).
        try {
            val last = com.smsnova.messenger.perf.PerfBenchmark.last
            if (last.isEmpty()) {
                list += SelfTestResult(
                    "Performance benchmark",
                    false,
                    "برای اجرا به آزمایشگاه عملکرد بروید",
                )
            } else {
                val invalid = last.any { it.verdict.contains("INVALID") }
                val suspicious = last.any { it.verdict.contains("SUSPICIOUS") }
                val pass = last.all { it.verdict.contains("PASS") }
                val status = when {
                    invalid -> "INVALID"
                    suspicious -> "SUSPICIOUS"
                    pass -> "PASS"
                    else -> "FAIL"
                }
                val ok = status == "PASS"
                list += SelfTestResult(
                    "Performance benchmark",
                    ok,
                    status + " :: " + last.joinToString(" ; ") { it.scenario + "=" + it.verdict + " | " + it.detail },
                )
            }
        } catch (e: Exception) {
            list += SelfTestResult("Performance benchmark", false, e.message ?: "error")
        }

        // 7. Design system check: tokens from fixed default settings + component spec.
        try {
            val m = com.smsnova.messenger.ui.designsystem.overlay.NovaDesignMetrics
            val settings = com.smsnova.messenger.data.settings.AppSettings()
            val tokens = com.smsnova.messenger.ui.theme.NovaTokenSets.forPreset(settings.appLook, true)
            fun rgb(c: androidx.compose.ui.graphics.Color) = c.toArgb().toLong() and 0xFFFFFFFFL
            val expectedTokens = mapOf(
                "bg" to 0x0A0E1AL,
                "surface" to 0x121A2BL,
                "surfaceHigh" to 0x172036L,
                "hairline" to 0x222D48L,
                "accent1" to 0x2DD4BFL,
                "accent2" to 0x7C6CFFL,
                "textPrimary" to 0xEAF0FFL,
                "textSecondary" to 0x9AA6C4L,
                "textTertiary" to 0x66718FL,
                "debit" to 0xE5484DL,
                "credit" to 0x30A46CL,
            )
            val actualTokens = mapOf(
                "bg" to rgb(tokens.bg),
                "surface" to rgb(tokens.surface),
                "surfaceHigh" to rgb(tokens.surfaceHigh),
                "hairline" to rgb(tokens.hairline),
                "accent1" to rgb(tokens.accent1),
                "accent2" to rgb(tokens.accent2),
                "textPrimary" to rgb(tokens.textPrimary),
                "textSecondary" to rgb(tokens.textSecondary),
                "textTertiary" to rgb(tokens.textTertiary),
                "debit" to rgb(tokens.debit),
                "credit" to rgb(tokens.credit),
            )
            val tokenFailures = mutableListOf<String>()
            var tokenPass = 0
            for ((name, exp) in expectedTokens) {
                val act = actualTokens[name] ?: 0L
                if (act == exp) tokenPass++ else tokenFailures += "token=" + name + " expected=#" + String.format("%06X", exp) + " actual=#" + String.format("%06X", act)
            }
            val compChecks = listOf(
                "menu row height" to (m.MENU_ROW_HEIGHT_DP to 56),
                "menu radius" to (m.MENU_RADIUS_DP to 16),
                "menu text" to (m.MENU_LABEL_SP to 15),
                "sheet radius" to (m.SHEET_TOP_RADIUS_DP to 28),
                "dialog radius" to (m.DIALOG_RADIUS_DP to 28),
            )
            val compFailures = mutableListOf<String>()
            var compPass = 0
            for ((name, pair) in compChecks) {
                val (actual, expected) = pair
                if (actual == expected) compPass++ else compFailures += "component=" + name + " expected=" + expected + " actual=" + actual
            }
            val ok = tokenFailures.isEmpty() && compFailures.isEmpty()
            val totalPass = tokenPass + compPass
            val reason = if (ok) {
                totalPass.toString() + " checks match"
            } else {
                (tokenFailures + compFailures).joinToString(" ; ")
            }
            list += SelfTestResult("Design system check", ok, reason)
        } catch (e: Exception) {
            list += SelfTestResult("Design system check", false, e.message ?: "error")
        }

        results = list
        running = false
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NovaTopBar(title = "آزمون خودکار", onBack = { navController.popBackStack() })
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { scope.launch { runTests() } }, enabled = !running) { NovaText(if (running) "در حال اجرا..." else "اجرای آزمون") }
                Button(onClick = {
                    val report = results.joinToString("\n") { "${it.name}: ${if (it.passed) "PASS" else "FAIL"} - ${it.reason}" }
                    val i = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, report)
                    }
                    context.startActivity(Intent.createChooser(i, "اشتراک‌گذاری گزارش"))
                }, enabled = results.isNotEmpty()) { NovaText(androidx.compose.ui.res.stringResource(R.string.nova_label_44)) }
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(results) { r ->
                    Card(Modifier.fillMaxWidth().then(if (r.name == "Performance benchmark") Modifier.clickable { navController.navigate("perflab") } else Modifier)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            NovaText(if (r.passed) "PASS" else "FAIL", color = if (r.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                NovaText(r.name, style = MaterialTheme.typography.titleSmall)
                                NovaText(r.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
