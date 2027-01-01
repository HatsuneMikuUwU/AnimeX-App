@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.api.AniZipEpisode
import com.uwu.animex.data.api.Translator
import com.uwu.animex.data.local.AppLanguagePrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.model.Movie
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.coverOrPoster
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.resolvedPoster
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.Translate
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
internal fun YouTubeDescriptionSheetPanel(
    headerTitle: String,
    animeTitle: String,
    epNumber: String?,
    epMeta: AniZipEpisode?,
    movie: Movie?,
    viewsText: String?,
    dateText: String?,
    hideStats: Boolean,
    onOpenAnime: (() -> Unit)?,
    onClose: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var dragY by remember { mutableFloatStateOf(0f) }
    val dismissPx = with(LocalDensity.current) { 96.dp.toPx() }

    val autoTranslate by AppLanguagePrefs.autoTranslate.collectAsStateWithLifecycle()
    val overview = epMeta?.overview?.trim()?.takeIf { it.isNotBlank() }
    var showTranslated by rememberSaveable(headerTitle) { mutableStateOf(false) }
    val effectiveShowTranslated = autoTranslate || showTranslated
    var translatedOverview by remember(overview) { mutableStateOf(overview?.let { Translator.cached(it) }) }
    var translating by remember(overview) { mutableStateOf(false) }

    LaunchedEffect(effectiveShowTranslated, autoTranslate, overview) {
        if (!effectiveShowTranslated || overview == null) return@LaunchedEffect
        val cached = Translator.cached(overview)
        if (cached != null) {
            translatedOverview = cached
            return@LaunchedEffect
        }
        if (translatedOverview != null) return@LaunchedEffect
        if (autoTranslate) {
            delay(250L)
        }
        translating = true
        val res = Translator.toIndonesian(listOf(overview), skipRecentlyFailed = autoTranslate)
        translatedOverview = res.firstOrNull()
        if (translatedOverview == null && !autoTranslate) showTranslated = false
        translating = false
    }

    BackHandler { onClose() }

    Surface(
        color = cs.background,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        shadowElevation = 8.dp,
        modifier =
            Modifier
                .fillMaxSize()
                .offset { IntOffset(0, dragY.roundToInt().coerceAtLeast(0)) },
    ) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                val close = dragY > dismissPx
                                dragY = 0f
                                if (close) onClose()
                            },
                            onDragCancel = { dragY = 0f },
                        ) { _, delta -> dragY += delta }
                    },
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(cs.onSurface.copy(alpha = 0.28f)),
                    )
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        AppStrings.get(R.string.str_description),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp),
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = hapticClick(block = onClose), shapes = IconButtonDefaults.shapes()) {
                        Icon(SolarIcons.LineDuotone.CloseCircle.imageVector, contentDescription = null)
                    }
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = cs.onSurface.copy(alpha = 0.10f))

            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    headerTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )

                val scoreVal =
                    (epMeta?.rating?.takeIf { it.isNotBlank() } ?: movie?.score?.takeIf { it.isNotBlank() })
                        ?.replace('.', ',') ?: "—"
                val countVal =
                    if (hideStats) {
                        "—"
                    } else {
                        viewsText?.removeSuffix(" ditonton")?.removeSuffix(" views")
                            ?: movie?.favorites?.takeIf { it.isNotBlank() }?.let { fmtNum(it) }
                            ?: "—"
                    }
                val countLabel = if (viewsText !=
                    null
                ) {
                    AppStrings.get(R.string.str_watched)
                } else {
                    AppStrings.get(R.string.str_favorites)
                }
                val releaseVal = dateText ?: movie?.year?.takeIf { it.isNotBlank() } ?: "—"

                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    YouTubeStatColumn(value = scoreVal, label = AppStrings.get(R.string.str_rating))
                    YouTubeStatColumn(value = countVal, label = countLabel)
                    YouTubeStatColumn(
                        value = releaseVal,
                        label = if (epNumber !=
                            null
                        ) {
                            AppStrings.get(R.string.fmt_released_ep, epNumber)
                        } else {
                            AppStrings.get(R.string.str_releases)
                        },
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = cs.onSurface.copy(alpha = 0.10f))

                if (overview != null) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(cs.onSurface.copy(alpha = 0.06f))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            AppStrings.get(R.string.str_episode_summary),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (effectiveShowTranslated) translatedOverview ?: overview else overview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                        if (!autoTranslate) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(
                                    onClick = hapticClick { if (!translating) showTranslated = !showTranslated },
                                    shapes = ButtonDefaults.shapes(),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                ) {
                                    if (translating) {
                                        AppLoadingIndicator(Modifier.size(16.dp))
                                    } else {
                                        Icon(
                                            SolarIcons.LineDuotone.Translate.imageVector,
                                            null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (showTranslated) {
                                            AppStrings.get(
                                                R.string.str_original_text,
                                            )
                                        } else {
                                            AppStrings.get(R.string.str_translate)
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                    }
                }

                val synopsis = movie?.synopsis?.trim()?.takeIf { it.isNotBlank() }
                if (synopsis != null) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(cs.onSurface.copy(alpha = 0.06f))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            AppStrings.get(R.string.fmt_synopsis_of, animeTitle),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            synopsis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }

                val metaBadges =
                    listOfNotNull(
                        movie?.type?.takeIf { it.isNotBlank() }?.let {
                            AppStrings.get(
                                R.string.fmt_type_value,
                                AppStrings.animeType(it),
                            )
                        },
                        movie?.status?.takeIf { it.isNotBlank() }?.let {
                            AppStrings.get(
                                R.string.fmt_status,
                                AppStrings.airingStatus(it),
                            )
                        },
                        movie?.studio?.takeIf { it.isNotBlank() }?.let { "Studio: $it" },
                        movie?.season?.takeIf { it.isNotBlank() }?.let {
                            AppStrings.get(
                                R.string.fmt_season,
                                AppStrings.animeSeason(it),
                            )
                        },
                        movie
                            ?.duration
                            ?.takeIf {
                                it.isNotBlank()
                            }?.let { AppStrings.get(R.string.fmt_duration_value, AppStrings.animeDuration(it)) },
                    )
                if (metaBadges.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        metaBadges.forEach { badge ->
                            Text(
                                badge,
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurfaceVariant,
                                modifier =
                                    Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(cs.onSurface.copy(alpha = 0.08f))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                if (onOpenAnime != null) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(cs.onSurface.copy(alpha = 0.06f))
                            .clickable(
                                onClick = hapticClick {
                                    onClose()
                                    onOpenAnime()
                                },
                            ).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val sheetOverrides by ArtworkOverrides.overrides.collectAsStateWithLifecycle()
                        Poster(
                            movie?.resolvedPoster(sheetOverrides) ?: movie?.coverOrPoster(sheetOverrides),
                            Modifier.size(44.dp).clip(CircleShape),
                            radius = 22.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(animeTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                AppStrings.get(R.string.str_open_anime_detail_page),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.primary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun YouTubeStatColumn(
    value: String,
    label: String,
) {
    val cs = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
            fontWeight = FontWeight.ExtraBold,
            color = cs.onSurface,
            maxLines = 1,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
