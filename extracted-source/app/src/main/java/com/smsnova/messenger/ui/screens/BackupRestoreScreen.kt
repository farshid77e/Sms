package com.smsnova.messenger.ui.screens

import com.smsnova.messenger.ui.designsystem.NovaText

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.smsnova.messenger.R
import com.smsnova.messenger.SMSNovaApp
import com.smsnova.messenger.ui.designsystem.SettingsCard
import com.smsnova.messenger.ui.designsystem.NovaTile
import com.smsnova.messenger.ui.designsystem.NovaTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            withContext(Dispatchers.IO) {
                try {
                    val database = (context.applicationContext as SMSNovaApp).database
                    // Include committed WAL data in the backup rather than copying only the main DB file.
                    database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { cursor ->
                        if (cursor.moveToFirst() && cursor.getInt(0) != 0) {
                            throw IllegalStateException("Database checkpoint is busy; retry the backup")
                        }
                    }
                    val dbFile = context.getDatabasePath("smsnova.db")
                    val output = context.contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException("Unable to open backup destination")
                    output.use { out ->
                        ZipOutputStream(out).use { zos ->
                            FileInputStream(dbFile).use { fis ->
                                zos.putNextEntry(ZipEntry("smsnova.db"))
                                fis.copyTo(zos)
                                zos.closeEntry()
                            }
                        }
                    }
                    status = context.getString(R.string.backup_created)
                } catch (e: Exception) {
                    status = context.getString(R.string.backup_failed, e.message ?: "")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            withContext(Dispatchers.IO) {
                try {
                    val dbFile = context.getDatabasePath("smsnova.db")
                    val tmp = java.io.File(context.cacheDir, "restore_tmp.db")
                    tmp.delete()
                    var found = false
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        ZipInputStream(input).use { zis ->
                            var entry = zis.nextEntry
                            while (entry != null) {
                                if (entry.name == "smsnova.db") {
                                    FileOutputStream(tmp).use { fos -> zis.copyTo(fos) }
                                    found = true
                                }
                                zis.closeEntry()
                                entry = zis.nextEntry
                            }
                        }
                    }
                    if (!found) throw IllegalStateException("smsnova.db not found in backup")
                    // Validate the backup before touching the live database.
                    val ver = android.database.sqlite.SQLiteDatabase.openDatabase(
                        tmp.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY
                    ).use { it.version }
                    if (ver < 4 || ver > 12) throw IllegalStateException("unsupported backup version $ver")
                    // Close the live DB so Room does not keep a stale schema, drop WAL/SHM leftovers,
                    // swap the file, then restart the process so Room migrates the restored file on open.
                    try { (context.applicationContext as? com.smsnova.messenger.SMSNovaApp)?.database?.close() } catch (_: Exception) {}
                    java.io.File(dbFile.path + "-wal").delete()
                    java.io.File(dbFile.path + "-shm").delete()
                    java.io.File(dbFile.path + "-journal").delete()
                    tmp.copyTo(dbFile, overwrite = true)
                    tmp.delete()
                    withContext(Dispatchers.Main) {
                        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
                        launch?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        if (launch != null) context.startActivity(launch)
                        android.os.Process.killProcess(android.os.Process.myPid())
                    }
                    status = context.getString(R.string.restore_done)
                } catch (e: Exception) {
                    status = context.getString(R.string.restore_failed, e.message ?: "")
                }
            }
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NovaTopBar(
                title = stringResource(R.string.backup_restore),
                subtitle = stringResource(R.string.backup_subtitle),
                onBack = { navController.popBackStack() },
            )
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                com.smsnova.messenger.ui.designsystem.SettingsCard(onClick = { exportLauncher.launch("smsnova-backup.zip") }) {
                    Row(
                        Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NovaTile(androidx.compose.ui.res.painterResource(R.drawable.ic_backup), index = 1, size = 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            NovaText(stringResource(R.string.export_backup), style = MaterialTheme.typography.titleMedium)
                            NovaText(
                                stringResource(R.string.export_backup_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                com.smsnova.messenger.ui.designsystem.SettingsCard(onClick = { importLauncher.launch(arrayOf("application/zip", "*/*")) }) {
                    Row(
                        Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NovaTile(androidx.compose.ui.res.painterResource(R.drawable.ic_restore), index = 4, size = 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            NovaText(stringResource(R.string.import_backup), style = MaterialTheme.typography.titleMedium)
                            NovaText(
                                stringResource(R.string.import_backup_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (status.isNotBlank()) {
                    NovaText(
                        status,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(4.dp))
                NovaText(
                    stringResource(R.string.restart_after_restore),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
