package com.uwu.animex.core.crash

import android.app.ActivityManager
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.util.Log
import androidx.core.content.FileProvider
import com.uwu.animex.BuildConfig
import com.uwu.animex.ui.crash.CrashActivity
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

data class CrashLogEntry(
    val file: File,
    val timestamp: Long,
    val summary: String,
)

object CrashLogManager {
    private const val TAG = "CrashLogManager"
    private const val CRASH_DIR = "crash_logs"
    private const val CRASH_PROCESS_SUFFIX = ":crash"
    private const val MAX_LOGS = 15
    private const val PREF_FILE = "animex_crash_guard"
    private const val KEY_LAST_CRASH_MS = "last_crash_ms"
    private const val KEY_LAST_EXIT_TS = "last_recorded_exit_ts"
    private const val CRASH_LOOP_WINDOW_MS = 2_500L

    @Volatile
    private var installed = false

    private val exitRecordLock = Any()

    fun isCrashProcess(context: Context): Boolean {
        val processName =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                Application.getProcessName()
            } else {
                val pid = Process.myPid()
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                am?.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName
            }
        return processName?.endsWith(CRASH_PROCESS_SUFFIX) == true
    }

    fun install(context: Context) {
        if (installed || isCrashProcess(context)) return
        installed = true
        val appContext = context.applicationContext
        Thread({ val _ = runCatching { recordAbnormalExits(appContext) } }, "animex-exit-audit").apply {
            isDaemon = true
            start()
        }
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val savedFile = runCatching { saveCrashLog(appContext, thread, throwable) }.getOrNull()
            val now = System.currentTimeMillis()
            val prefs = appContext.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
            val lastCrash = prefs.getLong(KEY_LAST_CRASH_MS, 0L)
            prefs.edit().putLong(KEY_LAST_CRASH_MS, now).commit()

            val inCrashLoop = (now - lastCrash) in 0L..CRASH_LOOP_WINDOW_MS
            if (!inCrashLoop) {
                val launched =
                    runCatching {
                        val intent =
                            Intent(appContext, CrashActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                if (savedFile != null) {
                                    putExtra(CrashActivity.EXTRA_LOG_PATH, savedFile.absolutePath)
                                } else {
                                    putExtra(CrashActivity.EXTRA_LOG_TEXT, buildReport(thread, throwable))
                                }
                            }
                        appContext.startActivity(intent)
                        true
                    }.getOrDefault(false)

                if (launched) {
                    Process.killProcess(Process.myPid())
                    exitProcess(10)
                }
            }

            if (previousHandler != null) {
                previousHandler.uncaughtException(thread, throwable)
            } else {
                Process.killProcess(Process.myPid())
                exitProcess(10)
            }
        }
    }

    fun buildReport(
        thread: Thread,
        throwable: Throwable,
        timestampMs: Long = System.currentTimeMillis(),
    ): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US).format(Date(timestampMs))
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val stackTrace = sw.toString().ifBlank { Log.getStackTraceString(throwable) }
        val abis = Build.SUPPORTED_ABIS.joinToString(", ")

        return buildString {
            appendLine("=== AnimeX Crash Report ===")
            appendLine("Time      : $dateStr")
            appendLine(
                "App       : ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) [${BuildConfig.BUILD_TYPE}]",
            )
            appendLine("Package   : ${BuildConfig.APPLICATION_ID}")
            appendLine("Android   : ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device    : ${Build.MANUFACTURER} ${Build.MODEL} (${Build.BRAND})")
            appendLine("ABIs      : $abis")
            @Suppress("DEPRECATION")
            val threadId = thread.id
            appendLine("Thread    : ${thread.name} (id=$threadId)")
            appendLine()
            appendLine("--- Stack Trace ---")
            append(stackTrace)
            val crumbs = AppLogManager.recentBreadcrumbs(40)
            if (crumbs.isNotEmpty()) {
                appendLine()
                appendLine("--- Recent Activity (${crumbs.size}) ---")
                crumbs.forEach { appendLine(AppLogManager.formatLine(it)) }
            }
        }
    }

    fun saveCrashLog(
        context: Context,
        thread: Thread,
        throwable: Throwable,
    ): File {
        val now = System.currentTimeMillis()
        val dir = crashDir(context).apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(now))
        val file = File(dir, "crash_$stamp.log")
        file.writeText(buildReport(thread, throwable, now), Charsets.UTF_8)
        pruneOldLogs(dir)
        Log.e(TAG, "Saved crash log to ${file.absolutePath}", throwable)
        return file
    }

    fun recordAbnormalExits(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        synchronized(exitRecordLock) {
            val appContext = context.applicationContext
            val prefs = appContext.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
            val lastRecorded = prefs.getLong(KEY_LAST_EXIT_TS, 0L)
            val abnormal =
                appContext
                    .processExits(limit = 10)
                    .filter { it.isAbnormalExit && it.timestamp > lastRecorded }
                    .sortedBy { it.timestamp }
            if (abnormal.isEmpty()) return

            val dir = crashDir(appContext).apply { mkdirs() }
            val fmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
            val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US)
            val abis = Build.SUPPORTED_ABIS.joinToString(", ")
            var newest = lastRecorded

            abnormal.forEach { info ->
                val ts = info.timestamp
                if (ts > newest) newest = ts
                val stamp = fmt.format(Date(ts))
                val file = File(dir, "exit_${stamp}_${info.pid}.log")
                val summaryLine =
                    buildString {
                        append("Process Exit: ${info.reasonLabel()}")
                        val desc = info.description?.trim()
                        if (!desc.isNullOrEmpty()) append(" — $desc")
                    }
                val report =
                    buildString {
                        appendLine("=== AnimeX Process Exit Report ===")
                        appendLine("Time      : ${dateFmt.format(Date(ts))}")
                        appendLine(
                            "App       : ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) [${BuildConfig.BUILD_TYPE}]",
                        )
                        appendLine("Package   : ${BuildConfig.APPLICATION_ID}")
                        appendLine("Android   : ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                        appendLine("Device    : ${Build.MANUFACTURER} ${Build.MODEL} (${Build.BRAND})")
                        appendLine("ABIs      : $abis")
                        appendLine()
                        appendLine("--- Stack Trace ---")
                        appendLine(summaryLine)
                        appendLine()
                        appendLine("--- Process Exit Info ---")
                        append(info.describe())
                    }
                val _ = runCatching {
                    file.writeText(report, Charsets.UTF_8)
                    file.setLastModified(ts)
                }
            }
            prefs.edit().putLong(KEY_LAST_EXIT_TS, newest).apply()
            pruneOldLogs(dir)
        }
    }

    fun listLogs(context: Context): List<CrashLogEntry> {
        val _ = runCatching { recordAbnormalExits(context) }
        val dir = crashDir(context)
        if (!dir.isDirectory) return emptyList()
        return dir
            .listFiles { f -> f.isFile && f.name.endsWith(".log") }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                CrashLogEntry(
                    file = file,
                    timestamp = file.lastModified(),
                    summary = extractSummary(file),
                )
            }.orEmpty()
    }

    fun readLog(file: File): String = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")

    fun deleteLog(file: File): Boolean = runCatching { file.delete() }.getOrDefault(false)

    fun clearAll(context: Context) {
        val dir = crashDir(context)
        if (!dir.isDirectory) return
        dir.listFiles()?.forEach { file ->
            try {
                file.delete()
            } catch (_: Exception) {
            }
        }
    }

    fun copyToClipboard(
        context: Context,
        text: String,
    ) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("AnimeX Crash Log", text))
    }

    fun createShareIntent(
        context: Context,
        file: File?,
        fallbackText: String,
    ): Intent {
        if (file != null && file.exists()) {
            val uri =
                runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }.getOrNull()
            if (uri != null) {
                return Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "AnimeX Crash Log (${file.name})")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "AnimeX Crash Log")
            putExtra(Intent.EXTRA_TEXT, fallbackText)
        }
    }

    private fun crashDir(context: Context): File = File(context.filesDir, CRASH_DIR)

    private fun pruneOldLogs(dir: File) {
        val files =
            dir
                .listFiles { f -> f.isFile && f.name.endsWith(".log") }
                ?.sortedByDescending { it.lastModified() }
                ?: return
        if (files.size > MAX_LOGS) {
            files.drop(MAX_LOGS).forEach { file ->
                try {
                    file.delete()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun extractSummary(file: File): String =
        runCatching {
            file.useLines { lines ->
                var afterMarker = false
                for (line in lines) {
                    if (line.startsWith("--- Stack Trace ---")) {
                        afterMarker = true
                        continue
                    }
                    if (afterMarker && line.isNotBlank()) {
                        return@useLines line.trim()
                    }
                }
                file.name
            }
        }.getOrDefault(file.name)
}
