@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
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

internal data class ProfileHeroAction(
    val label: String,
    val icon: ImageVector? = null,
    val primary: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
internal fun ExpressiveConnectedButtonGroup(
    actions: List<ProfileHeroAction>,
    modifier: Modifier = Modifier,
) {
    if (actions.isEmpty()) return
    val outer = 22.dp
    val inner = 8.dp
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        actions.forEachIndexed { index, action ->
            val shape =
                RoundedCornerShape(
                    topStart = if (index == 0) outer else inner,
                    bottomStart = if (index == 0) outer else inner,
                    topEnd = if (index == actions.lastIndex) outer else inner,
                    bottomEnd = if (index == actions.lastIndex) outer else inner,
                )
            val content: @Composable RowScope.() -> Unit = {
                if (action.icon != null) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = action.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (action.primary) {
                Button(
                    onClick = hapticClick(block = action.onClick),
                    shape = shape,
                    modifier = Modifier.weight(1f).height(42.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    content = content,
                )
            } else {
                FilledTonalButton(
                    onClick = hapticClick(block = action.onClick),
                    shape = shape,
                    modifier = Modifier.weight(1f).height(42.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
internal fun ProfileContent(
    info: ProfileInfo,
    tab: Int = 0,
    pagerState: PagerState? = null,
    scrollState: ScrollState = rememberScrollState(),
    heroActions: List<ProfileHeroAction> = emptyList(),
    historyContent: (@Composable () -> Unit)? = null,
    statsContent: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(scrollState)) {
        Spacer(Modifier.height(16.dp + LocalTopInset.current))
        ProfileHero(info, heroActions)
        Spacer(Modifier.height(14.dp))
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
private fun ProfileHero(
    user: ProfileInfo,
    actions: List<ProfileHeroAction> = emptyList(),
) {
    val cs = MaterialTheme.colorScheme
    val pic = user.picture
    val banner = user.banner?.takeIf { it.isNotBlank() }
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(32.dp),
            color = cs.surfaceContainer,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0f to cs.primaryContainer.copy(alpha = if (banner == null) 0.24f else 0f),
                                0.55f to cs.surfaceContainer,
                            ),
                        ),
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
                                .height(132.dp)
                                .background(cs.surfaceContainerHigh),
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
                                            0.5f to Color.Transparent,
                                            1f to cs.surfaceContainer,
                                        ),
                                    ),
                            )
                        }
                        Box(
                            Modifier.padding(top = 68.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ProfileAvatarFrame(pic)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                } else {
                    Spacer(Modifier.height(22.dp))
                    ProfileAvatarFrame(pic)
                    Spacer(Modifier.height(14.dp))
                }
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp),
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
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        user.badges.filter { it.isNotBlank() }.forEach { badge ->
                            InfoPill(SolarIcons.LineDuotone.VerifiedCheck.imageVector, badge, highlighted = true)
                        }
                        user.email?.takeIf { it.isNotBlank() }?.let {
                            InfoPill(SolarIcons.LineDuotone.Letter.imageVector, it)
                        }
                        user.location?.takeIf { it.isNotBlank() }?.let {
                            InfoPill(SolarIcons.LineDuotone.MapPoint.imageVector, it)
                        }
                        user.birthday?.takeIf { it.isNotBlank() }?.let {
                            InfoPill(SolarIcons.LineDuotone.Cake.imageVector, it)
                        }
                        user.gender?.takeIf { it.isNotBlank() }?.let {
                            InfoPill(SolarIcons.LineDuotone.UserRounded.imageVector, it)
                        }
                        user.timeZone?.takeIf { it.isNotBlank() }?.let {
                            InfoPill(SolarIcons.LineDuotone.Earth.imageVector, it)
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
                    if (actions.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        ExpressiveConnectedButtonGroup(actions = actions)
                    }
                    Spacer(Modifier.height(18.dp))
                }
            }
        }
        user.bio?.takeIf { it.isNotBlank() }?.let { bio ->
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
            .clip(RoundedCornerShape(28.dp))
            .background(cs.surfaceContainer)
            .animateContentSize()
            .then(if (canExpand || expanded) Modifier.hapticClick { expanded = !expanded } else Modifier)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .size(36.dp)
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
internal fun InfoPill(
    icon: ImageVector?,
    text: String,
    highlighted: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val bg = if (highlighted) cs.primaryContainer else cs.surfaceContainerHigh
    val fg = if (highlighted) cs.onPrimaryContainer else cs.onSurface
    val tint = if (highlighted) cs.onPrimaryContainer else cs.onSurfaceVariant
    Row(
        Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = tint)
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
        )
    }
}

internal val BentoTileShape = RoundedCornerShape(26.dp)

@Composable
internal fun HighlightTile(
    icon: ImageVector,
    value: String,
    label: String,
    container: Color,
    content: Color,
    shape: Shape = BentoTileShape,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .clip(shape)
            .background(container)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(MaterialShapes.Cookie9Sided.toShape())
                .background(content.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = content)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = content.copy(alpha = 0.82f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
    val visible = remember(slices) { slices.filter { it.value > 0 } }
    var selectedIdx by remember(slices) { mutableStateOf<Int?>(null) }

    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(scheme.surfaceContainer)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
            )
            Text(
                "$total $centerLabel",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
            )
        }
        if (total > 0 && visible.isNotEmpty()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(CircleShape),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                slices.forEachIndexed { idx, sl ->
                    if (sl.value > 0) {
                        val isDim = selectedIdx != null && selectedIdx != idx
                        Box(
                            Modifier
                                .weight(sl.value.toFloat())
                                .fillMaxHeight()
                                .alpha(if (isDim) 0.35f else 1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(sl.bg)
                                .hapticClick {
                                    selectedIdx = if (selectedIdx == idx) null else idx
                                },
                        )
                    }
                }
            }
        } else {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHighest),
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            slices.forEachIndexed { idx, sl ->
                val percent = if (total > 0) "%.0f".format(Locale.US, sl.value * 100f / total) else "0"
                LegendPill(
                    slice = sl,
                    percent = percent,
                    selected = selectedIdx == idx,
                    onClick = { selectedIdx = if (selectedIdx == idx) null else idx },
                )
            }
        }
    }
}

@Composable
private fun LegendPill(
    slice: StatSlice,
    percent: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .clip(CircleShape)
            .background(if (selected) cs.primaryContainer.copy(alpha = 0.45f) else cs.surfaceContainerHigh)
            .then(
                if (selected) {
                    Modifier.border(BorderStroke(1.dp, cs.primary), CircleShape)
                } else {
                    Modifier
                },
            ).hapticClick(onClick = onClick)
            .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(slice.bg))
        Spacer(Modifier.width(6.dp))
        Text(slice.label, style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
        Spacer(Modifier.width(5.dp))
        Text(
            slice.value.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface,
        )
        Spacer(Modifier.width(4.dp))
        Text("$percent%", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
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
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HighlightTile(
                SolarIcons.LineDuotone.Star.imageVector,
                meanScore,
                AppStrings.get(R.string.str_mean_score),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
            HighlightTile(
                SolarIcons.LineDuotone.List.imageVector,
                totalAnime,
                AppStrings.get(R.string.str_total_anime),
                cs.secondaryContainer,
                cs.onSecondaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HighlightTile(
                SolarIcons.LineDuotone.PlayCircle.imageVector,
                episodes,
                AppStrings.get(R.string.str_episode),
                cs.tertiaryContainer,
                cs.onTertiaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
            HighlightTile(
                SolarIcons.LineDuotone.CalendarMark.imageVector,
                daysWatched,
                AppStrings.get(R.string.str_days_watched),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HighlightTile(
                SolarIcons.LineDuotone.ClockCircle.imageVector,
                daysPlanned,
                AppStrings.get(R.string.str_days_planned),
                cs.secondaryContainer,
                cs.onSecondaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
            HighlightTile(
                SolarIcons.LineDuotone.InfoCircle.imageVector,
                standardDeviation,
                AppStrings.get(R.string.str_standard_deviation),
                cs.tertiaryContainer,
                cs.onTertiaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HighlightTile(
                SolarIcons.LineDuotone.Star.imageVector,
                ratedAnime,
                AppStrings.get(R.string.str_rated_anime),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
            HighlightTile(
                SolarIcons.LineDuotone.Repeat.imageVector,
                rewatches,
                AppStrings.get(R.string.str_rewatch),
                cs.secondaryContainer,
                cs.onSecondaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}
