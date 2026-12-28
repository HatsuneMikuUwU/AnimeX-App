@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedNavIcon
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.DetailActionButton
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTabBarOverlay
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.RotatingCookieFrame
import com.uwu.animex.ui.common.SteadyAsyncImage
import com.uwu.animex.ui.common.floatingTabBarSpace
import com.uwu.animex.ui.common.floatingTopBarSpace
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.label
import com.uwu.animex.ui.common.stableNavBarBottomPadding
import com.uwu.animex.ui.navigation.LocalIsTopNavEntry
import com.uwu.animex.ui.theme.LocalWindowLayoutInfo
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Cake
import io.github.wolfeleo2.solaricons.lineduotone.CalendarMark
import io.github.wolfeleo2.solaricons.lineduotone.Chart2
import io.github.wolfeleo2.solaricons.lineduotone.ClockCircle
import io.github.wolfeleo2.solaricons.lineduotone.Earth
import io.github.wolfeleo2.solaricons.lineduotone.History
import io.github.wolfeleo2.solaricons.lineduotone.InfoCircle
import io.github.wolfeleo2.solaricons.lineduotone.Letter
import io.github.wolfeleo2.solaricons.lineduotone.List
import io.github.wolfeleo2.solaricons.lineduotone.Login2
import io.github.wolfeleo2.solaricons.lineduotone.Logout2
import io.github.wolfeleo2.solaricons.lineduotone.MapPoint
import io.github.wolfeleo2.solaricons.lineduotone.PlayCircle
import io.github.wolfeleo2.solaricons.lineduotone.Quote
import io.github.wolfeleo2.solaricons.lineduotone.Repeat
import io.github.wolfeleo2.solaricons.lineduotone.SquareShareLine
import io.github.wolfeleo2.solaricons.lineduotone.Star
import io.github.wolfeleo2.solaricons.lineduotone.UserCircle
import io.github.wolfeleo2.solaricons.lineduotone.UserRounded
import io.github.wolfeleo2.solaricons.lineduotone.VerifiedCheck
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.min
import io.github.wolfeleo2.solaricons.boldduotone.Chart2 as Chart2Bold
import io.github.wolfeleo2.solaricons.boldduotone.History as HistoryBold

private val LocalProfileHasBottomBar = compositionLocalOf { false }

@Composable
internal fun ProfileScaffold(
    title: String? = null,
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
    actions: (@Composable RowScope.() -> Unit)? = null,
    trailingIcon: ImageVector? = null,
    trailingDescription: String = "",
    trailingTint: Color = Color.Unspecified,
    trailingEnabled: Boolean = true,
    onTrailingClick: () -> Unit = {},
    tabs: ProfileTabState? = null,
    tabItems: List<ProfileTab> = profileTabs,
    refreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val isTopEntry = LocalIsTopNavEntry.current
    val tabBackEventState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = tabBackEventState,
        isBackEnabled = isTopEntry && tabs != null && tabs.selected != 0,
        onBackCompleted = { tabs?.onSelect?.invoke(0) },
    )
    val useNavRail = tabs != null && LocalWindowLayoutInfo.current.useNavigationRail
    val showBar = tabs != null && !useNavRail
    val backdrop = rememberBlurBackdrop()
    val topBarSpace = floatingTopBarSpace()
    val bottomInset = if (showBar) floatingTabBarSpace() + 8.dp else stableNavBarBottomPadding()
    val contentPad = PaddingValues(top = topBarSpace, bottom = bottomInset)
    Row(Modifier.fillMaxSize()) {
        if (useNavRail) {
            NavigationRail(containerColor = Color.Transparent) {
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    tabItems.forEachIndexed { i, item ->
                        NavigationRailItem(
                            selected = tabs.selected == i,
                            onClick = hapticClick { tabs.onSelect(i) },
                            icon = {
                                AnimatedNavIcon(
                                    tabs.selected == i,
                                    item.icon,
                                    item.label,
                                    selectedIcon = item.selectedIcon,
                                )
                            },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(screenContainerColor()),
        ) {
            CompositionLocalProvider(LocalProfileHasBottomBar provides showBar) {
                BlurContentBox(contentPad, backdrop) {
                    if (onRefresh != null) {
                        ExpressivePullToRefreshBox(
                            isRefreshing = refreshing,
                            onRefresh = onRefresh,
                            modifier = Modifier.fillMaxSize(),
                        ) { content() }
                    } else {
                        content()
                    }
                }
            }
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title =
                    title
                        ?.takeIf { it.isNotBlank() }
                        ?.let { text ->
                            { Text(text, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        },
                actions = actions,
                trailingIcon = trailingIcon,
                trailingDescription = trailingDescription,
                trailingTint = trailingTint,
                trailingEnabled = trailingEnabled,
                onTrailingClick = onTrailingClick,
                modifier = Modifier.align(Alignment.TopCenter),
            )
            if (showBar) {
                FloatingTabBarOverlay(
                    items = tabItems,
                    selectedIndex = { tabs.selected },
                    onSelected = tabs.onSelect,
                    backdrop = backdrop,
                    label = { it.label },
                    icon = { item, i ->
                        AnimatedNavIcon(tabs.selected == i, item.icon, item.label, selectedIcon = item.selectedIcon)
                    },
                )
            }
            FloatingBulletinHost(
                snackbar,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset),
                backdrop = backdrop,
            )
        }
    }
}

@Composable
internal fun LoginPrompt(
    title: String,
    description: String,
    buttonText: String,
    busy: Boolean,
    onLogin: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val shape = MaterialShapes.Cookie12Sided.toShape()
    Column(
        Modifier.fillMaxSize().padding(top = LocalTopInset.current, bottom = LocalBottomInset.current).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(144.dp).clip(shape).background(cs.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                SolarIcons.LineDuotone.UserCircle.imageVector,
                contentDescription = null,
                modifier = Modifier.size(76.dp),
                tint = cs.onPrimaryContainer,
            )
        }
        Spacer(Modifier.height(28.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            description,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        if (busy) {
            AppLoadingIndicator()
        } else {
            Button(
                onClick = hapticClick(block = onLogin),
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.heightIn(min = 56.dp),
                contentPadding = PaddingValues(horizontal = 28.dp),
            ) {
                Icon(
                    SolarIcons.LineDuotone.Login2.imageVector,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(buttonText, fontWeight = FontWeight.Bold)
            }
        }
    }
}

internal class ProfileInfo(
    val name: String?,
    val picture: String?,
    val banner: String? = null,
    val bio: String? = null,
    val email: String? = null,
    val location: String? = null,
    val birthday: String? = null,
    val gender: String? = null,
    val timeZone: String? = null,
    val joined: String? = null,
    val badges: List<String> = emptyList(),
)

@Composable
internal fun ProfileActions(
    openLabel: String,
    onOpen: () -> Unit,
    onLogout: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    DetailActionButton(enabled = true, onClick = hapticClick(block = onOpen)) {
        Icon(SolarIcons.LineDuotone.SquareShareLine.imageVector, contentDescription = openLabel, tint = cs.onSurface)
    }
    DetailActionButton(enabled = true, onClick = hapticClick(block = onLogout)) {
        Icon(
            SolarIcons.LineDuotone.Logout2.imageVector,
            contentDescription = AppStrings.get(R.string.str_log_out),
            tint = cs.error,
        )
    }
}

@Composable
internal fun ProfileContent(
    info: ProfileInfo,
    tab: Int = 0,
    pagerState: PagerState? = null,
    scrollState: ScrollState = rememberScrollState(),
    historyContent: (@Composable () -> Unit)? = null,
    statsContent: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(scrollState)) {
        Spacer(Modifier.height(16.dp + LocalTopInset.current))
        ProfileHero(info)
        Spacer(Modifier.height(if (!info.bio.isNullOrBlank()) 12.dp else 24.dp))
        if (historyContent != null && pagerState != null) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = true,
                overscrollEffect = null,
                beyondViewportPageCount = 1,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth(),
            ) { page ->
                if (page == 1) historyContent() else statsContent()
            }
        } else {
            AnimatedContent(
                targetState = historyContent != null && tab == 1,
                transitionSpec = { AppMotion.fadeThrough() },
                label = "profile-tab",
            ) { showHistory ->
                if (showHistory) historyContent?.invoke() else statsContent()
            }
        }

        Spacer(Modifier.height((if (LocalProfileHasBottomBar.current) 8.dp else 16.dp) + LocalBottomInset.current))
    }
}

internal data class ProfileTab(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

internal class ProfileTabState(
    val selected: Int,
    val onSelect: (Int) -> Unit,
)

private val profileTabs: List<ProfileTab>
    get() =
        listOf(
            ProfileTab(
                AppStrings.get(R.string.str_statistics),
                SolarIcons.LineDuotone.Chart2.imageVector,
                SolarIcons.BoldDuotone.Chart2Bold.imageVector,
            ),
            ProfileTab(
                AppStrings.get(R.string.str_history),
                SolarIcons.LineDuotone.History.imageVector,
                SolarIcons.BoldDuotone.HistoryBold.imageVector,
            ),
        )

@Composable
private fun ProfileHero(user: ProfileInfo) {
    val cs = MaterialTheme.colorScheme
    val bg = screenContainerColor()
    val pic = user.picture
    val banner = user.banner?.takeIf { it.isNotBlank() }
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (banner != null) {
            Box(
                Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(156.dp)
                        .clip(RoundedCornerShape(30.dp))
                        .background(cs.surfaceContainer),
                ) {
                    SteadyAsyncImage(
                        url = banner,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.45f to Color.Transparent,
                                    1f to bg.copy(alpha = 0.6f),
                                ),
                            ),
                    )
                }
                Box(
                    Modifier.padding(top = 84.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ProfileAvatarFrame(pic)
                }
            }
            Spacer(Modifier.height(14.dp))
        } else {
            ProfileAvatarFrame(pic)
            Spacer(Modifier.height(20.dp))
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                user.name ?: AppStrings.get(R.string.settings_loading_wait),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                user.badges.filter { it.isNotBlank() }.forEach { badge ->
                    InfoPill(SolarIcons.LineDuotone.VerifiedCheck.imageVector, badge, highlighted = true)
                }
                user.email?.takeIf { it.isNotBlank() }?.let { InfoPill(SolarIcons.LineDuotone.Letter.imageVector, it) }
                user.location?.takeIf { it.isNotBlank() }?.let {
                    InfoPill(
                        SolarIcons.LineDuotone.MapPoint.imageVector,
                        it,
                    )
                }
                user.birthday?.takeIf { it.isNotBlank() }?.let { InfoPill(SolarIcons.LineDuotone.Cake.imageVector, it) }
                user.gender?.takeIf { it.isNotBlank() }?.let {
                    InfoPill(
                        SolarIcons.LineDuotone.UserRounded.imageVector,
                        it,
                    )
                }
                user.timeZone?.takeIf { it.isNotBlank() }?.let {
                    InfoPill(
                        SolarIcons.LineDuotone.Earth.imageVector,
                        it,
                    )
                }
                InfoPill(
                    SolarIcons.LineDuotone.ClockCircle.imageVector,
                    if (user.joined != null) {
                        AppStrings.get(R.string.fmt_joined_since, user.joined)
                    } else {
                        AppStrings.get(R.string.settings_loading_wait)
                    },
                )
            }
        }
        user.bio?.takeIf { it.isNotBlank() }?.let { bio ->
            Spacer(Modifier.height(16.dp))
            ProfileBioCard(bio)
        }
    }
}

@Composable
private fun ProfileAvatarFrame(pic: String?) {
    val cs = MaterialTheme.colorScheme
    RotatingCookieFrame {
        if (!pic.isNullOrBlank()) {
            SteadyAsyncImage(
                url = pic,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                SolarIcons.LineDuotone.UserCircle.imageVector,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = cs.onPrimary,
            )
        }
    }
}

@Composable
private fun ProfileBioCard(bio: String) {
    val cs = MaterialTheme.colorScheme
    var expanded by remember(bio) { mutableStateOf(false) }
    var canExpand by remember(bio) { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(cs.surfaceContainer)
            .animateContentSize()
            .then(if (canExpand || expanded) Modifier.hapticClick { expanded = !expanded } else Modifier)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(MaterialShapes.Cookie9Sided.toShape())
                    .background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    SolarIcons.LineDuotone.Quote.imageVector,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = cs.onPrimaryContainer,
                )
            }
            Text(
                AppStrings.get(R.string.settings_about),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = cs.primary,
            )
        }
        Text(
            bio,
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurface,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result ->
                if (!expanded && result.hasVisualOverflow) canExpand = true
            },
        )
        if (canExpand || expanded) {
            Text(
                AppStrings.get(if (expanded) R.string.str_show_less else R.string.str_read_more),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = cs.primary,
            )
        }
    }
}

internal fun prettyDate(
    raw: String,
    from: String,
    to: String,
): String =
    runCatching {
        val d = SimpleDateFormat(from, Locale.US).parse(raw)
        SimpleDateFormat(to, Locale.getDefault()).format(requireNotNull(d))
    }.getOrDefault(raw)

@Composable
private fun InfoPill(
    icon: ImageVector,
    text: String,
    highlighted: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val bg = if (highlighted) cs.secondaryContainer else cs.surfaceContainer
    val fg = if (highlighted) cs.onSecondaryContainer else cs.onSurface
    val tint = if (highlighted) cs.onSecondaryContainer else cs.onSurfaceVariant
    Row(
        Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = tint)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

@Composable
internal fun HighlightTile(
    icon: ImageVector,
    value: String,
    label: String,
    container: Color,
    content: Color,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .clip(shape)
            .background(container)
            .padding(20.dp),
    ) {
        Box(
            Modifier.size(48.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(content),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = container)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = content,
            maxLines = 1,
        )
        Text(label, style = MaterialTheme.typography.labelLarge, color = content.copy(alpha = 0.8f))
    }
}

internal class StatSlice(
    val label: String,
    val value: Int,
    val bg: Color,
)

@Composable
internal fun DonutCard(
    title: String,
    centerLabel: String,
    slices: List<StatSlice>,
) {
    val scheme = MaterialTheme.colorScheme
    val total = slices.sumOf { it.value }

    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(scheme.surfaceContainer)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title,
            Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        DonutChart(slices) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    total.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    centerLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            slices.forEach { sl ->
                val percent = if (total > 0) "%.0f".format(Locale.US, sl.value * 100f / total) else "0"
                LegendPill(sl, percent)
            }
        }
    }
}

@Composable
private fun LegendPill(
    slice: StatSlice,
    percent: String,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .clip(CircleShape)
            .background(cs.surfaceContainerHighest)
            .padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(slice.bg))
        Spacer(Modifier.width(8.dp))
        Text(slice.label, style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
        Spacer(Modifier.width(6.dp))
        Text(
            slice.value.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface,
        )
        Spacer(Modifier.width(4.dp))
        Text("$percent%", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
    }
}

private const val CHART_DEGREES = 340f

private const val CHART_START_ANGLE = 100f

@Composable
private fun DonutChart(
    slices: List<StatSlice>,
    center: @Composable () -> Unit,
) {
    val total = slices.sumOf { it.value }
    val visible = remember(slices) { slices.filter { it.value > 0 } }
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    BoxWithConstraints(Modifier.size(196.dp).padding(20.dp), contentAlignment = Alignment.Center) {
        val canvasSize = min(constraints.maxWidth, constraints.maxHeight)
        val canvasSizeDp = with(LocalDensity.current) { canvasSize.toDp() }
        val sliceWidth = with(LocalDensity.current) { 18.dp.toPx() }
        Canvas(Modifier.size(canvasSizeDp)) {
            drawArc(
                color = track,
                startAngle = CHART_START_ANGLE,
                sweepAngle = CHART_DEGREES,
                useCenter = false,
                size = Size(canvasSize.toFloat(), canvasSize.toFloat()),
                style = Stroke(width = sliceWidth, cap = StrokeCap.Round),
            )
            if (total > 0) {
                var start = CHART_START_ANGLE
                visible.forEach { sl ->
                    val angle = CHART_DEGREES * sl.value / total
                    drawArc(
                        color = sl.bg,
                        startAngle = start,
                        sweepAngle = angle,
                        useCenter = false,
                        size = Size(canvasSize.toFloat(), canvasSize.toFloat()),
                        style = Stroke(width = sliceWidth, cap = StrokeCap.Round),
                    )
                    start += angle
                }
            }
        }
        center()
    }
}

@Composable
internal fun TrackerHighlightGrid(
    meanScore: String,
    totalAnime: String,
    episodes: String,
    daysWatched: String,
    daysPlanned: String,
    standardDeviation: String,
    ratedAnime: String,
    rewatches: String,
) {
    val cs = MaterialTheme.colorScheme
    val big = 36.dp
    val small = 12.dp
    val topLeaning = RoundedCornerShape(topStart = big, topEnd = small, bottomEnd = big, bottomStart = small)
    val topMirrored = RoundedCornerShape(topStart = small, topEnd = big, bottomEnd = small, bottomStart = big)
    val midLeaning = RoundedCornerShape(topStart = small, topEnd = big, bottomEnd = big, bottomStart = small)
    val midMirrored = RoundedCornerShape(topStart = big, topEnd = small, bottomEnd = small, bottomStart = big)
    val botLeaning = RoundedCornerShape(topStart = small, topEnd = big, bottomEnd = small, bottomStart = big)
    val botMirrored = RoundedCornerShape(topStart = big, topEnd = small, bottomEnd = big, bottomStart = small)
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HighlightTile(
                SolarIcons.LineDuotone.Star.imageVector,
                meanScore,
                AppStrings.get(R.string.str_mean_score),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                topLeaning,
                Modifier.weight(1f).fillMaxHeight(),
            )
            HighlightTile(
                SolarIcons.LineDuotone.List.imageVector,
                totalAnime,
                AppStrings.get(R.string.str_total_anime),
                cs.secondaryContainer,
                cs.onSecondaryContainer,
                topMirrored,
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HighlightTile(
                SolarIcons.LineDuotone.PlayCircle.imageVector,
                episodes,
                AppStrings.get(R.string.str_episode),
                cs.tertiaryContainer,
                cs.onTertiaryContainer,
                midLeaning,
                Modifier.weight(1f).fillMaxHeight(),
            )
            HighlightTile(
                SolarIcons.LineDuotone.CalendarMark.imageVector,
                daysWatched,
                AppStrings.get(R.string.str_days_watched),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                midMirrored,
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HighlightTile(
                SolarIcons.LineDuotone.ClockCircle.imageVector,
                daysPlanned,
                AppStrings.get(R.string.str_days_planned),
                cs.secondaryContainer,
                cs.onSecondaryContainer,
                midLeaning,
                Modifier.weight(1f).fillMaxHeight(),
            )
            HighlightTile(
                SolarIcons.LineDuotone.InfoCircle.imageVector,
                standardDeviation,
                AppStrings.get(R.string.str_standard_deviation),
                cs.tertiaryContainer,
                cs.onTertiaryContainer,
                midMirrored,
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HighlightTile(
                SolarIcons.LineDuotone.Star.imageVector,
                ratedAnime,
                AppStrings.get(R.string.str_rated_anime),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                botLeaning,
                Modifier.weight(1f).fillMaxHeight(),
            )
            HighlightTile(
                SolarIcons.LineDuotone.Repeat.imageVector,
                rewatches,
                AppStrings.get(R.string.str_rewatch),
                cs.secondaryContainer,
                cs.onSecondaryContainer,
                botMirrored,
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}
