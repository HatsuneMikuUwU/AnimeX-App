@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.OtherUserProfile
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.DetailActionButton
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.DialogOptionRow
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.PokemonAvatar
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.viewmodel.AnimeinUserProfileViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.boldduotone.MedalRibbonStar
import io.github.wolfeleo2.solaricons.lineduotone.CupStar
import io.github.wolfeleo2.solaricons.lineduotone.Eye
import io.github.wolfeleo2.solaricons.lineduotone.Flag
import io.github.wolfeleo2.solaricons.lineduotone.Gallery
import io.github.wolfeleo2.solaricons.lineduotone.Gamepad
import io.github.wolfeleo2.solaricons.lineduotone.Heart
import io.github.wolfeleo2.solaricons.lineduotone.SmileCircle
import io.github.wolfeleo2.solaricons.lineduotone.StarsMinimalistic
import kotlinx.coroutines.flow.distinctUntilChanged
import io.github.wolfeleo2.solaricons.boldduotone.Heart as HeartBold

@Suppress("UNUSED_PARAMETER")
@Composable
fun AnimeinUserProfileScreen(
    userId: String,
    initialUsername: String? = null,
    initialAvatar: String? = null,
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenFavorites: (userId: String, username: String) -> Unit = { _, _ -> },
    onOpenWaifu: (userId: String, username: String) -> Unit = { _, _ -> },
    onOpenGallery: (userId: String, username: String) -> Unit = { _, _ -> },
    onOpenMedals: (userId: String, username: String) -> Unit = { _, _ -> },
    onOpenPokemon: (userId: String, username: String) -> Unit = { _, _ -> },
    onNeedLogin: () -> Unit,
    viewModel: AnimeinUserProfileViewModel =
        viewModel(
            factory = AnimeinUserProfileViewModel.factory(userId),
            key = userId,
        ),
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val scrollState = rememberScrollState()
    val animeinAccountEnabled by viewModel.animeinAccountEnabled.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val loggedIn = session?.isAuthenticated == true
    val isSelf = loggedIn && !session?.id.isNullOrBlank() && session?.id == userId
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg -> snackbar.show(scope, msg) }
    }

    var reportDialog by remember(userId) { mutableStateOf(false) }
    var unreportDialog by remember(userId) { mutableStateOf(false) }
    var reportReasonIndex by remember(userId) { mutableIntStateOf(0) }
    var reportCustomReason by remember(userId) { mutableStateOf("") }

    val resolvedTitle =
        ui.profile?.username?.takeIf { it.isNotBlank() }
            ?: initialUsername?.takeIf { it.isNotBlank() }
            ?: AppStrings.get(R.string.str_user)
    val resolvedAvatar =
        remember(ui.profile?.image, initialAvatar, Api.activeDomain) {
            ui.profile?.image?.takeIf { it.isNotBlank() }
                ?: PokemonAvatar.resolveUrl(initialAvatar)
                ?: initialAvatar?.takeIf { it.isNotBlank() }
        }

    val reportReasons =
        remember {
            listOf(
                AppStrings.get(R.string.str_report_reason_spam),
                AppStrings.get(R.string.str_report_reason_inappropriate),
                AppStrings.get(R.string.str_report_reason_harassment),
                AppStrings.get(R.string.str_report_reason_other),
            )
        }

    ProfileScaffold(
        title = null,
        onBack = onBack,
        snackbar = snackbar,
        actions =
            if (animeinAccountEnabled && !isSelf && ui.profile != null) {
                {
                    val liked = ui.profile?.likedByMe == true
                    DetailActionButton(
                        enabled = !ui.likeBusy,
                        onClick =
                            hapticClick {
                                if (!loggedIn) {
                                    onNeedLogin()
                                    return@hapticClick
                                }
                                viewModel.toggleLike()
                            },
                    ) {
                        Icon(
                            if (liked) SolarIcons.BoldDuotone.HeartBold.imageVector else SolarIcons.LineDuotone.Heart.imageVector,
                            contentDescription = AppStrings.get(R.string.str_like),
                            tint = if (liked) cs.primary else cs.onSurface,
                        )
                    }
                    val reported = ui.profile?.reportedByMe == true
                    DetailActionButton(
                        enabled = !ui.reportBusy,
                        onClick =
                            hapticClick {
                                if (!loggedIn) {
                                    onNeedLogin()
                                    return@hapticClick
                                }
                                if (reported) {
                                    unreportDialog = true
                                } else {
                                    reportReasonIndex = 0
                                    reportCustomReason = ""
                                    reportDialog = true
                                }
                            },
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.Flag.imageVector,
                            contentDescription =
                                if (reported) {
                                    AppStrings.get(R.string.str_unreport)
                                } else {
                                    AppStrings.get(R.string.str_report)
                                },
                            tint = if (reported) cs.error else cs.onSurface,
                        )
                    }
                }
            } else {
                null
            },
        tabs = null,
        refreshing = ui.pullRefreshing,
        onRefresh = { viewModel.refresh() },
    ) {
        val current = ui.profile
        if (current == null && ui.profileError != null) {
            StatsPlaceholder(
                loading = false,
                onRetry = { viewModel.retryProfile() },
                message = AppStrings.get(R.string.str_failed_to_load_profile),
                detail = ui.profileError,
            )
        } else {
            ProfileContent(
                info =
                    ProfileInfo(
                        name = resolvedTitle,
                        picture = resolvedAvatar,
                        joined = current?.dateJoin?.let(::formatAnimeinJoinDate),
                        badges =
                            current?.rankBattle?.takeIf { it > 0 }?.let { listOf("Rank #$it") }
                                ?: emptyList(),
                    ),
                tab = 0,
                scrollState = scrollState,
            ) {
                if (current == null) {
                    OtherUserProfilePlaceholder()
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
                        OtherUserStatsSection(
                            profile = current,
                            loadedFavorites = if (ui.favLoaded) ui.favorites.size else null,
                            hasMoreFavorites = ui.favHasMore,
                        )
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            SectionTitle(AppStrings.get(R.string.str_profile_collection_activity))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                AccountActionRow(
                                    index = 0,
                                    count = 5,
                                    icon = SolarIcons.LineDuotone.Heart.imageVector,
                                    title = AppStrings.get(R.string.str_favorites),
                                    subtitle =
                                        AppStrings.get(
                                            R.string.fmt_profile_user_favorites_subtitle,
                                            resolvedTitle,
                                        ),
                                    onClick = { onOpenFavorites(userId, resolvedTitle) },
                                )
                                AccountActionRow(
                                    index = 1,
                                    count = 5,
                                    icon = SolarIcons.LineDuotone.Gamepad.imageVector,
                                    title = AppStrings.get(R.string.str_profile_pokemon),
                                    subtitle = AppStrings.get(
                                        R.string.fmt_profile_user_pokemon_subtitle,
                                        resolvedTitle,
                                    ),
                                    onClick = { onOpenPokemon(userId, resolvedTitle) },
                                )
                                AccountActionRow(
                                    index = 2,
                                    count = 5,
                                    icon = SolarIcons.LineDuotone.SmileCircle.imageVector,
                                    title = AppStrings.get(R.string.str_waifu_collection),
                                    subtitle = AppStrings.get(R.string.fmt_profile_user_waifu_subtitle, resolvedTitle),
                                    onClick = { onOpenWaifu(userId, resolvedTitle) },
                                )
                                AccountActionRow(
                                    index = 3,
                                    count = 5,
                                    icon = SolarIcons.LineDuotone.Gallery.imageVector,
                                    title = AppStrings.get(R.string.str_profile_gallery),
                                    subtitle = AppStrings.get(
                                        R.string.fmt_profile_user_gallery_subtitle,
                                        resolvedTitle,
                                    ),
                                    onClick = { onOpenGallery(userId, resolvedTitle) },
                                )
                                AccountActionRow(
                                    index = 4,
                                    count = 5,
                                    icon = SolarIcons.BoldDuotone.MedalRibbonStar.imageVector,
                                    title = AppStrings.get(R.string.str_profile_medals),
                                    subtitle = AppStrings.get(R.string.str_profile_medals_subtitle),
                                    onClick = { onOpenMedals(userId, resolvedTitle) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (reportDialog) {
        val isOther = reportReasonIndex == reportReasons.lastIndex
        AppDialog(
            icon = SolarIcons.LineDuotone.Flag.imageVector,
            title = AppStrings.get(R.string.str_report_profile),
            onDismiss = { if (!ui.reportBusy) reportDialog = false },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    reportReasons.forEachIndexed { index, label ->
                        DialogOptionRow(
                            label = label,
                            selected = reportReasonIndex == index,
                            onClick = { if (!ui.reportBusy) reportReasonIndex = index },
                        )
                    }
                    if (isOther) {
                        val reasonState = rememberTextFieldState(initialText = reportCustomReason)
                        LaunchedEffect(reasonState) {
                            snapshotFlow { reasonState.text.toString() }.collect { reportCustomReason = it }
                        }
                        OutlinedTextField(
                            state = reasonState,
                            placeholder = { Text(AppStrings.get(R.string.str_report_reason_hint)) },
                            lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
                            enabled = !ui.reportBusy,
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        )
                    }
                }
            },
            confirmButton = {
                DialogDestructiveButton(AppStrings.get(R.string.str_report)) {
                    if (ui.reportBusy) return@DialogDestructiveButton
                    val reason =
                        if (isOther) {
                            reportCustomReason.trim().ifEmpty { reportReasons[reportReasonIndex] }
                        } else {
                            reportReasons[reportReasonIndex]
                        }
                    viewModel.reportProfile(reason) {
                        reportDialog = false
                    }
                }
            },
            dismissButton = { DialogCancelButton { if (!ui.reportBusy) reportDialog = false } },
        )
    }

    if (unreportDialog) {
        AppDialog(
            icon = SolarIcons.LineDuotone.Flag.imageVector,
            title = AppStrings.get(R.string.str_unreport_profile_title),
            onDismiss = { if (!ui.reportBusy) unreportDialog = false },
            text = {
                Text(
                    AppStrings.get(R.string.str_unreport_profile_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
            },
            confirmButton = {
                DialogConfirmButton(AppStrings.get(R.string.str_unreport)) {
                    if (ui.reportBusy) return@DialogConfirmButton
                    viewModel.unreportProfile {
                        unreportDialog = false
                    }
                }
            },
            dismissButton = { DialogCancelButton { if (!ui.reportBusy) unreportDialog = false } },
        )
    }
}

@Composable
private fun OtherUserStatsSection(
    profile: OtherUserProfile,
    loadedFavorites: Int?,
    hasMoreFavorites: Boolean,
) {
    val cs = MaterialTheme.colorScheme
    val favValue =
        when {
            profile.favoriteCount > 0 -> formatCount(profile.favoriteCount.toLong())
            loadedFavorites == null -> "0"
            hasMoreFavorites -> "${formatCount(loadedFavorites.toLong())}+"
            else -> formatCount(loadedFavorites.toLong())
        }

    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HighlightTile(
                SolarIcons.LineDuotone.Heart.imageVector,
                favValue,
                AppStrings.get(R.string.str_favorites),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
            HighlightTile(
                SolarIcons.LineDuotone.Eye.imageVector,
                formatCount(profile.views),
                AppStrings.get(R.string.str_profile_views),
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
                SolarIcons.LineDuotone.StarsMinimalistic.imageVector,
                formatCount(profile.likes),
                AppStrings.get(R.string.str_profile_likes),
                cs.tertiaryContainer,
                cs.onTertiaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
            HighlightTile(
                SolarIcons.LineDuotone.CupStar.imageVector,
                formatCount(profile.contribs),
                AppStrings.get(R.string.str_profile_contribs),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
fun AnimeinUserFavoritesScreen(
    userId: String,
    username: String = "",
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    viewModel: AnimeinUserProfileViewModel =
        viewModel(
            factory = AnimeinUserProfileViewModel.factory(userId),
            key = userId,
        ),
) {
    val snackbar = remember { SnackbarHostState() }
    val scrollState = rememberScrollState()
    val artworkOverrides by viewModel.artworkOverrides.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    LaunchedEffect(ui.favLoaded, ui.favHasMore, scrollState) {
        if (!ui.favLoaded || !ui.favHasMore) return@LaunchedEffect
        snapshotFlow {
            scrollState.maxValue > 0 && scrollState.value >= scrollState.maxValue - 400
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) {
                viewModel.loadMoreFavorites()
            }
        }
    }

    val title =
        if (username.isNotBlank()) {
            "${AppStrings.get(R.string.str_favorites)} • $username"
        } else {
            AppStrings.get(R.string.str_favorites)
        }

    ProfileScaffold(
        title = title,
        onBack = onBack,
        snackbar = snackbar,
        tabs = null,
        refreshing = ui.pullRefreshing,
        onRefresh = { viewModel.refresh() },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(top = LocalTopInset.current + 16.dp, bottom = LocalBottomInset.current + 16.dp),
        ) {
            AnimeinMovieListSection(
                items = ui.favorites,
                artworkOverrides = artworkOverrides,
                loading = ui.favLoading,
                loaded = ui.favLoaded,
                error = ui.favError,
                loadingMore = ui.favLoadingMore,
                emptyIcon = SolarIcons.LineDuotone.Heart.imageVector,
                emptyTitle = AppStrings.get(R.string.str_no_animein_favorites),
                emptyDescription = AppStrings.get(R.string.str_no_public_favorites_desc),
                errorMessage = AppStrings.get(R.string.str_failed_to_load_animein_favorites),
                onRetry = { viewModel.retryFavorites() },
                onOpenDetail = onOpenDetail,
            )
        }
    }
}

@Composable
private fun OtherUserProfilePlaceholder() {
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HighlightTilePlaceholder(BentoTileShape, Modifier.weight(1f))
                HighlightTilePlaceholder(BentoTileShape, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HighlightTilePlaceholder(BentoTileShape, Modifier.weight(1f))
                HighlightTilePlaceholder(BentoTileShape, Modifier.weight(1f))
            }
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(
                "Koleksi & Aktivitas",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                modifier =
                    Modifier
                        .fillMaxWidth(0.42f)
                        .padding(start = 8.dp, bottom = 12.dp)
                        .defaultPlaceholder(),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(2) { index ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(groupedShape(index, 2))
                            .cardBackground()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(Modifier.size(48.dp).clip(CircleShape).defaultPlaceholder())
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Placeholder title",
                                Modifier.fillMaxWidth(0.42f).defaultPlaceholder(),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                            )
                            Text(
                                "Placeholder subtitle",
                                Modifier.fillMaxWidth(0.75f).defaultPlaceholder(),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                            )
                        }
                        Box(Modifier.size(20.dp).clip(CircleShape).defaultPlaceholder())
                    }
                }
            }
        }
    }
}

@Composable
private fun HighlightTilePlaceholder(
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .clip(shape)
            .cardBackground()
            .padding(20.dp),
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).defaultPlaceholder())
        Spacer(Modifier.height(12.dp))
        Text(
            "000",
            Modifier.fillMaxWidth(0.45f).defaultPlaceholder(),
            style = MaterialTheme.typography.headlineLarge,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Placeholder",
            Modifier.fillMaxWidth(0.65f).defaultPlaceholder(),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
        )
    }
}
