package com.uwu.animex.data.history

import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ProfileHistoryItem(
    val key: String,
    val mediaId: Int?,
    val title: String,
    val action: String,
    val time: String,
    val group: String,
    val url: String? = null,
)

data class ProfileHistoryState(
    val items: List<ProfileHistoryItem> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val loaded: Boolean = false,
)

val HISTORY_TODAY: String
    get() = AppStrings.get(R.string.str_today).ifBlank { "Today" }

val HISTORY_YESTERDAY: String
    get() = AppStrings.get(R.string.str_yesterday).ifBlank { "Yesterday" }

fun historyGroup(
    millis: Long,
    now: Long = System.currentTimeMillis(),
): String {
    val days = dayDiff(millis, now)
    return when {
        days <= 0 -> HISTORY_TODAY
        days == 1 -> HISTORY_YESTERDAY
        days < 6 -> SimpleDateFormat(
            "EEEE",
            Locale.getDefault(),
        ).format(Date(millis)).replaceFirstChar { it.uppercase() }
        days < 14 -> AppStrings.get(R.string.str_last_week)
        days < 21 -> AppStrings.get(R.string.str_2_weeks_ago)
        days < 28 -> AppStrings.get(R.string.str_3_weeks_ago)
        days < 35 -> AppStrings.get(R.string.str_last_month)
        days < 60 -> AppStrings.get(R.string.str_2_months_ago)
        else -> AppStrings.get(R.string.str_longer)
    }
}

private fun dayDiff(
    millis: Long,
    now: Long,
): Int {
    fun startOfDay(t: Long): Long =
        Calendar
            .getInstance()
            .apply {
                timeInMillis = t
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
    return ((startOfDay(now) - startOfDay(millis) + 12L * 3_600_000L) / 86_400_000L).toInt()
}

private val ID_MONTH_ABBR: List<String>
    get() = listOf(
        "Jan",
        "Feb",
        "Mar",
        "Apr",
        AppStrings.get(R.string.str_may),
        "Jun",
        "Jul",
        AppStrings.get(R.string.str_month_aug_short),
        "Sep",
        AppStrings.get(R.string.str_month_oct_short),
        "Nov",
        AppStrings.get(R.string.str_month_dec_short),
    )

fun historyTimeId(
    millis: Long,
    now: Long = System.currentTimeMillis(),
): String {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    val clock = "%02d:%02d".format(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    return when (val days = dayDiff(millis, now)) {
        in Int.MIN_VALUE..0 -> AppStrings.get(R.string.fmt_today, clock)
        1 -> AppStrings.get(R.string.fmt_yesterday, clock)
        else -> {
            val year = cal.get(Calendar.YEAR)
            val sameYear = year == Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.YEAR)
            val date = "${cal.get(Calendar.DAY_OF_MONTH)} ${ID_MONTH_ABBR[cal.get(Calendar.MONTH)]}"
            "${if (sameYear || days < 0) date else "$date $year"}, $clock"
        }
    }
}
