package com.smsnova.messenger.ui.screens

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.dp
import com.smsnova.messenger.R
import com.smsnova.messenger.perf.BenchMath
import com.smsnova.messenger.perf.PerfBenchmark
import com.smsnova.messenger.perf.PerfFlags
import com.smsnova.messenger.perf.PerfTestController
import com.smsnova.messenger.perf.PerfLabState
import com.smsnova.messenger.perf.InAppLog
import com.smsnova.messenger.perf.PerfLabels
import com.smsnova.messenger.perf.PerfRecorder
import com.smsnova.messenger.perf.GpuBisect
import com.smsnova.messenger.perf.DrawTracker
import com.smsnova.messenger.perf.PerfReport
import com.smsnova.messenger.ui.designsystem.NovaText
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import com.smsnova.messenger.ui.designsystem.SettingsSwitchRow
import com.smsnova.messenger.ui.designsystem.overlay.NovaSnackbarHost
import com.smsnova.messenger.ui.theme.Col
import com.smsnova.messenger.ui.theme.RCS
import com.smsnova.messenger.util.NovaToast
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class FlagRow(@StringRes val label: Int, val isFlag: Boolean = true) {
    FLAT_ROWS(R.string.perf_flag_flat_rows),
    PLAIN_AVATARS(R.string.perf_flag_plain_avatars),
    PLAIN_TEXT(R.string.perf_flag_plain_text),
    NO_BACKDROP(R.string.perf_flag_no_backdrop),
    NO_TAB_ANIM(R.string.perf_flag_no_tab_anim),
    PREFETCH0(R.string.perf_flag_prefetch0, false),
    PREFETCH1(R.string.perf_flag_prefetch1, false),
    PREFETCH2(R.string.perf_flag_prefetch2, false),
    FREEZE(R.string.perf_flag_freeze),
    NO_SHADOWS(R.string.perf_flag_no_shadows),
    NO_RIPPLES(R.string.perf_flag_no_ripples),
    STATIC_HEADER(R.string.perf_flag_static_header),
    SINGLE_PAGE(R.string.perf_flag_single_page),
    SOFTWARE_OFFLOAD(R.string.perf_flag_software_offload),
    SIMPLE_NAV_TRANSITION(R.string.perf_flag_simple_nav),
}

@Composable
fun PerfLabScreen(navController: androidx.navigation.NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope {
        kotlinx.coroutines.CoroutineExceptionHandler { _, t ->
            try { InAppLog.log("LAB COROUTINE ERROR: " + (t.message ?: t.toString())) } catch (e: Exception) {}
            try { android.util.Log.e("SMSNova", "lab coroutine error", t) } catch (e: Exception) {}
        }
    }
    val activity = remember(context) { context.findActivity() }
    DisposableEffect(Unit) { onDispose { PerfFlags.reset() } }
    var recording by remember { mutableStateOf(PerfRecorder.recording) }
    var tick by remember { mutableStateOf(0) }
    var report by remember { mutableStateOf("") }
    var savedPath by remember { mutableStateOf<String?>(null) }
    var switches by remember { mutableStateOf(PerfFlags.summary()) }
    var bisectProgress by remember { mutableStateOf<String?>(null) }
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    val report30Label = "گزارش ۳۰ ثانیهٔ اخیر"
    val shareReportLabel = "اشتراک‌گذاری گزارش"
    val noReportLabel = "هنوز گزارشی نیست"

    LaunchedEffect(recording) {
        PerfLabState.recording = recording
        PerfLabState.switches = PerfFlags.summary()
        PerfRecorder.refreshCompilationStatus()
        while (recording) {
            tick++
            switches = PerfFlags.summary()
            PerfLabState.switches = switches
            delay(250)
        }
        tick++
    }

    fun buildReport(frames: List<com.smsnova.messenger.perf.PerfFrame> = PerfRecorder.framesSnapshot()): String {
        val gc = PerfRecorder.gc()
        val baselineBytes: Long = try {
            java.util.zip.ZipFile(context.applicationInfo.sourceDir).use { z ->
                z.getEntry("assets/dexopt/baseline.prof")?.size ?: -1L
            }
        } catch (e: Exception) {
            InAppLog.log("baseline.prof read failed: " + (e.message ?: e.toString()))
            android.util.Log.e("SMSNova", "baseline.prof read failed", e)
            -1L
        }
        val text = PerfReport.build(
            PerfReport.Input(
                device = Build.MANUFACTURER + " " + Build.MODEL + " / API " + Build.VERSION.SDK_INT,
                refreshHz = PerfRecorder.refreshHz,
                budgetMs = 1000.0 / PerfRecorder.refreshHz,
                startedAtMs = System.currentTimeMillis(),
                durationMs = PerfRecorder.durationMs(),
                frames = frames,
                recomps = PerfRecorder.recompSnapshot(),
                stacks = PerfRecorder.stackSnapshot(),
                gcStart = gc.first,
                gcEnd = gc.second,
                switches = PerfFlags.summary(),
                bench = PerfBenchmark.last,
                compilationStatus = PerfRecorder.compilationStatus,
                envInfo = com.smsnova.messenger.perf.EnvInfo.build(context),
                gpuBisectTable = com.smsnova.messenger.perf.GpuBisect.tableText(),
                idleTestFrames = com.smsnova.messenger.perf.GpuBisect.idleTestFrames,
                idleTestMaxFrameMs = com.smsnova.messenger.perf.GpuBisect.idleTestMaxFrameMs,
                overdrawEstimate = com.smsnova.messenger.perf.GpuBisect.overdrawEstimate,
                dragStartFrames = PerfRecorder.dragStartSnapshot(),
                pagesComposedBeforeDrag = PerfRecorder.pagesComposedBeforeDrag,
                baselineProfBytes = baselineBytes,
                gpuBisectNotRunReason = com.smsnova.messenger.perf.GpuBisect.notRunReason,
                idleNotRunReason = if (com.smsnova.messenger.perf.GpuBisect.idleTestFrames < 0) "idle test not started" else "",
                idleDrawCulprits = com.smsnova.messenger.perf.GpuBisect.idleCulprits,
                idleRecompCulprits = com.smsnova.messenger.perf.GpuBisect.idleRecompCulprits,
                benchNotRunReason = if (PerfBenchmark.last.isEmpty()) "benchmark not started" else "",
            ),
        )
        // save immediately to files/perf/last_report.txt
        try {
            val dir = context.filesDir.resolve("perf")
            dir.mkdirs()
            dir.resolve("last_report.txt").writeText(text)
            PerfLabState.lastReportPath = dir.resolve("last_report.txt").absolutePath
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "save last_report failed", e)
        }
        return text
    }

    // FrameGraph only computes and draws while PerfLab is the resumed screen.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val labResumed = lifecycleState == androidx.lifecycle.Lifecycle.State.RESUMED
    val graphFrames = remember(tick, labResumed) {
        if (labResumed) PerfRecorder.framesSnapshot().takeLast(120) else emptyList()
    }
    val budgetMs = 1000.0 / PerfRecorder.refreshHz

    androidx.compose.material3.Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { NovaSnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NovaTopBar(
                title = stringResource(R.string.perf_lab),
                subtitle = stringResource(R.string.perf_lab_sub),
                onBack = { navController.popBackStack() },
            )
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (bisectProgress != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            NovaText(bisectProgress!!, fontWeight = FontWeight.Bold)
                            OutlinedButton(onClick = { com.smsnova.messenger.perf.GpuBisect.cancelRequested = true }) {
                                NovaText(stringResource(R.string.cancel))
                            }
                        }
                    }
                }
                item {
                    val _labInstr = "اول آزمون بیسکت GPU را اجرا کنید و گزارش را به اشتراک بگذارید"; NovaText(_labInstr, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                item {
                    NovaText(
                        "بعد از هر نصب، دستور compile -m speed -f را اجرا کنید",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val a = activity
                                PerfTestController.navController = navController
                                if (a == null) {
                                    scope.launch { snackbar.showSnackbar(context.getString(R.string.perf_no_activity)) }
                                } else {
                                    val runner = PerfTestController.appScope ?: scope
                                    runner.launch {
                                        try {
                                            navController.popBackStack("conversations", false)
                                            var waited = 0
                                            while (PerfTestController.pagerState == null && waited < 3000) {
                                                kotlinx.coroutines.delay(50)
                                                waited += 50
                                            }
                                            val pager = PerfTestController.pagerState
                                            val list = PerfTestController.listState
                                            if (pager == null || list == null) {
                                                InAppLog.log("benchmark: pager/list not registered")
                                            } else {
                                                val target = object : PerfBenchmark.Target {
                                                    override fun currentPage(): Int = pager.currentPage
                                                    override fun offsetFraction(): Float = pager.currentPageOffsetFraction
                                                    override fun pageCount(): Int = PerfTestController.pageCount.coerceAtLeast(1)
                                                    override fun visibleRows(): Int = 0
                                                    override fun scrollOffset(): Int = list.firstVisibleItemIndex * 1000 + list.firstVisibleItemScrollOffset
                                                }
                                                PerfBenchmark.target = target
                                                PerfBenchmark.run(a, target)
                                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                                    snackbar.showSnackbar(context.getString(R.string.perf_bench_done))
                                                }
                                            }
                                        } catch (e: kotlinx.coroutines.CancellationException) {
                                            InAppLog.log("benchmark cancelled: " + (e.message ?: e.toString()))
                                            throw e
                                        } catch (e: Exception) {
                                            InAppLog.log("benchmark launch error: " + (e.message ?: e.toString()))
                                            android.util.Log.e("SMSNova", "benchmark launch error", e)
                                        }
                                    }
                                }
                            },
                        ) { val t = "۱) اجرای آزمون سوایپ"; NovaText(t) }
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val a = activity
                                if (a == null) {
                                    scope.launch { snackbar.showSnackbar(context.getString(R.string.perf_no_activity)) }
                                } else {
                                    report = ""
                                    savedPath = null
                                    PerfRecorder.start(a)
                                    recording = true
                                    PerfLabState.recording = true
                                    PerfLabels.set(PerfLabels.IDLE)
                                }
                            },
                        ) { val t = "۲) ضبط لگ هنگام استفاده واقعی"; NovaText(t) }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            modifier = Modifier.weight(1f),
                            enabled = !GpuBisect.running,
                            onClick = {
                                val a = activity
                                if (a == null) {
                                    scope.launch { snackbar.showSnackbar(context.getString(R.string.perf_no_activity)) }
                                } else {
                                    bisectProgress = "کانفیگ 1 از 14 ..."
                                    GpuBisect.progress = bisectProgress!!
                                    val runner = PerfTestController.appScope ?: scope
                                    runner.launch {
                                        try {
                                            navController.navigate("conversations")
                                            delay(1000)
                                            GpuBisect.run(a) { p ->
                                                GpuBisect.progress = p
                                                bisectProgress = p
                                                InAppLog.log(p)
                                            }
                                        } catch (e: kotlinx.coroutines.CancellationException) {
                                            GpuBisect.notRunReason = "CANCELLED: " + (e.message ?: "scope cancelled")
                                            InAppLog.log("GpuBisect cancelled: " + (e.message ?: e.toString()))
                                            throw e
                                        } catch (e: Exception) {
                                            InAppLog.log("GpuBisect launch error: " + (e.message ?: e.toString()))
                                            android.util.Log.e("SMSNova", "GpuBisect launch error", e)
                                        } finally {
                                            bisectProgress = null
                                            GpuBisect.progress = ""
                                            report = GpuBisect.tableText()
                                            if (report.isBlank() && GpuBisect.notRunReason.isNotBlank()) report = GpuBisect.notRunReason
                                            try { navController.popBackStack("perflab", false) } catch (e: Exception) {
                                                InAppLog.log("popBackStack failed: " + (e.message ?: e.toString()))
                                            }
                                        }
                                    }
                                }
                            },
                        ) { val t = "بیسکت خودکار GPU"; NovaText(t) }
                        OutlinedButton(
                            enabled = !GpuBisect.running,
                            onClick = {
                                val a = activity
                                if (a == null) {
                                    scope.launch { snackbar.showSnackbar(context.getString(R.string.perf_no_activity)) }
                                } else {
                                    val runner = PerfTestController.appScope ?: scope
                                    runner.launch {
                                        try {
                                            DrawTracker.reset()
                                            GpuBisect.idleTest(a)
                                        } catch (e: kotlinx.coroutines.CancellationException) {
                                            InAppLog.log("idleTest cancelled: " + (e.message ?: e.toString()))
                                            throw e
                                        } catch (e: Exception) {
                                            InAppLog.log("idleTest error: " + (e.message ?: e.toString()))
                                            android.util.Log.e("SMSNova", "idleTest error", e)
                                        }
                                        report = "idle frames in 5s: " + GpuBisect.idleTestFrames + "\n" +
                                            "max idle frame: " + GpuBisect.idleTestMaxFrameMs + " ms\n" +
                                            DrawTracker.snapshot().entries.sortedByDescending { it.value }
                                                .joinToString("\n") { it.key + ": " + it.value }
                                    }
                                }
                            },
                        ) { val t = "آزمون بیکاری ۵ ثانیه"; NovaText(t) }
                    }
                }
                if (labResumed) {
                    item {
                        FrameGraph(frames = graphFrames, budgetMs = budgetMs)
                    }
                }
                item {
                    NovaText(
                        PerfReport.headline(PerfRecorder.framesSnapshot(), budgetMs),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !recording,
                            onClick = {
                                val a = activity
                                if (a == null) {
                                    scope.launch { snackbar.showSnackbar(context.getString(R.string.perf_no_activity)) }
                                } else {
                                    report = ""
                                    savedPath = null
                                    PerfRecorder.start(a)
                                    recording = true
                                    PerfLabState.recording = true
                                    PerfLabels.set(PerfLabels.IDLE)
                                }
                            },
                        ) { NovaText(stringResource(R.string.perf_start)) }
                        OutlinedButton(
                            enabled = recording,
                            onClick = {
                                PerfRecorder.stop()
                                recording = false
                                PerfLabState.recording = false
                                scope.launch(kotlinx.coroutines.Dispatchers.Default) {
                                    val r = buildReport()
                                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { report = r }
                                }
                            },
                        ) { NovaText(stringResource(R.string.perf_stop)) }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            PerfFlags.reset()
                            switches = PerfFlags.summary()
                        }) { NovaText(stringResource(R.string.perf_reset)) }
                        TextButton(onClick = {
                            val a = activity ?: return@TextButton
                            PerfTestController.navController = navController
                            val runner = PerfTestController.appScope ?: scope
                            runner.launch {
                                try {
                                    navController.popBackStack("conversations", false)
                                    var waited = 0
                                    while (PerfTestController.pagerState == null && waited < 3000) {
                                        kotlinx.coroutines.delay(50)
                                        waited += 50
                                    }
                                    val pager = PerfTestController.pagerState
                                    val list = PerfTestController.listState
                                    if (pager == null || list == null) {
                                        InAppLog.log("benchmark: pager/list not registered")
                                    } else {
                                        val target = object : PerfBenchmark.Target {
                                            override fun currentPage(): Int = pager.currentPage
                                            override fun offsetFraction(): Float = pager.currentPageOffsetFraction
                                            override fun pageCount(): Int = PerfTestController.pageCount.coerceAtLeast(1)
                                            override fun visibleRows(): Int = 0
                                            override fun scrollOffset(): Int = list.firstVisibleItemIndex * 1000 + list.firstVisibleItemScrollOffset
                                        }
                                        PerfBenchmark.target = target
                                        PerfBenchmark.run(a, target)
                                    }
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    InAppLog.log("benchmark cancelled: " + (e.message ?: e.toString()))
                                    throw e
                                } catch (e: Exception) {
                                    InAppLog.log("benchmark launch error: " + (e.message ?: e.toString()))
                                }
                            }
                        }) { NovaText(stringResource(R.string.perf_run_bench)) }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            scope.launch(kotlinx.coroutines.Dispatchers.Default) {
                                val r = buildReport(PerfRecorder.rollingSnapshot())
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { report = r }
                            }
                        }) { NovaText(report30Label) }
                        Button(
                            enabled = report.isNotBlank(),
                            onClick = {
                                // share via FileProvider
                                try {
                                    val dir = context.filesDir.resolve("perf")
                                    dir.mkdirs()
                                    val file = dir.resolve("last_report.txt")
                                    if (!file.exists()) file.writeText(report)
                                    val uri = androidx.core.content.FileProvider.getUriForFile(
                                        context,
                                        context.packageName + ".fileprovider",
                                        file,
                                    )
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(send, "اشتراک‌گذاری"))
                                } catch (e: Exception) {
                                    android.util.Log.e("SMSNova", "share report failed", e)
                                }
                            },
                        ) { NovaText(if (report.isBlank()) noReportLabel else shareReportLabel) }
                    }
                }
                item {
                    val label = if (recording) stringResource(R.string.perf_recording) else stringResource(R.string.perf_idle)
                    NovaText(
                        label + "  " + PerfReport.headline(PerfRecorder.framesSnapshot(), budgetMs),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                item { PerfSectionTitle(stringResource(R.string.perf_switch_state)) }
                item {
                    NovaText(
                        switches,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item { PerfSectionTitle(stringResource(R.string.perf_switches)) }
                items(FlagRow.entries.size) { index ->
                    val row = FlagRow.entries[index]
                    SwitchRow(row) { switches = PerfFlags.summary() }
                }
                item { PerfSectionTitle(stringResource(R.string.perf_bench_result)) }
                item {
                    if (PerfBenchmark.last.isEmpty()) {
                        NovaText(
                            stringResource(R.string.perf_bench_none),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PerfBenchmark.last.forEach { line ->
                                NovaText(
                                    line.scenario + ": " + line.verdict,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                NovaText(
                                    line.detail,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                item { PerfSectionTitle(stringResource(R.string.perf_report)) }
                item {
                    if (report.isBlank()) {
                        NovaText(
                            stringResource(R.string.perf_no_data),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            NovaText(
                                report,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = report.isNotBlank(),
                            onClick = {
                                try {
                                    val dir = context.filesDir.resolve("perf")
                                    dir.mkdirs()
                                    val file = dir.resolve("last_report.txt")
                                    file.writeText(report)
                                    val uri = androidx.core.content.FileProvider.getUriForFile(
                                        context, context.packageName + ".fileprovider", file)
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(send, context.getString(R.string.perf_share)))
                                } catch (e: Exception) {
                                    android.util.Log.e("SMSNova", "share failed", e)
                                }
                            },
                        ) { NovaText(stringResource(R.string.perf_share)) }
                        OutlinedButton(
                            enabled = report.isNotBlank(),
                            onClick = {
                                savedPath = saveToDownloads(context, report)
                                scope.launch {
                                    snackbar.showSnackbar(
                                        if (savedPath != null) context.getString(R.string.perf_saved, savedPath)
                                        else context.getString(R.string.perf_save_failed),
                                    )
                                }
                            },
                        ) { NovaText(stringResource(R.string.perf_save)) }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun PerfSectionTitle(text: String) {
    NovaText(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
}

@Composable
private fun SwitchRow(row: FlagRow, onChange: () -> Unit) {
    val label = stringResource(row.label)
    if (row == FlagRow.PREFETCH0 || row == FlagRow.PREFETCH1 || row == FlagRow.PREFETCH2) {
        val value = when (row) {
            FlagRow.PREFETCH0 -> 0
            FlagRow.PREFETCH1 -> 1
            else -> 2
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NovaText(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = {
                PerfFlags.prefetch = value
                onChange()
            }) {
                NovaText(if (PerfFlags.prefetch == value) "● " + value else value.toString())
            }
        }
        return
    }
    val checked = when (row) {
        FlagRow.FLAT_ROWS -> PerfFlags.flatRows
        FlagRow.PLAIN_AVATARS -> PerfFlags.plainAvatars
        FlagRow.PLAIN_TEXT -> PerfFlags.plainText
        FlagRow.NO_BACKDROP -> PerfFlags.noBackdrop
        FlagRow.NO_TAB_ANIM -> PerfFlags.noTabAnim
        FlagRow.FREEZE -> PerfFlags.freezeDataDuringDrag
        FlagRow.NO_SHADOWS -> PerfFlags.noShadowsBorders
        FlagRow.NO_RIPPLES -> PerfFlags.noRipples
        FlagRow.STATIC_HEADER -> PerfFlags.staticHeader
        FlagRow.SINGLE_PAGE -> PerfFlags.singlePage
        FlagRow.SOFTWARE_OFFLOAD -> PerfFlags.softwareOffload
        FlagRow.SIMPLE_NAV_TRANSITION -> PerfFlags.simpleNavTransition
        else -> false
    }
    SettingsSwitchRow(
        title = label,
        checked = checked,
        onCheckedChange = { v ->
            when (row) {
                FlagRow.FLAT_ROWS -> PerfFlags.flatRows = v
                FlagRow.PLAIN_AVATARS -> PerfFlags.plainAvatars = v
                FlagRow.PLAIN_TEXT -> PerfFlags.plainText = v
                FlagRow.NO_BACKDROP -> PerfFlags.noBackdrop = v
                FlagRow.NO_TAB_ANIM -> PerfFlags.noTabAnim = v
                FlagRow.FREEZE -> PerfFlags.freezeDataDuringDrag = v
                FlagRow.NO_SHADOWS -> PerfFlags.noShadowsBorders = v
                FlagRow.NO_RIPPLES -> PerfFlags.noRipples = v
                FlagRow.STATIC_HEADER -> PerfFlags.staticHeader = v
                FlagRow.SINGLE_PAGE -> PerfFlags.singlePage = v
                FlagRow.SOFTWARE_OFFLOAD -> PerfFlags.softwareOffload = v
                FlagRow.SIMPLE_NAV_TRANSITION -> PerfFlags.simpleNavTransition = v
                else -> Unit
            }
            onChange()
        },
    )
}

/** Last 120 frames as bars; the line marks one refresh budget. */
@Composable
private fun FrameGraph(frames: List<com.smsnova.messenger.perf.PerfFrame>, budgetMs: Double) {
    val barColor = MaterialTheme.colorScheme.primary
    val slowColor = MaterialTheme.colorScheme.error
    val lineColor = MaterialTheme.colorScheme.outline
    val surface = MaterialTheme.colorScheme.surfaceContainerLow
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(120.dp)
            .padding(vertical = 4.dp),
    ) {
        drawRect(color = surface, size = size)
        if (frames.isEmpty()) return@Canvas
        val slot = size.width / 120f
        val maxMs = budgetMs * 4
        val lineY = size.height - (budgetMs / maxMs * size.height).toFloat()
        drawLine(color = lineColor, start = Offset(0f, lineY), end = Offset(size.width, lineY), strokeWidth = 1f)
        frames.forEachIndexed { index, frame ->
            val ms = frame.totalNs / 1_000_000.0
            val h = (ms / maxMs * size.height).toFloat().coerceIn(1f, size.height)
            val color = if (ms > budgetMs * 1.05) slowColor else barColor
            drawRect(
                color = if (frame.label == PerfLabels.TAB_SWIPE_DRAG) color else color.copy(alpha = 0.55f),
                topLeft = Offset(index * slot, size.height - h),
                size = Size(slot * 0.8f, h),
            )
        }
    }
}

private fun Context.findActivity(): android.app.Activity? {
    var ctx: Context? = this
    while (ctx is android.content.ContextWrapper) {
        if (ctx is android.app.Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/** Writes the report to the public Downloads folder and returns its description. */
private fun saveToDownloads(context: Context, report: String): String? {
    val name = "smsnova-perf-" + System.currentTimeMillis() + ".txt"
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri: Uri? = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri == null) return null
            context.contentResolver.openOutputStream(uri)?.use { it.write(report.toByteArray()) }
            "Downloads/" + name
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            val file = java.io.File(dir, name)
            file.writeText(report)
            file.absolutePath
        }
    } catch (e: Exception) {
        android.util.Log.e("SMSNova", "save report failed", e)
        null
    }
}
