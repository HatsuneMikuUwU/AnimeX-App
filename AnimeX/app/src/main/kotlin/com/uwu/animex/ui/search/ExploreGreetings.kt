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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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

@Composable
fun ExploreGreetingCard(
    message: String,
    seasonalEvent: SeasonalEvent?,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val kicker = rememberExploreGreetingKicker(seasonalEvent)
    val landscape = isLandscape()
    val cardColor =
        when (seasonalEvent) {
            SeasonalEvent.HALLOWEEN -> lerp(cs.primaryContainer, Color(0xFFD9825B), 0.28f)
            SeasonalEvent.WINTER_HOLIDAYS -> lerp(cs.primaryContainer, Color(0xFF93C9E8), 0.28f)
            SeasonalEvent.NEW_YEAR -> lerp(cs.primaryContainer, Color(0xFFD6BA73), 0.28f)
            null -> cs.primaryContainer
        }
    val glowColor =
        when (seasonalEvent) {
            SeasonalEvent.HALLOWEEN -> Color(0xFFD9825B).copy(alpha = 0.22f)
            SeasonalEvent.WINTER_HOLIDAYS -> Color(0xFF93C9E8).copy(alpha = 0.24f)
            SeasonalEvent.NEW_YEAR -> Color(0xFFD6BA73).copy(alpha = 0.24f)
            null -> cs.primary.copy(alpha = 0.16f)
        }

    val sizeModifier =
        if (landscape) {
            Modifier.fillMaxWidth().height(280.dp)
        } else {
            Modifier.fillMaxWidth().aspectRatio(1.5f)
        }

    Box(
        modifier =
            modifier
                .then(sizeModifier)
                .squircleSurface(color = cardColor, cornerRadius = 32.dp),
    ) {
        // Soft ambient glow behind Miku V6 at the bottom-right corner
        Box(
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 24.dp, y = 24.dp)
                    .size(196.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            0.0f to glowColor,
                            0.65f to glowColor.copy(alpha = glowColor.alpha * 0.35f),
                            1.0f to Color.Transparent,
                        ),
                    ),
        )

        // Hatsune Miku V6 tucked cleanly into the bottom-right corner, clipped by the 32dp squircle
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
                        .width(if (landscape) 210.dp else 184.dp)
                        .wrapContentHeight(unbounded = true, align = Alignment.Top)
                        .offset(
                            x = if (landscape) 16.dp else 20.dp,
                            y = if (landscape) 54.dp else 56.dp,
                        ),
            )
        }

        // Top-left kicker and bold multi-line headline with generous breathing room
        Column(
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(
                        start = 22.dp,
                        top = 22.dp,
                        end = if (landscape) 210.dp else 112.dp,
                        bottom = 22.dp,
                    ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = kicker,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = cs.onPrimaryContainer.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            AnimatedContent(
                targetState = message,
                transitionSpec = {
                    (fadeIn(tween(360)) + slideInVertically(tween(360)) { it / 3 }) togetherWith
                        (fadeOut(tween(170)) + slideOutVertically(tween(170)) { -it / 4 })
                },
                label = "explore-greeting-phrase",
            ) { phrase ->
                Text(
                    text = phrase,
                    fontSize = 21.sp,
                    lineHeight = 27.sp,
                    fontWeight = FontWeight.Bold,
                    color = cs.onPrimaryContainer,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
