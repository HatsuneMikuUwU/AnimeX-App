package com.uwu.animex.core.crash

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ABNORMAL_EXIT_REASONS =
    setOf(
        ApplicationExitInfo.REASON_CRASH_NATIVE,
        ApplicationExitInfo.REASON_LOW_MEMORY,
        ApplicationExitInfo.REASON_ANR,
        ApplicationExitInfo.REASON_SIGNALED,
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE,
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
        ApplicationExitInfo.REASON_DEPENDENCY_DIED,
    )

@RequiresApi(Build.VERSION_CODES.R)
fun Context.processExits(
    limit: Int = 10,
    pid: Int = 0,
): List<ApplicationExitInfo> =
    runCatching {
        val am = getSystemService(ActivityManager::class.java) ?: return emptyList()
        am.getHistoricalProcessExitReasons(packageName, pid, limit)
    }.getOrDefault(emptyList())

@get:RequiresApi(Build.VERSION_CODES.R)
val ApplicationExitInfo.isAbnormalExit: Boolean
    get() = reason in ABNORMAL_EXIT_REASONS

@RequiresApi(Build.VERSION_CODES.R)
fun ApplicationExitInfo.reasonLabel(): String =
    when (reason) {
        ApplicationExitInfo.REASON_CRASH -> "CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "NATIVE CRASH"
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW MEMORY (OOM)"
        ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED ($status)"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE RESOURCE USAGE"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INIT FAILURE"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY DIED"
        ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT SELF"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "USER REQUESTED"
        ApplicationExitInfo.REASON_USER_STOPPED -> "USER STOPPED"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION CHANGE"
        else -> "UNKNOWN ($reason)"
    }

@RequiresApi(Build.VERSION_CODES.R)
fun ApplicationExitInfo.describe(): String {
    val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US).format(Date(timestamp))
    val pssMb = pss / 1024L
    val rssMb = rss / 1024L
    return buildString {
        appendLine("Reason     : ${reasonLabel()} (code=$reason, status=$status)")
        appendLine("Process    : $processName (pid=$pid)")
        appendLine("Exit Time  : $dateStr")
        appendLine("Importance : $importance")
        appendLine("Memory     : PSS=${pssMb} MB, RSS=${rssMb} MB")
        if (!description.isNullOrBlank()) {
            appendLine("Details    : $description")
        }
    }
}
