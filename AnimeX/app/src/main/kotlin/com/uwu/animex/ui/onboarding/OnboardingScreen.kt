@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.onboarding

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.uwu.animex.R
import com.uwu.animex.core.notification.AppNotifier
import com.uwu.animex.core.notification.BatteryOptimization
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.notifications.AlarmManagerScheduler
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.hapticClick
import androidx.compose.foundation.shape.RoundedCornerShape
import com.uwu.animex.ui.theme.isMiuixUi
import com.uwu.animex.ui.common.icon
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private data class OnboardPage(
    val icon: ImageVector,
    val title: String,
    val body: String,
    val heroShape: Shape,
    val accentShape: Shape,
)

private data class CtaState(
    val label: String,
    val icon: ImageVector,
)

private enum class Palette { Primary, Secondary, Tertiary }

private fun paletteFor(page: Int) =
    when (page % 3) {
        0 -> Palette.Primary
        1 -> Palette.Tertiary
        else -> Palette.Secondary
    }

@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    permissionsOnly: Boolean = false,
) {
    val scope = rememberCoroutineScope()
    val setup = rememberSetupState()

    val introPages =
        if (permissionsOnly) {
            emptyList()
        } else {
            listOf(
                OnboardPage(
                    icon = Icons.Outlined.PlayArrow,
                    title = AppStrings.get(R.string.str_hello_welcome_to_animex),
                    body = AppStrings.get(R.string.str_watching_anime_made_easy_fast_clean),
                    heroShape = if (isMiuixUi()) RoundedCornerShape(32.dp) else MaterialShapes.Cookie9Sided.toShape(),
                    accentShape = if (isMiuixUi()) RoundedCornerShape(16.dp) else MaterialShapes.Sunny.toShape(),
                ),
                OnboardPage(
                    icon = Icons.Outlined.Explore,
                    title = AppStrings.get(R.string.str_search_anything_and_find_it),
                    body = AppStrings.get(R.string.str_type_your_favorite_title_or_browse),
                    heroShape = if (isMiuixUi()) RoundedCornerShape(32.dp) else MaterialShapes.Clover4Leaf.toShape(),
                    accentShape = if (isMiuixUi()) RoundedCornerShape(16.dp) else MaterialShapes.Cookie6Sided.toShape(),
                ),
                OnboardPage(
                    icon = Icons.Outlined.Download,
                    title = AppStrings.get(R.string.str_save_now_watch_later),
                    body = AppStrings.get(R.string.str_episodes_download_in_the_background_so),
                    heroShape = if (isMiuixUi()) RoundedCornerShape(32.dp) else MaterialShapes.SoftBurst.toShape(),
                    accentShape = if (isMiuixUi()) RoundedCornerShape(16.dp) else MaterialShapes.Pill.toShape(),
                ),
                OnboardPage(
                    icon = Icons.Outlined.Notifications,
                    title = AppStrings.get(R.string.str_never_miss_an_episode),
                    body = AppStrings.get(R.string.str_connect_to_myanimelist_and_get_notified),
                    heroShape = if (isMiuixUi()) RoundedCornerShape(32.dp) else MaterialShapes.Flower.toShape(),
                    accentShape = if (isMiuixUi()) RoundedCornerShape(16.dp) else MaterialShapes.Sunny.toShape(),
                ),
            )
        }

    val permissionShapes =
        listOf(
            (if (isMiuixUi()) RoundedCornerShape(32.dp) else MaterialShapes.Flower.toShape()) to (if (isMiuixUi()) RoundedCornerShape(16.dp) else MaterialShapes.Sunny.toShape()),
            (if (isMiuixUi()) RoundedCornerShape(32.dp) else MaterialShapes.Clover4Leaf.toShape()) to (if (isMiuixUi()) RoundedCornerShape(16.dp) else MaterialShapes.Pill.toShape()),
            (if (isMiuixUi()) RoundedCornerShape(32.dp) else MaterialShapes.Cookie9Sided.toShape()) to (if (isMiuixUi()) RoundedCornerShape(16.dp) else MaterialShapes.Cookie6Sided.toShape()),
        )
    val permissionPages =
        setup.items.mapIndexed { index, item ->
            OnboardPage(
                icon = if (item.granted) Icons.Outlined.Check else item.icon,
                title = item.title,
                body = item.body,
                heroShape = permissionShapes[index].first,
                accentShape = permissionShapes[index].second,
            )
        }

    val pages = introPages + permissionPages
    val introCount = introPages.size
    val pageCount = pages.size
    val pagerState =
        rememberPagerState(
            initialPage = if (permissionsOnly) setup.items.indexOfFirst { !it.granted }.coerceAtLeast(0) else 0,
            pageCount = { pageCount },
        )
    val isLast = pagerState.currentPage == pageCount - 1
    val current = setup.items.getOrNull(pagerState.currentPage - introCount)

    val cta =
        when {
            current != null && !current.granted -> CtaState(current.cta, current.icon)
            !isLast -> CtaState(AppStrings.get(R.string.str_continue), Icons.AutoMirrored.Outlined.ArrowForward)
            setup.allGranted -> CtaState(
                if (permissionsOnly) {
                    AppStrings.get(
                        R.string.str_ready_action,
                    )
                } else {
                    AppStrings.get(R.string.str_let_s_watch)
                },
                Icons.Outlined.Check,
            )
            else -> CtaState(AppStrings.get(R.string.str_grant_permissions), Icons.AutoMirrored.Outlined.ArrowBack)
        }

    BackHandler(enabled = permissionsOnly || pagerState.currentPage > 0) {
        if (permissionsOnly && setup.allGranted) {
            onFinish()
        } else if (pagerState.currentPage > 0) {
            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedVisibility(
                    visible = pagerState.currentPage < introCount,
                    enter = AppMotion.fadeEnter(),
                    exit = AppMotion.fadeExit(),
                ) {
                    TextButton(
                        onClick = hapticClick { scope.launch { pagerState.animateScrollToPage(introCount) } },
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(AppStrings.get(R.string.action_skip), fontWeight = FontWeight.Bold)
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { index ->
                val distance =
                    ((pagerState.currentPage - index) + pagerState.currentPageOffsetFraction)
                        .absoluteValue
                        .coerceIn(0f, 1f)
                OnboardingPageContent(
                    page = pages[index],
                    palette = paletteFor(index),
                    distance = distance,
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                if (pageCount > 1) PageIndicator(count = pageCount, current = pagerState.currentPage)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedVisibility(
                        visible = pagerState.currentPage > 0,
                        enter = AppMotion.expandHorizontalEnter(),
                        exit = AppMotion.expandHorizontalExit(),
                    ) {
                        Row {
                            FilledTonalIconButton(
                                onClick = hapticClick {
                                    scope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                    }
                                },
                                modifier = Modifier.size(56.dp),
                                shapes = IconButtonDefaults.shapes(),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = AppStrings.get(R.string.str_back_2),
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                        }
                    }

                    Button(
                        onClick = hapticClick {
                            when {
                                current != null && !current.granted -> current.onGrant()
                                !isLast ->
                                    scope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    }
                                setup.allGranted -> onFinish()
                                else ->
                                    scope.launch {
                                        pagerState.animateScrollToPage(
                                            introCount + setup.items.indexOfFirst { !it.granted },
                                        )
                                    }
                            }
                        },
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(56.dp),
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = ButtonDefaults.ContentPadding,
                    ) {
                        val motion = MaterialTheme.motionScheme
                        AnimatedContent(
                            targetState = cta,
                            transitionSpec = { AppMotion.crossfade(motion) },
                            label = "onboarding_cta",
                        ) { state ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    state.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(ButtonDefaults.IconSize),
                                )
                                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                                Text(
                                    state.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingHero(
    icon: ImageVector,
    heroShape: Shape,
    accentShape: Shape,
    palette: Palette,
    distance: Float,
    size: Dp,
) {
    val cs = MaterialTheme.colorScheme
    val heroContainer: Color
    val onHero: Color
    val accentContainer: Color
    val onAccent: Color
    when (palette) {
        Palette.Primary -> {
            heroContainer = cs.primaryContainer
            onHero = cs.onPrimaryContainer
            accentContainer = cs.tertiaryContainer
            onAccent = cs.onTertiaryContainer
        }
        Palette.Secondary -> {
            heroContainer = cs.secondaryContainer
            onHero = cs.onSecondaryContainer
            accentContainer = cs.primaryContainer
            onAccent = cs.onPrimaryContainer
        }
        Palette.Tertiary -> {
            heroContainer = cs.tertiaryContainer
            onHero = cs.onTertiaryContainer
            accentContainer = cs.secondaryContainer
            onAccent = cs.onSecondaryContainer
        }
    }

    val infinite = rememberInfiniteTransition(label = "onboarding_spin")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(36_000, easing = LinearEasing), RepeatMode.Restart),
        label = "hero_spin",
    )
    val k = size.value / 280f
    val motion = MaterialTheme.motionScheme

    Box(
        modifier =
            Modifier
                .size(size)
                .graphicsLayer {
                    alpha = 1f - distance
                    val s = 1f - 0.2f * distance
                    scaleX = s
                    scaleY = s
                },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size((248 * k).dp)
                    .graphicsLayer { rotationZ = spin }
                    .clip(heroShape)
                    .background(heroContainer),
        )
        AnimatedContent(
            targetState = icon,
            transitionSpec = { AppMotion.crossfade(motion) },
            label = "hero_icon",
        ) { current ->
            Icon(
                imageVector = current,
                contentDescription = null,
                tint = onHero,
                modifier = Modifier.size((96 * k).dp),
            )
        }
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-4).dp, y = 4.dp)
                    .size((76 * k).dp)
                    .graphicsLayer { rotationZ = -spin * 1.5f }
                    .clip(accentShape)
                    .background(accentContainer),
        )
        Box(
            modifier =
                Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = 8.dp, y = (-8).dp)
                    .size((28 * k).dp)
                    .clip(CircleShape)
                    .background(onAccent.copy(alpha = 0.35f)),
        )
    }
}

@Composable
private fun OnboardingPageContent(
    page: OnboardPage,
    palette: Palette,
    distance: Float,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        OnboardingHero(
            icon = page.icon,
            heroShape = page.heroShape,
            accentShape = page.accentShape,
            palette = palette,
            distance = distance,
            size = 280.dp,
        )

        Spacer(Modifier.height(40.dp))

        Text(
            text = page.title,
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.graphicsLayer { alpha = 1f - distance },
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = page.body,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.graphicsLayer { alpha = 1f - distance },
        )
    }
}

@Composable
private fun PageIndicator(
    count: Int,
    current: Int,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            val selected = i == current
            val width: Dp by animateDpAsState(
                targetValue = if (selected) 36.dp else 12.dp,
                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                label = "dot_w",
            )
            val color by animateColorAsState(
                targetValue =
                    if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                label = "dot_c",
            )
            Box(
                Modifier
                    .height(12.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

fun needsNotificationSetup(context: Context): Boolean =
    !AppNotifier.canPost(context) ||
        !AlarmManagerScheduler.canScheduleExact(context) ||
        BatteryOptimization.isRestricted(context)

private data class SetupItem(
    val icon: ImageVector,
    val title: String,
    val cta: String,
    val body: String,
    val granted: Boolean,
    val onGrant: () -> Unit,
)

private class SetupState(
    val items: List<SetupItem>,
) {
    val allGranted: Boolean = items.all { it.granted }
}

@Composable
private fun rememberSetupState(): SetupState {
    val ctx = LocalContext.current

    var notifOk by remember { mutableStateOf(AppNotifier.canPost(ctx)) }
    var alarmOk by remember { mutableStateOf(AlarmManagerScheduler.canScheduleExact(ctx)) }
    var batteryOk by remember { mutableStateOf(!BatteryOptimization.isRestricted(ctx)) }

    fun refresh() {
        notifOk = AppNotifier.canPost(ctx)
        alarmOk = AlarmManagerScheduler.canScheduleExact(ctx)
        batteryOk = !BatteryOptimization.isRestricted(ctx)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            refresh()
            if (!granted) AppNotifier.openSystemSettings(ctx)
        }

    return SetupState(
        listOf(
            SetupItem(
                icon = Icons.Outlined.Notifications,
                title = AppStrings.get(R.string.str_allow_notifications),
                cta = AppStrings.get(R.string.str_allow_notifications_2),
                body = AppStrings.get(R.string.str_so_new_episode_alerts_can_appear),
                granted = notifOk,
                onGrant = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        AppNotifier.openSystemSettings(ctx)
                    }
                },
            ),
            SetupItem(
                icon = Icons.Outlined.Alarm,
                title = AppStrings.get(R.string.str_exact_alarm_for_timely_alerts),
                cta = AppStrings.get(R.string.str_allow_alarm),
                body = AppStrings.get(R.string.str_so_alerts_arrive_right_when_episodes),
                granted = alarmOk,
                onGrant = { AlarmManagerScheduler.openExactAlarmSettings(ctx) },
            ),
            SetupItem(
                icon = Icons.Outlined.BatteryChargingFull,
                title = AppStrings.get(R.string.str_prevent_system_from_stopping_app),
                cta = AppStrings.get(R.string.str_allow_in_background),
                body = AppStrings.get(R.string.str_disable_battery_restrictions_so_the_system),
                granted = batteryOk,
                onGrant = { BatteryOptimization.requestIgnore(ctx) },
            ),
        ),
    )
}
