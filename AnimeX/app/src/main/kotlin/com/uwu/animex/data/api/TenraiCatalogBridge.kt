package com.uwu.animex.data.api

import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.model.Movie
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object TenraiCatalogBridge {
    private const val MATCH_CONCURRENCY = 4

    private val matchCache =
        TtlCache<Int, Movie>(
            maxEntries = 200,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    fun clearCache() {
        matchCache.clear()
    }

    suspend fun resolveByTitles(titles: List<String>): Movie? {
        val clean = titles.mapNotNull { it.trim().takeIf { s -> s.isNotEmpty() } }.distinct()
        if (clean.isEmpty()) return null
        val res = runSuspendCatching { TitleMatcher.find(clean) }.getOrNull() ?: return null
        return res.best ?: res.guess
    }

    suspend fun resolveList(
        summaries: List<TenraiAnimeSummary>,
        maxResults: Int = 16,
        applyScheduleDay: Boolean = false,
        targetTimeZone: TimeZone = TimeZone.getDefault(),
    ): List<Movie> =
        coroutineScope {
            if (summaries.isEmpty()) return@coroutineScope emptyList()
            val gate = Semaphore(MATCH_CONCURRENCY)
            val resolved =
                summaries
                    .take(maxResults + 6)
                    .map { summary ->
                        async {
                            val matched =
                                matchCache.get(summary.malId) ?: gate.withPermit {
                                    val titles = listOfNotNull(summary.title, summary.titleEnglish)
                                    val found = resolveByTitles(titles)
                                    if (found != null && !found.id.isNullOrBlank()) {
                                        matchCache.put(summary.malId, found)
                                    }
                                    found
                                }
                            summary to matched
                        }
                    }.awaitAll()

            val seen = HashSet<String>()
            val results = ArrayList<Movie>(maxResults)
            for ((summary, found) in resolved) {
                if (results.size >= maxResults) break
                val mid = found?.id?.takeIf { it.isNotBlank() } ?: continue
                if (!seen.add(mid)) continue
                val (localDay, localTime) =
                    if (applyScheduleDay) {
                        convertBroadcastToLocal(summary.broadcast, targetTimeZone)
                    } else {
                        null to null
                    }
                results.add(
                    found.copy(
                        score = summary.score?.let { String.format(Locale.US, "%.2f", it) } ?: found.score,
                        day = localDay ?: found.day,
                        time = localTime ?: found.time,
                    ),
                )
            }
            results
        }

    internal fun todayTenraiFilter(timeZone: TimeZone = TimeZone.getDefault()): String {
        val cal = Calendar.getInstance(timeZone)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "monday"
            Calendar.TUESDAY -> "tuesday"
            Calendar.WEDNESDAY -> "wednesday"
            Calendar.THURSDAY -> "thursday"
            Calendar.FRIDAY -> "friday"
            Calendar.SATURDAY -> "saturday"
            else -> "sunday"
        }
    }

    internal fun convertBroadcastToLocal(
        broadcast: TenraiBroadcast?,
        targetTimeZone: TimeZone = TimeZone.getDefault(),
    ): Pair<String?, String?> {
        val rawDay = broadcast?.day?.trim()?.lowercase(Locale.US) ?: return null to null
        val sourceDay = parseDayOfWeek(rawDay) ?: return null to null

        val rawTime = broadcast.time?.trim()
        val timeParts = rawTime?.split(":")?.mapNotNull { it.toIntOrNull() }
        if (timeParts == null || timeParts.size < 2) {
            return calendarDayToIndonesian(sourceDay) to rawTime
        }

        val sourceTzId = broadcast.timezone?.takeIf { it.isNotBlank() } ?: "Asia/Tokyo"
        val sourceCal =
            Calendar.getInstance(TimeZone.getTimeZone(sourceTzId)).apply {
                set(Calendar.DAY_OF_WEEK, sourceDay)
                set(Calendar.HOUR_OF_DAY, timeParts[0].coerceIn(0, 23))
                set(Calendar.MINUTE, timeParts[1].coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        val targetCal =
            Calendar.getInstance(targetTimeZone).apply {
                timeInMillis = sourceCal.timeInMillis
            }
        val dayName = calendarDayToIndonesian(targetCal.get(Calendar.DAY_OF_WEEK))
        val formattedTime =
            String.format(
                Locale.US,
                "%02d:%02d",
                targetCal.get(Calendar.HOUR_OF_DAY),
                targetCal.get(Calendar.MINUTE),
            )
        return dayName to formattedTime
    }

    private fun parseDayOfWeek(day: String): Int? =
        when {
            day.startsWith("mon") -> Calendar.MONDAY
            day.startsWith("tue") -> Calendar.TUESDAY
            day.startsWith("wed") -> Calendar.WEDNESDAY
            day.startsWith("thu") -> Calendar.THURSDAY
            day.startsWith("fri") -> Calendar.FRIDAY
            day.startsWith("sat") -> Calendar.SATURDAY
            day.startsWith("sun") -> Calendar.SUNDAY
            else -> null
        }

    private fun calendarDayToIndonesian(dayOfWeek: Int): String =
        when (dayOfWeek) {
            Calendar.MONDAY -> "SENIN"
            Calendar.TUESDAY -> "SELASA"
            Calendar.WEDNESDAY -> "RABU"
            Calendar.THURSDAY -> "KAMIS"
            Calendar.FRIDAY -> "JUMAT"
            Calendar.SATURDAY -> "SABTU"
            else -> "MINGGU"
        }
}
