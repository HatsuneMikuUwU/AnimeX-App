package com.uwu.animex.ui.background

import java.util.Calendar
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings

private val MonthNames: List<String>
    get() = listOf(
        AppStrings.get(R.string.str_january),
        AppStrings.get(R.string.str_february),
        AppStrings.get(R.string.str_march),
        AppStrings.get(R.string.str_april),
        AppStrings.get(R.string.str_may),
        AppStrings.get(R.string.str_june),
        AppStrings.get(R.string.str_july),
        AppStrings.get(R.string.str_august),
        AppStrings.get(R.string.str_september),
        AppStrings.get(R.string.str_october),
        AppStrings.get(R.string.str_november),
        AppStrings.get(R.string.str_december),
    )

enum class SeasonalEvent(
    private val labelProvider: () -> String,
    val background: BackgroundType,
    private val startMonth: Int,
    private val startDay: Int,
    val endMonth: Int,
    val endDay: Int,
) {
    HALLOWEEN({ "Halloween" }, BackgroundType.HALLOWEEN, 10, 24, 11, 1),
    NEW_YEAR({ AppStrings.get(R.string.str_new_year) }, BackgroundType.FIREWORKS, 12, 31, 1, 1),
    WINTER_HOLIDAYS({ AppStrings.get(R.string.str_winter_holidays) }, BackgroundType.SNOW, 12, 20, 1, 7),
    ;

    val label: String
        get() = labelProvider()


    val endLabel: String
        get() = "$endDay ${MonthNames[endMonth - 1]}"

    private fun isRunningOn(key: Int): Boolean {
        val start = startMonth * 100 + startDay
        val end = endMonth * 100 + endDay
        return if (start <= end) key in start..end else key >= start || key <= end
    }

    companion object {
        fun on(calendar: Calendar = Calendar.getInstance()): SeasonalEvent? {
            val key = (calendar.get(Calendar.MONTH) + 1) * 100 + calendar.get(Calendar.DAY_OF_MONTH)
            return entries.firstOrNull { it.isRunningOn(key) }
        }
    }
}
