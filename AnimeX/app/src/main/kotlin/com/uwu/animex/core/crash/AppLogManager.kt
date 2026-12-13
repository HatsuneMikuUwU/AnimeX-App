package com.uwu.animex.core.crash

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Process
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Standard Android Logcat priorities ordered from lowest to highest:
 * V (Verbose) < D (Debug) < I (Info) < W (Warning) < E (Error) < F (Fatal).
 */
enum class LogLevel(
    val code: String,
) {
    VERBOSE("V"),
    DEBUG("D"),
    INFO("I"),
    WARN("W"),
    ERROR("E"),
    FATAL("F"),
    ;

    companion object {
        fun fromCode(code: String): LogLevel =
            when (code.uppercase(Locale.US)) {
                "F", "A" -> FATAL
                "E" -> ERROR
                "W" -> WARN
                "I" -> INFO
                "D" -> DEBUG
                else -> VERBOSE
            }
    }
}

data class AppLogEntry(
    val id: Long,
    val timestamp: Long,
    val timeText: String,
    val level: LogLevel,
    val tag: String,
    val message: String,
)

/**
 * Global live log collector aligned with Android's official `logcat` CLI specification:
 * - Reads `default` buffers (`main`, `system`, `crash`) scoped to `--pid=<myPid>`
 * - Uses `-v threadtime -v printable` (with OS-version fallback)
 * - Supports persistent pause/resume: pausing destroys the `logcat` subprocess to save battery
 */
object AppLogManager {
    private const val MAX_ENTRIES = 500
    private const val PREF_FILE = "animex_live_log"
    private const val KEY_PAUSED = "paused"

    private val initialized = AtomicBoolean(false)
    private val seq = AtomicLong(0L)
    private val lock = Any()
    private val buffer = ArrayDeque<AppLogEntry>(MAX_ENTRIES)

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var activeProcess: java.lang.Process? = null

    @Volatile
    private var streamGeneration = 0L

    // Matches threadtime format: "12-12 16:23:34.412  7960  8122 I TagName : message"
    private val threadtimeRegex =
        Regex("""^\d{2}-\d{2}\s+(\d{2}:\d{2}:\d{2}\.\d{3})\s+\d+\s+\d+\s+([VDIWEFA])\s+([^:]+?)\s*:\s*(.*)$""")
    private val secretRegex =
        Regex("""(?i)(bearer\s+[A-Za-z0-9._\-]+|(?:token|api_?key|secret|password|auth)=[^&\s,]+)""")

    private val _entries = MutableStateFlow<List<AppLogEntry>>(emptyList())
    val entries: StateFlow<List<AppLogEntry>> = _entries.asStateFlow()

    private val _paused = MutableStateFlow(false)
    val paused: StateFlow<Boolean> = _paused.asStateFlow()

    fun start(application: Application) {
        if (!initialized.compareAndSet(false, true)) return
        val p = application.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        prefs = p
        val initiallyPaused = p.getBoolean(KEY_PAUSED, false)
        _paused.value = initiallyPaused

        application.registerActivityLifecycleCallbacks(
            object : Application.ActivityLifecycleCallbacks {
                override fun onActivityCreated(
                    activity: Activity,
                    savedInstanceState: Bundle?,
                ) {
                    if (!_paused.value) Log.i("Activity", "onCreate: ${activity.javaClass.simpleName}")
                }

                override fun onActivityResumed(activity: Activity) {
                    if (!_paused.value) Log.i("Activity", "onResume: ${activity.javaClass.simpleName}")
                }

                override fun onActivityPaused(activity: Activity) {
                    if (!_paused.value) Log.i("Activity", "onPause: ${activity.javaClass.simpleName}")
                }

                override fun onActivityDestroyed(activity: Activity) {
                    if (!_paused.value) Log.i("Activity", "onDestroy: ${activity.javaClass.simpleName}")
                }

                override fun onActivityStarted(activity: Activity) = Unit

                override fun onActivityStopped(activity: Activity) = Unit

                override fun onActivitySaveInstanceState(
                    activity: Activity,
                    outState: Bundle,
                ) = Unit
            },
        )

        if (!initiallyPaused) {
            startStreamLocked()
        }
    }

    fun setPaused(value: Boolean) {
        synchronized(lock) {
            if (_paused.value == value) return
            _paused.value = value
            prefs?.edit()?.putBoolean(KEY_PAUSED, value)?.apply()
            if (value) {
                stopStreamLocked()
            } else {
                startStreamLocked()
            }
        }
    }

    fun togglePaused() = setPaused(!_paused.value)

    private fun startStreamLocked() {
        stopStreamLocked()
        val gen = ++streamGeneration
        val pid = Process.myPid().toString()
        Thread(
            {
                runLogcatWithFallback(pid, gen)
            },
            "AnimeX-Logcat-$gen",
        ).apply {
            isDaemon = true
            start()
        }
    }

    private fun stopStreamLocked() {
        streamGeneration++
        val proc = activeProcess
        activeProcess = null
        try {
            proc?.destroy()
        } catch (_: Exception) {
        }
    }

    private fun runLogcatWithFallback(
        pid: String,
        gen: Long,
    ) {
        val commands =
            listOf(
                listOf(
                    "logcat",
                    "-b",
                    "main,system,crash",
                    "-v",
                    "threadtime",
                    "-v",
                    "printable",
                    "--pid=$pid",
                    "-T",
                    "100",
                    "*:V",
                ),
                listOf("logcat", "-b", "default", "-v", "threadtime", "--pid=$pid", "*:V"),
                listOf("logcat", "-v", "threadtime", "--pid=$pid"),
            )

        for (cmd in commands) {
            if (_paused.value || streamGeneration != gen) return
            var process: java.lang.Process? = null
            var sawLine = false
            try {
                process = ProcessBuilder(cmd).redirectErrorStream(true).start()
                synchronized(lock) {
                    if (_paused.value || streamGeneration != gen) {
                        process.destroy()
                        return
                    }
                    activeProcess = process
                }
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    var line = reader.readLine()
                    while (line != null && !_paused.value && streamGeneration == gen) {
                        sawLine = true
                        parseAndAppend(line)
                        line = reader.readLine()
                    }
                }
                val exitCode = runCatching { process.waitFor() }.getOrDefault(-1)
                if (exitCode == 0 || sawLine || _paused.value || streamGeneration != gen) return
            } catch (_: Exception) {
                if (_paused.value || streamGeneration != gen) return
            } finally {
                synchronized(lock) {
                    if (activeProcess === process) {
                        activeProcess = null
                    }
                }
                try {
                    process?.destroy()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun parseAndAppend(raw: String) {
        if (_paused.value || raw.isBlank() || raw.startsWith("--------- beginning of")) return
        val match = threadtimeRegex.matchEntire(raw)
        if (match != null) {
            val time = match.groupValues[1]
            val level = LogLevel.fromCode(match.groupValues[2])
            val tag = match.groupValues[3].trim()
            val msg = redact(match.groupValues[4])
            append(time, level, tag, msg)
        } else {
            appendInternal(LogLevel.DEBUG, "Logcat", redact(raw))
        }
    }

    private fun redact(text: String): String =
        secretRegex.replace(text) { m ->
            val v = m.value
            val eq = v.indexOf('=')
            when {
                eq >= 0 -> v.substring(0, eq + 1) + "***"
                v.lowercase(Locale.US).startsWith("bearer ") -> "Bearer ***"
                else -> "***"
            }
        }

    private fun appendInternal(
        level: LogLevel,
        tag: String,
        message: String,
    ) {
        val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        append(time, level, tag, message)
    }

    private fun append(
        timeText: String,
        level: LogLevel,
        tag: String,
        message: String,
    ) {
        val entry =
            AppLogEntry(
                id = seq.incrementAndGet(),
                timestamp = System.currentTimeMillis(),
                timeText = timeText,
                level = level,
                tag = tag,
                message = message,
            )
        val snapshot =
            synchronized(lock) {
                if (_paused.value) return
                if (buffer.size >= MAX_ENTRIES) {
                    buffer.removeLast()
                }
                buffer.addFirst(entry)
                buffer.toList()
            }
        _entries.value = snapshot
    }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
        }
        _entries.value = emptyList()
    }

    fun recentBreadcrumbs(limit: Int = 40): List<AppLogEntry> =
        synchronized(lock) {
            buffer.take(limit).asReversed()
        }

    fun formatLine(entry: AppLogEntry): String = "${entry.timeText} ${entry.level.code}/${entry.tag}: ${entry.message}"

    fun exportText(list: List<AppLogEntry> = _entries.value): String =
        list.asReversed().joinToString("\n") { formatLine(it) }
}
