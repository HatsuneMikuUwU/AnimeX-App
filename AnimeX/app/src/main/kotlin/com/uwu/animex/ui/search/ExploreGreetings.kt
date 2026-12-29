package com.uwu.animex.ui.search

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uwu.animex.R
import com.uwu.animex.core.storage.PrefKeys
import com.uwu.animex.ui.background.SeasonalEvent
import com.uwu.animex.ui.common.isLandscape
import top.yukonga.miuix.kmp.squircle.squircleSurface
import java.util.Calendar
import kotlin.random.Random

/**
 * Provides dynamic, time-aware, and seasonal greeting phrases in Hatsune Miku's voice
 * for the Explore screen hero card. Deterministic seeded shuffling prevents repeats
 * across sessions, while pull-to-refresh rotates the active phrase.
 */
object ExploreGreetings {
    private val generalMessages =
        listOf(
            R.string.explore_greeting_1,
            R.string.explore_greeting_2,
            R.string.explore_greeting_3,
            R.string.explore_greeting_4,
            R.string.explore_greeting_5,
            R.string.explore_greeting_6,
            R.string.explore_greeting_7,
            R.string.explore_greeting_8,
            R.string.explore_greeting_9,
            R.string.explore_greeting_10,
        )

    private val morningMessages =
        listOf(
            R.string.explore_greeting_morning_1,
            R.string.explore_greeting_morning_2,
        )

    private val afternoonMessages =
        listOf(
            R.string.explore_greeting_afternoon_1,
            R.string.explore_greeting_afternoon_2,
            R.string.explore_greeting_afternoon_3,
        )

    private val eveningMessages =
        listOf(
            R.string.explore_greeting_evening_1,
            R.string.explore_greeting_evening_2,
            R.string.explore_greeting_evening_3,
        )

    private val lateNightMessages =
        listOf(
            R.string.explore_greeting_late_night_1,
            R.string.explore_greeting_late_night_2,
            R.string.explore_greeting_late_night_3,
        )

    private val superLateNightMessages =
        listOf(
            R.string.explore_greeting_super_late_1,
            R.string.explore_greeting_super_late_2,
            R.string.explore_greeting_super_late_3,
            R.string.explore_greeting_super_late_4,
            R.string.explore_greeting_super_late_5,
        )

    private val lock = Any()
    private var cachedMessage: Int? = null
    private var cachedSeasonalEvent: SeasonalEvent? = null

    fun reset() {
        synchronized(lock) {
            cachedMessage = null
            cachedSeasonalEvent = null
        }
    }

    @StringRes
    fun getMessage(
        context: Context,
        seasonalEvent: SeasonalEvent? = null,
    ): Int =
        synchronized(lock) {
            cachedMessage?.let { current ->
                if (cachedSeasonalEvent == seasonalEvent) return current
            }

            if (seasonalEvent != null && seasonalEvent.greetings.isNotEmpty()) {
                val seasonalRes = seasonalEvent.greetings.random()
                cachedMessage = seasonalRes
                cachedSeasonalEvent = seasonalEvent
                return seasonalRes
            }

            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val timeBucket =
                when (hour) {
                    in 5..11 -> morningMessages
                    in 12..16 -> afternoonMessages
                    in 17..21 -> eveningMessages
                    in 22..23 -> lateNightMessages
                    else -> superLateNightMessages
                }

            val pool = generalMessages + timeBucket
            val prefs =
                context.applicationContext.getSharedPreferences(
                    PrefKeys.ExploreGreeting.FILE,
                    Context.MODE_PRIVATE,
                )

            var index = prefs.getInt(PrefKeys.ExploreGreeting.INDEX, 0)
            var seed = prefs.getLong(PrefKeys.ExploreGreeting.SEED, 0L)

            val selected =
                if (seed == 0L && index == 0) {
                    seed = Random.nextLong()
                    if (seed == 0L) seed = 1L
                    index = 1
                    R.string.explore_greeting_1
                } else {
                    if (seed == 0L) {
                        seed = Random.nextLong()
                        if (seed == 0L) seed = 1L
                    }
                    val shuffled = pool.shuffled(Random(seed))
                    if (index >= shuffled.size) {
                        seed = Random.nextLong()
                        if (seed == 0L) seed = 1L
                        val reshuffled = pool.shuffled(Random(seed))
                        index = 1
                        reshuffled.first()
                    } else {
                        val picked = shuffled[index]
                        index += 1
                        picked
                    }
                }

            prefs
                .edit()
                .putInt(PrefKeys.ExploreGreeting.INDEX, index)
                .putLong(PrefKeys.ExploreGreeting.SEED, seed)
                .apply()

            cachedMessage = selected
            cachedSeasonalEvent = null
            selected
        }
}

@Composable
private fun rememberExploreGreetingKicker(seasonalEvent: SeasonalEvent?): String {
    if (seasonalEvent != null) return seasonalEvent.label
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val kickerRes =
        when (hour) {
            in 5..11 -> R.string.explore_greeting_kicker_morning
            in 12..16 -> R.string.explore_greeting_kicker_afternoon
            in 17..21 -> R.string.explore_greeting_kicker_evening
            in 22..23 -> R.string.explore_greeting_kicker_late_night
            else -> R.string.explore_greeting_kicker_super_late
        }
    return stringResource(kickerRes)
}

/**
 * Automatically wraps plain single-line text into tapered lines whose per-line max width
 * narrows downward so text never collides with Miku's artwork or the curved wave accent.
 */
private fun wrapTaperedLines(
    text: String,
    style: TextStyle,
    measurer: TextMeasurer,
    lineWidthsPx: List<Int>,
): List<String> {
    val words = text.trim().split(Regex("\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty() || lineWidthsPx.isEmpty()) return emptyList()
    val result = mutableListOf<String>()
    var idx = 0
    for (lineIdx in lineWidthsPx.indices) {
        if (idx >= words.size) break
        val maxW = lineWidthsPx[lineIdx].coerceAtLeast(1)
        if (lineIdx == lineWidthsPx.lastIndex) {
            result += words.subList(idx, words.size).joinToString(" ")
            break
        }
        var current = words[idx]
        idx++
        while (idx < words.size) {
            val candidate = "$current ${words[idx]}"
            val measuredW = measurer.measure(text = candidate, style = style, maxLines = 1).size.width
            if (measuredW <= maxW) {
                current = candidate
                idx++
            } else {
                break
            }
        }
        result += current
    }
    return result
}

@Composable
private fun TaperedGreetingText(
    text: String,
    style: TextStyle,
    color: Color,
    lineMaxWidths: List<Dp>,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val lineWidthsPx =
        remember(lineMaxWidths, density) {
            with(density) { lineMaxWidths.map { it.roundToPx().coerceAtLeast(1) } }
        }
    val lines =
        remember(text, style, lineWidthsPx) {
            wrapTaperedLines(text, style, measurer, lineWidthsPx)
        }

    Column {
        lines.forEachIndexed { index, line ->
            val maxW = lineMaxWidths.getOrElse(index) { lineMaxWidths.last() }
            Text(
                text = line,
                style = style,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(maxW),
            )
        }
    }
}

@Composable
fun ExploreGreetingCard(
    message: String,
    seasonalEvent: SeasonalEvent?,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.surface.luminance() < 0.5f
    val kicker = rememberExploreGreetingKicker(seasonalEvent)
    val landscape = isLandscape()

    // Matches all other AnimeX cards (cs.surfaceContainer) with MikuRay's organic wave accent
    val cardSurface = cs.surfaceContainer
    val baseWaveColor = if (isDark) cs.primaryContainer else cs.primary
    val waveColor =
        when (seasonalEvent) {
            SeasonalEvent.HALLOWEEN -> lerp(baseWaveColor, Color(0xFFD9825B), 0.42f)
            SeasonalEvent.WINTER_HOLIDAYS -> lerp(baseWaveColor, Color(0xFF6FB6DE), 0.42f)
            SeasonalEvent.NEW_YEAR -> lerp(baseWaveColor, Color(0xFFC9A64E), 0.42f)
            null -> baseWaveColor
        }

    val sizeModifier =
        if (landscape) {
            Modifier.fillMaxWidth().height(280.dp)
        } else {
            Modifier.fillMaxWidth().aspectRatio(1.5f)
        }

    BoxWithConstraints(
        modifier =
            modifier
                .then(sizeModifier)
                .squircleSurface(color = cardSurface, cornerRadius = 32.dp)
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    val wavePath =
                        Path().apply {
                            moveTo(w * 0.78f, 0f)
                            cubicTo(
                                w * 0.85f,
                                h * 0.34f,
                                w * 0.76f,
                                h * 0.58f,
                                w * 0.56f,
                                h * 0.67f,
                            )
                            cubicTo(
                                w * 0.39f,
                                h * 0.75f,
                                w * 0.31f,
                                h * 0.84f,
                                w * 0.25f,
                                h,
                            )
                            lineTo(w, h)
                            lineTo(w, 0f)
                            close()
                        }
                    drawPath(path = wavePath, color = waveColor)
                },
    ) {
        val cardW = maxWidth
        val cardH = maxHeight
        val startPad = 22.dp
        // Compute as many lines as physically fit in the card, tapering each line along Miku & the S-wave
        val lineMaxWidths =
            remember(cardW, cardH, landscape) {
                val textStartY = 50.dp // 22dp top + ~20dp kicker + 8dp gap
                val bottomSafePad = 18.dp
                val lineStep = 25.dp
                val maxLines = ((cardH - textStartY - bottomSafePad) / lineStep).toInt().coerceIn(3, 8)
                val baseClearance = if (landscape) 186.dp else 110.dp
                List(maxLines) { i ->
                    val yBottomFrac = ((textStartY + lineStep * (i + 1)) / cardH).coerceIn(0f, 1f)
                    // Right boundary follows Miku's silhouette in upper half and the S-wave curve in lower half
                    val mikuLeftLimit = cardW - baseClearance - (20.dp * i.coerceAtMost(2))
                    val waveFraction =
                        when {
                            yBottomFrac < 0.45f -> 0.78f
                            yBottomFrac < 0.70f -> 0.78f - (yBottomFrac - 0.45f) * 0.92f
                            else -> (0.55f - (yBottomFrac - 0.70f) * 1.00f).coerceAtLeast(0.25f)
                        }
                    val waveLeftLimit = cardW * waveFraction - 14.dp
                    val safeRight = minOf(mikuLeftLimit, waveLeftLimit)
                    (safeRight - startPad).coerceAtLeast(76.dp)
                }
            }
        val headlineStyle =
            MaterialTheme.typography.titleLarge.copy(
                fontSize = 19.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.SemiBold,
            )

        // Hatsune Miku V6 layered in front of the curved wave accent on the right
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .clipToBounds(),
        ) {
            Image(
                painter = painterResource(R.drawable.img_greeting_mikuv6),
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                alignment = Alignment.TopCenter,
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .width(if (landscape) 196.dp else 166.dp)
                        .wrapContentHeight(unbounded = true, align = Alignment.Top)
                        .offset(
                            x = if (landscape) 26.dp else 28.dp,
                            y = if (landscape) 12.dp else 10.dp,
                        ),
            )
        }

        // Top-left kicker and automatically tapered multi-line Miku greeting
        Column(
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = startPad, top = 22.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = kicker,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(lineMaxWidths.first()),
            )

            AnimatedContent(
                targetState = message,
                transitionSpec = {
                    (fadeIn(tween(360)) + slideInVertically(tween(360)) { it / 3 }) togetherWith
                        (fadeOut(tween(170)) + slideOutVertically(tween(170)) { -it / 4 })
                },
                label = "explore-greeting-phrase",
            ) { phrase ->
                TaperedGreetingText(
                    text = phrase,
                    style = headlineStyle,
                    color = cs.onSurface,
                    lineMaxWidths = lineMaxWidths,
                )
            }
        }
    }
}
