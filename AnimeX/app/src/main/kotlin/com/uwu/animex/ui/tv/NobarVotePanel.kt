@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.uwu.animex.ui.tv

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.data.tv.TvVoteCandidate
import com.uwu.animex.data.tv.TvVoteCatalogEpisode
import com.uwu.animex.data.tv.TvVoteCatalogMovie
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.player.PlayerGlassPanelFill
import com.uwu.animex.ui.viewmodel.NobarVoteTab
import com.uwu.animex.ui.viewmodel.NobarVoteUiState
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowRight
import io.github.wolfeleo2.solaricons.lineduotone.ArrowLeft
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.Checklist
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.Magnifier
import io.github.wolfeleo2.solaricons.lineduotone.Refresh
import kotlinx.coroutines.flow.distinctUntilChanged
import top.yukonga.miuix.kmp.glass.glassPress
import top.yukonga.miuix.kmp.squircle.squircleClip

@Composable
internal fun NobarVotePanel(
    voteState: NobarVoteUiState,
    onDismiss: () -> Unit,
    onBack: () -> Unit,
    onReload: () -> Unit,
    onOpenSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onLoadMoreMovies: () -> Unit,
    onSelectMovie: (TvVoteCatalogMovie) -> Unit,
    onLoadMoreEpisodes: () -> Unit,
    onSelectEpisode: (TvVoteCatalogEpisode) -> Unit,
    onConfirmEpisodeVote: () -> Unit,
    onToggleCandidateVote: (String) -> Unit,
) {
    AnimatedVisibility(
        visible = voteState.panelOpen,
        enter = AppMotion.slideInEnd(),
        exit = AppMotion.slideOutEnd(),
    ) {
        val canVote = voteState.canVoteNow()
        val snap = voteState.snapshot

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        ) {
            Surface(
                modifier =
                    Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .widthIn(min = 320.dp, max = 380.dp)
                        .pointerInput(Unit) { detectTapGestures { } },
                shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
                color = PlayerGlassPanelFill,
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .imePadding(),
                ) {
                    // Header row
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (voteState.tab != NobarVoteTab.VOTES) {
                            NobarGlassCircleButton(
                                icon = SolarIcons.LineDuotone.ArrowLeft.imageVector,
                                contentDescription = stringResource(R.string.str_back),
                                onClick = onBack,
                            )
                        }
                        Text(
                            text =
                                when (voteState.tab) {
                                    NobarVoteTab.VOTES -> stringResource(R.string.nobar_vote_list)
                                    NobarVoteTab.SEARCH -> stringResource(R.string.nobar_vote_search_title)
                                    NobarVoteTab.EPISODES ->
                                        voteState.selectedMovie?.movieTitle?.takeIf { it.isNotBlank() }
                                            ?: stringResource(R.string.nobar_vote_pick_episode)
                                },
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(
                                start = if (voteState.tab ==
                                    NobarVoteTab.VOTES
                                ) {
                                    6.dp
                                } else {
                                    0.dp
                                },
                            ),
                        )
                        if (voteState.tab == NobarVoteTab.VOTES) {
                            NobarGlassCircleButton(
                                icon = SolarIcons.LineDuotone.Magnifier.imageVector,
                                contentDescription = stringResource(R.string.nobar_vote_search_title),
                                tint = if (canVote) Color.White else Color.White.copy(alpha = 0.42f),
                                onClick = { if (canVote) onOpenSearch() },
                            )
                        }
                        NobarGlassCircleButton(
                            icon = SolarIcons.LineDuotone.Refresh.imageVector,
                            contentDescription = null,
                            onClick = onReload,
                        )
                        NobarGlassCircleButton(
                            icon = SolarIcons.LineDuotone.CloseCircle.imageVector,
                            contentDescription = stringResource(R.string.str_close),
                            onClick = onDismiss,
                        )
                    }

                    // Rules & status info (hidden during anime search for more list space)
                    if (voteState.tab != NobarVoteTab.SEARCH) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (snap != null && snap.enabled) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text =
                                            stringResource(
                                                R.string.nobar_vote_rules,
                                                snap.nextThreshold,
                                                snap.switchThreshold,
                                            ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.92f),
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }

                            val bannerText =
                                when (voteState.tab) {
                                    NobarVoteTab.VOTES -> voteState.statusMessage
                                    NobarVoteTab.EPISODES ->
                                        voteState.catalogError
                                            ?: if (voteState.catalogLoading) {
                                                stringResource(R.string.nobar_vote_loading)
                                            } else {
                                                stringResource(R.string.nobar_vote_pick_episode_hint)
                                            }
                                    NobarVoteTab.SEARCH -> ""
                                }
                            if (bannerText.isNotBlank()) {
                                Text(
                                    text = bannerText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.74f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Search field (only in SEARCH tab)
                    if (voteState.tab == NobarVoteTab.SEARCH) {
                        VoteSearchBar(
                            query = voteState.searchQuery,
                            onQueryChange = onSearchQueryChange,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }

                    // Main body per tab
                    when (voteState.tab) {
                        NobarVoteTab.VOTES -> {
                            VoteCandidatesContent(
                                voteState = voteState,
                                canVote = canVote,
                                onToggleCandidateVote = onToggleCandidateVote,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            )
                        }

                        NobarVoteTab.SEARCH -> {
                            VoteMovieSearchContent(
                                voteState = voteState,
                                onSelectMovie = onSelectMovie,
                                onLoadMore = onLoadMoreMovies,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            )
                        }

                        NobarVoteTab.EPISODES -> {
                            VoteEpisodePickerContent(
                                voteState = voteState,
                                canVote = canVote,
                                onSelectEpisode = onSelectEpisode,
                                onLoadMore = onLoadMoreEpisodes,
                                onConfirm = onConfirmEpisodeVote,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoteSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textState = rememberTextFieldState(initialText = query)
    val latestQuery by rememberUpdatedState(query)
    val latestOnQueryChange by rememberUpdatedState(onQueryChange)

    LaunchedEffect(query) {
        if (textState.text.toString() != query) {
            textState.setTextAndPlaceCursorAtEnd(query)
        }
    }
    LaunchedEffect(textState) {
        snapshotFlow { textState.text.toString() }
            .distinctUntilChanged()
            .collect { value ->
                if (value != latestQuery) latestOnQueryChange(value)
            }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = GlassBorder,
        modifier = modifier.height(42.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = SolarIcons.LineDuotone.Magnifier.imageVector,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(18.dp),
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    state = textState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth(),
                    decorator = { inner ->
                        if (textState.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.nobar_vote_search_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.55f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        inner()
                    },
                )
            }
            if (textState.text.isNotEmpty()) {
                Surface(
                    onClick =
                        hapticClick {
                            textState.clearText()
                            onQueryChange("")
                        },
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.size(24.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = SolarIcons.LineDuotone.CloseCircle.imageVector,
                            contentDescription = stringResource(R.string.str_close),
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoteCandidatesContent(
    voteState: NobarVoteUiState,
    canVote: Boolean,
    onToggleCandidateVote: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snap = voteState.snapshot
    val candidates = snap?.candidates.orEmpty()

    if (voteState.requesting && snap == null) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            AppLoadingIndicator(modifier = Modifier.size(36.dp))
        }
        return
    }

    if (candidates.isEmpty()) {
        Column(
            modifier = modifier.padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = SolarIcons.LineDuotone.Checklist.imageVector,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.55f),
                modifier = Modifier.size(36.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.nobar_vote_empty),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    val lockedId = snap?.lockedNext?.episodeId
    val myVoteId = snap?.myVoteEpisodeId
    val switchMax = (snap?.switchThreshold ?: 1).coerceAtLeast(1)

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(candidates, key = { it.episodeId }, contentType = { "candidate" }) { item ->
            val isMine = myVoteId == item.episodeId
            val isLocked = lockedId == item.episodeId
            VoteCandidateRow(
                candidate = item,
                isMine = isMine,
                isLockedNext = isLocked,
                progress = (item.votes.toFloat() / switchMax.toFloat()).coerceIn(0f, 1f),
                enabled = canVote,
                onClick = { onToggleCandidateVote(item.episodeId) },
            )
        }
    }
}

@Composable
private fun VoteCandidateRow(
    candidate: TvVoteCandidate,
    isMine: Boolean,
    isLockedNext: Boolean,
    progress: Float,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = hapticClick(block = onClick),
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color =
            if (isMine) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f)
            } else {
                Color.White.copy(alpha = 0.06f)
            },
        border =
            if (isMine) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
            } else {
                GlassBorder
            },
        interactionSource = interactionSource,
        modifier = Modifier.fillMaxWidth().glassPress(interactionSource = interactionSource),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (candidate.imagePoster.startsWith("https://")) {
                AsyncImage(
                    model = candidate.imagePoster,
                    contentDescription = candidate.movieTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 40.dp, height = 54.dp).squircleClip(8.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = candidate.movieTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.nobar_episode_label, candidate.episodeNumber),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                    )
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.5f),
                    )
                    Text(
                        text = stringResource(R.string.nobar_vote_count, candidate.votes),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                    if (isLockedNext) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                        ) {
                            Text(
                                text = stringResource(R.string.nobar_vote_next_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.14f)),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color =
                    if (isMine) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.White.copy(alpha = if (enabled) 0.14f else 0.06f)
                    },
            ) {
                Text(
                    text =
                        if (isMine) {
                            stringResource(R.string.nobar_vote_cancel)
                        } else {
                            stringResource(R.string.nobar_vote_cast)
                        },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color =
                        if (isMine) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            Color.White.copy(alpha = if (enabled) 0.95f else 0.45f)
                        },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun VoteMovieSearchContent(
    voteState: NobarVoteUiState,
    onSelectMovie: (TvVoteCatalogMovie) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (voteState.catalogLoading && voteState.movies.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            AppLoadingIndicator(modifier = Modifier.size(36.dp))
        }
        return
    }

    if (voteState.movies.isEmpty()) {
        Box(modifier = modifier.padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                text = voteState.catalogError ?: stringResource(R.string.nobar_vote_no_results),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f),
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(voteState.movies, key = { it.movieId }, contentType = { "movie" }) { movie ->
            val interactionSource = remember { MutableInteractionSource() }
            Surface(
                onClick = hapticClick { onSelectMovie(movie) },
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.06f),
                border = GlassBorder,
                interactionSource = interactionSource,
                modifier = Modifier.fillMaxWidth().glassPress(interactionSource = interactionSource),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (movie.imagePoster.startsWith("https://")) {
                        AsyncImage(
                            model = movie.imagePoster,
                            contentDescription = movie.movieTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(width = 38.dp, height = 52.dp).squircleClip(8.dp),
                        )
                    }
                    Text(
                        text = movie.movieTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = SolarIcons.LineDuotone.AltArrowRight.imageVector,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        if (!voteState.moviesCursor.isNullOrBlank()) {
            if (voteState.catalogLoading) {
                items(
                    count = 2,
                    key = { "load_more_movies_placeholder_$it" },
                    contentType = { "movie-placeholder" },
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .defaultPlaceholder(),
                    )
                }
            } else {
                item(key = "load_more_movies", contentType = "footer") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        FilledTonalButton(
                            onClick = hapticClick(block = onLoadMore),
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Text(stringResource(R.string.nobar_vote_more))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoteEpisodePickerContent(
    voteState: NobarVoteUiState,
    canVote: Boolean,
    onSelectEpisode: (TvVoteCatalogEpisode) -> Unit,
    onLoadMore: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val myVoteId = voteState.snapshot?.myVoteEpisodeId

    Column(modifier = modifier) {
        if (voteState.catalogLoading && voteState.episodes.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                AppLoadingIndicator(modifier = Modifier.size(36.dp))
            }
        } else if (voteState.episodes.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = voteState.catalogError ?: stringResource(R.string.nobar_vote_no_episodes),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(voteState.episodes, key = { it.episodeId }, contentType = { "episode" }) { ep ->
                    val isSelected = voteState.selectedEpisodeId == ep.episodeId
                    val isMyVote = myVoteId == ep.episodeId
                    val interactionSource = remember { MutableInteractionSource() }
                    Surface(
                        onClick = hapticClick { onSelectEpisode(ep) },
                        shape = RoundedCornerShape(14.dp),
                        color =
                            if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f)
                            } else {
                                Color.White.copy(alpha = 0.06f)
                            },
                        border =
                            if (isSelected) {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                            } else {
                                GlassBorder
                            },
                        interactionSource = interactionSource,
                        modifier = Modifier.fillMaxWidth().glassPress(interactionSource = interactionSource),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.nobar_episode_label, ep.episodeNumber),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = Color.White,
                                modifier = Modifier.weight(1f),
                            )
                            if (isMyVote) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                ) {
                                    Text(
                                        text = stringResource(R.string.nobar_vote_your_vote),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = SolarIcons.LineDuotone.CheckCircle.imageVector,
                                    contentDescription = stringResource(R.string.nobar_vote_selected),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                if (!voteState.episodesCursor.isNullOrBlank()) {
                    if (voteState.catalogLoading) {
                        items(
                            count = 2,
                            key = { "load_more_episodes_placeholder_$it" },
                            contentType = { "episode-placeholder" },
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .defaultPlaceholder(),
                            )
                        }
                    } else {
                        item(key = "load_more_episodes", contentType = "footer") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                FilledTonalButton(
                                    onClick = hapticClick(block = onLoadMore),
                                    shapes = ButtonDefaults.shapes(),
                                ) {
                                    Text(stringResource(R.string.nobar_vote_more))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sticky confirm button
        val selectedId = voteState.selectedEpisodeId
        val confirmLabel =
            when {
                selectedId != null && selectedId == myVoteId -> stringResource(R.string.nobar_vote_cancel_episode)
                selectedId != null && !myVoteId.isNullOrBlank() -> stringResource(R.string.nobar_vote_move)
                else -> stringResource(R.string.nobar_vote_cast)
            }
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Button(
                onClick = hapticClick(block = onConfirm),
                enabled = selectedId != null && canVote,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(confirmLabel)
            }
        }
    }
}
