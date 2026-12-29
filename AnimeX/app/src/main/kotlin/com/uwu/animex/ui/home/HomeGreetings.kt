@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.home

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.core.storage.PrefKeys
import com.uwu.animex.ui.background.SeasonalEvent
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Confetti
import io.github.wolfeleo2.solaricons.lineduotone.Fire
import io.github.wolfeleo2.solaricons.lineduotone.Moon
import io.github.wolfeleo2.solaricons.lineduotone.MoonSleep
import io.github.wolfeleo2.solaricons.lineduotone.MoonStars
import io.github.wolfeleo2.solaricons.lineduotone.Snowflake
import io.github.wolfeleo2.solaricons.lineduotone.Sun
import io.github.wolfeleo2.solaricons.lineduotone.Sun2
import top.yukonga.miuix.kmp.squircle.squircleClip
import java.util.Calendar
import kotlin.random.Random

internal enum class GreetingPeriod(
    @param:StringRes val kickerRes: Int,
) {
    MORNING(R.string.home_greeting_kicker_morning),
    AFTERNOON(R.string.home_greeting_kicker_afternoon),
    EVENING(R.string.home_greeting_kicker_evening),
    LATE_NIGHT(R.string.home_greeting_kicker_late_night),
    SUPER_LATE(R.string.home_greeting_kicker_super_late),
    ;

    val icon: ImageVector
        get() =
            when (this) {
                MORNING -> SolarIcons.LineDuotone.Sun.imageVector
                AFTERNOON -> SolarIcons.LineDuotone.Sun2.imageVector
                EVENING -> SolarIcons.LineDuotone.Moon.imageVector
                LATE_NIGHT -> SolarIcons.LineDuotone.MoonStars.imageVector
                SUPER_LATE -> SolarIcons.LineDuotone.MoonSleep.imageVector
            }

    companion object {
        fun now(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): GreetingPeriod =
            when (hour) {
                in 5..11 -> MORNING
                in 12..16 -> AFTERNOON
                in 17..21 -> EVENING
                in 22..23 -> LATE_NIGHT
                else -> SUPER_LATE
            }
    }
}

private fun SeasonalEvent.greetingIcon(): ImageVector =
    when (this) {
        SeasonalEvent.HALLOWEEN -> SolarIcons.LineDuotone.Fire.imageVector
        SeasonalEvent.NEW_YEAR -> SolarIcons.LineDuotone.Confetti.imageVector
        SeasonalEvent.WINTER_HOLIDAYS -> SolarIcons.LineDuotone.Snowflake.imageVector
    }

/**
 * Time-of-day and seasonal greeting phrases for the Home screen, inspired by Morphe Manager.
 * Keeps the same phrase for each app session and picks a new one on pull-to-refresh.
 */
object HomeGreetings {
    private var cachedMessage: Int? = null
    private var cachedEvent: SeasonalEvent? = null

    fun reset() {
        cachedMessage = null
    }

    @StringRes
    fun getMessage(
        context: Context,
        event: SeasonalEvent? = null,
    ): Int =
        cachedMessage?.takeIf { cachedEvent == event } ?: run {
            val period = GreetingPeriod.now()
            val messages =
                event?.greetings ?: (
                    listOf(R.string.home_greeting_1) +
                        when (period) {
                            GreetingPeriod.MORNING ->
                                listOf(
                                    R.string.home_greeting_4,
                                    R.string.home_greeting_7,
                                    R.string.home_greeting_10,
                                    R.string.home_greeting_morning_1,
                                    R.string.home_greeting_morning_2,
                                )

                            GreetingPeriod.AFTERNOON ->
                                listOf(
                                    R.string.home_greeting_2,
                                    R.string.home_greeting_8,
                                    R.string.home_greeting_afternoon_1,
                                    R.string.home_greeting_afternoon_2,
                                    R.string.home_greeting_afternoon_3,
                                )

                            GreetingPeriod.EVENING ->
                                listOf(
                                    R.string.home_greeting_3,
                                    R.string.home_greeting_6,
                                    R.string.home_greeting_evening_1,
                                    R.string.home_greeting_evening_2,
                                    R.string.home_greeting_evening_3,
                                )

                            GreetingPeriod.LATE_NIGHT ->
                                listOf(
                                    R.string.home_greeting_5,
                                    R.string.home_greeting_9,
                                    R.string.home_greeting_late_night_1,
                                    R.string.home_greeting_late_night_2,
                                    R.string.home_greeting_late_night_3,
                                )

                            GreetingPeriod.SUPER_LATE ->
                                listOf(
                                    R.string.home_greeting_super_late_1,
                                    R.string.home_greeting_super_late_2,
                                    R.string.home_greeting_super_late_3,
                                    R.string.home_greeting_super_late_4,
                                    R.string.home_greeting_super_late_5,
                                )
                        }
                )
            nextMessage(context, messages).also {
                cachedMessage = it
                cachedEvent = event
            }
        }

    private fun nextMessage(
        context: Context,
        messages: List<Int>,
    ): Int {
        val prefs = context.applicationContext.getSharedPreferences(PrefKeys.HomeGreeting.FILE, Context.MODE_PRIVATE)
        var seed = prefs.getLong(PrefKeys.HomeGreeting.SEED, 0L)
        var updateSeed = seed == 0L

        var index = prefs.getInt(PrefKeys.HomeGreeting.INDEX, 0)
        if (index > messages.lastIndex) {
            index = 0
            updateSeed = true
        }

        if (updateSeed) {
            seed = Random.nextInt().toLong().let { if (it == 0L) 1L else it }
            prefs.edit().putLong(PrefKeys.HomeGreeting.SEED, seed).apply()
        }

        val shuffled = listOf(messages.first()) + messages.drop(1).shuffled(Random(seed))
        val greeting = shuffled[index]
        prefs.edit().putInt(PrefKeys.HomeGreeting.INDEX, index + 1).apply()
        return greeting
    }
}

@Composable
internal fun HomeGreetingSection(
    message: String,
    seasonalEvent: SeasonalEvent?,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val period = remember(message) { GreetingPeriod.now() }
    val kicker = seasonalEvent?.label ?: stringResource(period.kickerRes)
    val badgeIcon = seasonalEvent?.greetingIcon() ?: period.icon
    val refreshLabel = stringResource(R.string.str_refresh_greeting)

    val spin = rememberInfiniteTransition(label = "greeting-badge-spin")
    val badgeRotation by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24000, easing = LinearEasing), RepeatMode.Restart),
        label = "greeting-badge-angle",
    )

    val cardBrush =
        Brush.horizontalGradient(
            colors =
                listOf(
                    cs.primaryContainer.copy(alpha = 0.42f),
                    cs.surfaceContainerHigh.copy(alpha = 0.88f),
                ),
        )

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 2.dp)
                .squircleClip(26.dp)
                .background(cardBrush)
                .border(
                    width = 1.dp,
                    color = cs.outlineVariant.copy(alpha = 0.35f),
                    shape = MaterialTheme.shapes.extraLarge,
                ).semantics {
                    heading()
                    customActions =
                        listOf(
                            CustomAccessibilityAction(refreshLabel) {
                                onRefresh()
                                true
                            },
                        )
                },
    ) {
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 22.dp, y = (-18).dp)
                    .size(84.dp)
                    .graphicsLayer { rotationZ = -badgeRotation * 0.5f }
                    .clip(MaterialShapes.SoftBurst.toShape())
                    .background(cs.primary.copy(alpha = 0.08f)),
        )

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { rotationZ = badgeRotation }
                            .clip(MaterialShapes.Cookie9Sided.toShape())
                            .background(cs.primaryContainer),
                )
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    modifier = Modifier.size(21.dp),
                    tint = cs.onPrimaryContainer,
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = kicker,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AnimatedContent(
                    targetState = message,
                    transitionSpec = {
                        (fadeIn(tween(380)) + slideInVertically(tween(380)) { it / 3 }) togetherWith
                            (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 3 })
                    },
                    label = "home_greeting_transition",
                ) { targetText ->
                    Text(
                        text = targetText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
