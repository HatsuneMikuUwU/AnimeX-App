package com.uwu.animex.ui.home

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
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uwu.animex.R
import com.uwu.animex.core.storage.PrefKeys
import com.uwu.animex.ui.background.SeasonalEvent
import top.yukonga.miuix.kmp.squircle.squircleSurface
import java.util.Calendar
import kotlin.random.Random

/**
 * Provides dynamic, time-aware, and seasonal greeting phrases for the Home screen.
 * Deterministic seeded shuffling keeps messages non-repeating across sessions,
 * while pull-to-refresh rotates the active phrase.
 */
object HomeGreetings {
    private val generalMessages =
        listOf(
            R.string.home_greeting_1,
            R.string.home_greeting_2,
            R.string.home_greeting_3,
            R.string.home_greeting_4,
            R.string.home_greeting_5,
            R.string.home_greeting_6,
            R.string.home_greeting_7,
            R.string.home_greeting_8,
            R.string.home_greeting_9,
            R.string.home_greeting_10,
        )

    private val morningMessages =
        listOf(
            R.string.home_greeting_morning_1,
            R.string.home_greeting_morning_2,
        )

    private val afternoonMessages =
        listOf(
            R.string.home_greeting_afternoon_1,
            R.string.home_greeting_afternoon_2,
            R.string.home_greeting_afternoon_3,
        )

    private val eveningMessages =
        listOf(
            R.string.home_greeting_evening_1,
            R.string.home_greeting_evening_2,
            R.string.home_greeting_evening_3,
        )

    private val lateNightMessages =
        listOf(
            R.string.home_greeting_late_night_1,
            R.string.home_greeting_late_night_2,
            R.string.home_greeting_late_night_3,
        )

    private val superLateNightMessages =
        listOf(
            R.string.home_greeting_super_late_1,
            R.string.home_greeting_super_late_2,
            R.string.home_greeting_super_late_3,
            R.string.home_greeting_super_late_4,
            R.string.home_greeting_super_late_5,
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
                    PrefKeys.HomeGreeting.FILE,
                    Context.MODE_PRIVATE,
                )

            var index = prefs.getInt(PrefKeys.HomeGreeting.INDEX, 0)
            var seed = prefs.getLong(PrefKeys.HomeGreeting.SEED, 0L)

            val selected =
                if (seed == 0L && index == 0) {
                    seed = Random.nextLong()
                    if (seed == 0L) seed = 1L
                    index = 1
                    R.string.home_greeting_1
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
                .putInt(PrefKeys.HomeGreeting.INDEX, index)
                .putLong(PrefKeys.HomeGreeting.SEED, seed)
                .apply()

            cachedMessage = selected
            cachedSeasonalEvent = null
            selected
        }
}

@Composable
private fun rememberGreetingKicker(seasonalEvent: SeasonalEvent?): String {
    if (seasonalEvent != null) return seasonalEvent.label
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val kickerRes =
        when (hour) {
            in 5..11 -> R.string.home_greeting_kicker_morning
            in 12..16 -> R.string.home_greeting_kicker_afternoon
            in 17..21 -> R.string.home_greeting_kicker_evening
            in 22..23 -> R.string.home_greeting_kicker_late_night
            else -> R.string.home_greeting_kicker_super_late
        }
    return stringResource(kickerRes)
}

@Composable
fun HomeGreetingSection(
    message: String,
    seasonalEvent: SeasonalEvent?,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val kicker = rememberGreetingKicker(seasonalEvent)
    val cardColor =
        when (seasonalEvent) {
            SeasonalEvent.HALLOWEEN -> Color(0xFFD9825B)
            SeasonalEvent.WINTER_HOLIDAYS -> Color(0xFF93C9E8)
            SeasonalEvent.NEW_YEAR -> Color(0xFFD6BA73)
            null -> cs.primary
        }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 2.dp)
                .height(92.dp)
                .squircleSurface(color = cardColor, cornerRadius = 26.dp),
    ) {
        // Right-aligned Miku V6 bust artwork clipped cleanly inside the squircle banner
        Box(
            modifier =
                Modifier
                    .matchParentSize()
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
                        .width(152.dp)
                        .wrapContentHeight(unbounded = true, align = Alignment.Top)
                        .offset(x = 36.dp, y = (-2).dp),
            )
        }

        // Horizontal scrim matching GenreCard in SearchCards.kt for crisp text legibility
        Box(
            modifier =
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color.Black.copy(alpha = 0.62f),
                            0.52f to Color.Black.copy(alpha = 0.42f),
                            0.70f to Color.Black.copy(alpha = 0.12f),
                            0.84f to Color.Transparent,
                        ),
                    ),
        )

        Column(
            modifier =
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth()
                    .padding(start = 18.dp, top = 14.dp, end = 96.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = kicker,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            AnimatedContent(
                targetState = message,
                transitionSpec = {
                    (fadeIn(tween(360)) + slideInVertically(tween(360)) { it / 2 }) togetherWith
                        (fadeOut(tween(170)) + slideOutVertically(tween(170)) { -it / 3 })
                },
                label = "home-greeting-phrase",
            ) { phrase ->
                Text(
                    text = phrase,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .basicMarquee(
                                iterations = Int.MAX_VALUE,
                                repeatDelayMillis = 2_000,
                                initialDelayMillis = 1_200,
                            ),
                )
            }
        }
    }
}
