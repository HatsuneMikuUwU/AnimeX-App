@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.Movie
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalMiniPlayerInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.ShapedIconBadge
import com.uwu.animex.ui.common.SheetItemSurface
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.formatReadableDate
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.MovieEditInfoViewModel
import java.util.Calendar
import java.util.TimeZone

internal enum class MovieEditField(
    val apiType: String,
    val labelRes: Int,
    val hintRes: Int,
    val icon: ImageVector,
) {
    TITLE(
        apiType = "title",
        labelRes = R.string.str_edit_info_field_title,
        hintRes = R.string.str_edit_info_hint_title,
        icon = Icons.Outlined.Title,
    ),
    SYNONYMS(
        apiType = "synonyms",
        labelRes = R.string.str_edit_info_field_synonyms,
        hintRes = R.string.str_edit_info_hint_synonyms,
        icon = Icons.Outlined.Translate,
    ),
    SYNOPSIS(
        apiType = "synopsis",
        labelRes = R.string.str_synopsis,
        hintRes = R.string.str_edit_info_hint_synopsis,
        icon = Icons.Outlined.Description,
    ),
    TYPE(
        apiType = "type",
        labelRes = R.string.str_edit_info_field_type,
        hintRes = R.string.str_edit_info_hint_type,
        icon = Icons.Outlined.Category,
    ),
    AIRED_START(
        apiType = "aired_start",
        labelRes = R.string.str_edit_info_field_aired_start,
        hintRes = R.string.str_edit_info_hint_date,
        icon = Icons.Outlined.Event,
    ),
    AIRED_END(
        apiType = "aired_end",
        labelRes = R.string.str_edit_info_field_aired_end,
        hintRes = R.string.str_edit_info_hint_date,
        icon = Icons.Outlined.EventAvailable,
    ),
    STUDIO(
        apiType = "studio",
        labelRes = R.string.str_edit_info_field_studio,
        hintRes = R.string.str_edit_info_hint_studio,
        icon = Icons.Outlined.Movie,
    ),
    GENRE(
        apiType = "genre",
        labelRes = R.string.str_edit_info_field_genre,
        hintRes = R.string.str_edit_info_hint_genre,
        icon = Icons.Outlined.LocalOffer,
    ),
}

internal val ANIME_TYPES = listOf("TV", "OVA", "Movie", "Special", "ONA", "Music")

private fun Movie.valueFor(field: MovieEditField): String =
    when (field) {
        MovieEditField.TITLE -> title.orEmpty()
        MovieEditField.SYNONYMS -> synonyms.orEmpty()
        MovieEditField.SYNOPSIS -> synopsis.orEmpty()
        MovieEditField.TYPE -> type.orEmpty()
        MovieEditField.AIRED_START -> aired_start.orEmpty()
        MovieEditField.AIRED_END -> aired_end.orEmpty()
        MovieEditField.STUDIO -> studio.orEmpty()
        MovieEditField.GENRE -> genre.orEmpty()
    }.trim()

private fun Movie.displayValueFor(field: MovieEditField): String {
    val raw = valueFor(field)
    if (raw.isBlank()) return ""
    return when (field) {
        MovieEditField.TYPE -> AppStrings.animeType(raw)
        MovieEditField.AIRED_START,
        MovieEditField.AIRED_END,
        -> formatReadableDate(raw) ?: raw
        else -> raw
    }
}

internal fun parseDateParts(raw: String): Triple<String, String, String> {
    val clean = raw.trim()
    val match = Regex("^(\\d{4})-(\\d{1,2})-(\\d{1,2})").find(clean)
    if (match != null) {
        val year = match.groupValues[1].takeUnless { it == "0000" }.orEmpty()
        val month = match.groupValues[2].takeUnless { it == "00" || it == "0" }.orEmpty()
        val day = match.groupValues[3].takeUnless { it == "00" || it == "0" }.orEmpty()
        return Triple(day, month, year)
    }
    return Triple("", "", "")
}

internal fun millisFromDateParts(
    day: String,
    month: String,
    year: String,
): Long? {
    val y = year.toIntOrNull()?.takeIf { it in 1900..2100 } ?: return null
    val m = month.toIntOrNull()?.takeIf { it in 1..12 } ?: 1
    val d = day.toIntOrNull()?.takeIf { it in 1..31 } ?: 1
    return Calendar
        .getInstance(TimeZone.getTimeZone("UTC"))
        .apply {
            clear()
            set(y, m - 1, d)
        }.timeInMillis
}

internal val DigitsOnlyTransformation =
    InputTransformation {
        if (asCharSequence().any { !it.isDigit() }) {
            revertAllChanges()
        }
    }

@Composable
fun MovieEditInfoScreen(
    movieId: String,
    movieTitle: String?,
    onBack: () -> Unit,
    viewModel: MovieEditInfoViewModel =
        viewModel(
            factory = MovieEditInfoViewModel.factory(movieId, movieTitle),
            key = movieId,
        ),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val backdrop = rememberBlurBackdrop()

    var selectedField by remember(movieId) { mutableStateOf<MovieEditField?>(null) }
    var submitAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    LaunchedEffect(selectedField) {
        if (selectedField == MovieEditField.GENRE) {
            viewModel.loadGenresIfNeeded()
        }
    }

    BackHandler(enabled = selectedField != null) {
        if (!ui.submitting) {
            viewModel.clearSubmitError()
            selectedField = null
        }
    }

    val effectiveTitle = ui.movie?.title?.takeIf { it.isNotBlank() } ?: movieTitle

    Scaffold(
        containerColor = screenContainerColor(),
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { FloatingBulletinHost(snackbar, backdrop = backdrop) },
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = {
                    if (selectedField != null) {
                        if (!ui.submitting) {
                            viewModel.clearSubmitError()
                            selectedField = null
                        }
                    } else {
                        onBack()
                    }
                },
                title = {
                    Column {
                        Text(
                            text =
                                selectedField?.let { AppStrings.get(it.labelRes) }
                                    ?: AppStrings.get(R.string.str_edit_anime_info),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!effectiveTitle.isNullOrBlank()) {
                            Text(
                                text = effectiveTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = selectedField != null && ui.movie != null,
                enter = AppMotion.popEnter(),
                exit = AppMotion.popExit(),
            ) {
                val canSubmit = !ui.submitting && !(selectedField == MovieEditField.GENRE && ui.genresLoading)
                ExtendedFloatingActionButton(
                    onClick =
                        hapticClick {
                            if (canSubmit) submitAction?.invoke()
                        },
                    shape = RoundedCornerShape(16.dp),
                    modifier =
                        Modifier
                            .imePadding()
                            .padding(bottom = LocalMiniPlayerInset.current),
                    icon = {
                        if (ui.submitting) {
                            AppLoadingIndicator(modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.Outlined.Check, contentDescription = null)
                        }
                    },
                    text = { Text(AppStrings.get(R.string.str_edit_info_submit)) },
                )
            }
        },
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            val topInset = LocalTopInset.current
            val bottomInset = LocalBottomInset.current
            val motion = MaterialTheme.motionScheme

            when {
                ui.loadingMovie -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AppLoadingIndicator()
                    }
                }

                ui.loadError != null && ui.movie == null -> {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = ui.loadError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.height(12.dp))
                        TextButton(
                            onClick = hapticClick { viewModel.loadMovie() },
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Text(AppStrings.get(R.string.str_retry))
                        }
                    }
                }

                else -> {
                    val currentMovie = ui.movie ?: return@BlurContentBox
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .appScrollEndHaptic()
                                .imePadding()
                                .padding(
                                    top = 16.dp + topInset,
                                    bottom = bottomInset + LocalMiniPlayerInset.current + 96.dp,
                                ),
                    ) {
                        LaunchedEffect(selectedField) {
                            if (selectedField == null) submitAction = null
                        }
                        AnimatedContent(
                            targetState = selectedField,
                            transitionSpec = { AppMotion.crossfade(motion) },
                            label = "movie-edit-info-step",
                        ) { field ->
                            if (field == null) {
                                MovieEditFieldMenu(
                                    movie = currentMovie,
                                    onSelect = {
                                        viewModel.clearSubmitError()
                                        selectedField = it
                                    },
                                )
                            } else {
                                MovieEditFieldEditor(
                                    field = field,
                                    currentValue = currentMovie.valueFor(field),
                                    genres = ui.genres,
                                    genresLoading = ui.genresLoading,
                                    genresError = ui.genresError,
                                    onRetryGenres = { viewModel.reloadGenres() },
                                    busy = ui.submitting,
                                    errorMsg = ui.submitError,
                                    onClearError = { viewModel.clearSubmitError() },
                                    onBindSubmit = { action -> submitAction = action },
                                    onSubmit = { value ->
                                        viewModel.submitEdit(
                                            apiType = field.apiType,
                                            value = value,
                                            onSuccess = { msg ->
                                                selectedField = null
                                                snackbar.show(scope, msg)
                                            },
                                        )
                                    },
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
private fun MovieEditFieldMenu(
    movie: Movie,
    onSelect: (MovieEditField) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        EditInfoBanner(AppStrings.get(R.string.str_edit_anime_info_desc))

        val fields = MovieEditField.entries
        fields.forEachIndexed { index, field ->
            val current = movie.displayValueFor(field)
            SheetItemSurface(
                shape = groupedItemShape(index, fields.size),
                onClick = { onSelect(field) },
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ShapedIconBadge(icon = field.icon, contentDescription = AppStrings.get(field.labelRes))
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 16.dp),
                    ) {
                        Text(
                            text = AppStrings.get(field.labelRes),
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.onSurface,
                        )
                        Text(
                            text =
                                current.ifBlank {
                                    AppStrings.get(R.string.str_edit_info_empty_value)
                                },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (current.isNotBlank()) {
                                cs.onSurfaceVariant
                            } else {
                                cs.onSurfaceVariant.copy(
                                    alpha = 0.65f,
                                )
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
