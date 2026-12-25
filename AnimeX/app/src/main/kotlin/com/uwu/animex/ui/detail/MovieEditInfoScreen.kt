@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.uwu.animex.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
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
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowRight
import io.github.wolfeleo2.solaricons.lineduotone.CalendarCheck
import io.github.wolfeleo2.solaricons.lineduotone.CalendarMark
import io.github.wolfeleo2.solaricons.lineduotone.ClapperboardPlay
import io.github.wolfeleo2.solaricons.lineduotone.DocumentText
import io.github.wolfeleo2.solaricons.lineduotone.TagPrice
import io.github.wolfeleo2.solaricons.lineduotone.TextHeading
import io.github.wolfeleo2.solaricons.lineduotone.Translate
import io.github.wolfeleo2.solaricons.lineduotone.Widget4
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
        icon = SolarIcons.LineDuotone.TextHeading.imageVector,
    ),
    SYNONYMS(
        apiType = "synonyms",
        labelRes = R.string.str_edit_info_field_synonyms,
        hintRes = R.string.str_edit_info_hint_synonyms,
        icon = SolarIcons.LineDuotone.Translate.imageVector,
    ),
    SYNOPSIS(
        apiType = "synopsis",
        labelRes = R.string.str_synopsis,
        hintRes = R.string.str_edit_info_hint_synopsis,
        icon = SolarIcons.LineDuotone.DocumentText.imageVector,
    ),
    TYPE(
        apiType = "type",
        labelRes = R.string.str_edit_info_field_type,
        hintRes = R.string.str_edit_info_hint_type,
        icon = SolarIcons.LineDuotone.Widget4.imageVector,
    ),
    AIRED_START(
        apiType = "aired_start",
        labelRes = R.string.str_edit_info_field_aired_start,
        hintRes = R.string.str_edit_info_hint_date,
        icon = SolarIcons.LineDuotone.CalendarMark.imageVector,
    ),
    AIRED_END(
        apiType = "aired_end",
        labelRes = R.string.str_edit_info_field_aired_end,
        hintRes = R.string.str_edit_info_hint_date,
        icon = SolarIcons.LineDuotone.CalendarCheck.imageVector,
    ),
    STUDIO(
        apiType = "studio",
        labelRes = R.string.str_edit_info_field_studio,
        hintRes = R.string.str_edit_info_hint_studio,
        icon = SolarIcons.LineDuotone.ClapperboardPlay.imageVector,
    ),
    GENRE(
        apiType = "genre",
        labelRes = R.string.str_edit_info_field_genre,
        hintRes = R.string.str_edit_info_hint_genre,
        icon = SolarIcons.LineDuotone.TagPrice.imageVector,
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
    if (raw.isEmpty()) return ""
    return when (field) {
        MovieEditField.TYPE -> AppStrings.animeType(raw)
        MovieEditField.AIRED_START, MovieEditField.AIRED_END -> formatReadableDate(raw) ?: raw
        else -> raw
    }
}

internal fun parseDateParts(raw: String): Triple<String, String, String> {
    val cleaned = raw.trim().substringBefore('T').substringBefore(' ')
    val parts = cleaned.split("-")
    if (parts.size == 3 && parts[0].length == 4 && parts.all { it.all(Char::isDigit) }) {
        val y = parts[0].takeIf { it != "0000" }.orEmpty()
        val m = parts[1].takeIf { it != "00" }.orEmpty()
        val d = parts[2].takeIf { it != "00" }.orEmpty()
        return Triple(d, m, y)
    }
    return Triple("", "", "")
}

internal fun millisFromDateParts(
    dStr: String,
    mStr: String,
    yStr: String,
): Long? {
    val y = yStr.toIntOrNull()?.takeIf { it in 1900..2100 } ?: return null
    val m = mStr.toIntOrNull()?.takeIf { it in 1..12 } ?: return null
    val d = dStr.toIntOrNull()?.takeIf { it in 1..31 } ?: return null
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

    LaunchedEffect(selectedField) {
        if (selectedField == MovieEditField.GENRE) {
            viewModel.loadGenresIfNeeded()
        }
    }

    val effectiveTitle = ui.movie?.title?.takeIf { it.isNotBlank() } ?: movieTitle

    val activeField = selectedField
    val activeMovie = ui.movie
    if (activeField != null && activeMovie != null) {
        MovieEditFieldDialog(
            field = activeField,
            currentValue = activeMovie.valueFor(activeField),
            genres = ui.genres,
            genresLoading = ui.genresLoading,
            genresError = ui.genresError,
            onRetryGenres = { viewModel.reloadGenres() },
            busy = ui.submitting,
            errorMsg = ui.submitError,
            onClearError = { viewModel.clearSubmitError() },
            onDismiss = {
                if (!ui.submitting) {
                    viewModel.clearSubmitError()
                    selectedField = null
                }
            },
            onSubmit = { value ->
                viewModel.submitEdit(
                    apiType = activeField.apiType,
                    value = value,
                    onSuccess = { msg ->
                        selectedField = null
                        snackbar.show(scope, msg)
                    },
                )
            },
        )
    }

    Scaffold(
        containerColor = screenContainerColor(),
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { FloatingBulletinHost(snackbar, backdrop = backdrop) },
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Column {
                        Text(
                            text = AppStrings.get(R.string.str_edit_anime_info),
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
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            val topInset = LocalTopInset.current
            val bottomInset = LocalBottomInset.current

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
                                .padding(
                                    top = 16.dp + topInset,
                                    bottom = bottomInset + 16.dp,
                                ),
                    ) {
                        MovieEditFieldMenu(
                            movie = currentMovie,
                            onSelect = {
                                viewModel.clearSubmitError()
                                selectedField = it
                            },
                        )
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
                        imageVector = SolarIcons.LineDuotone.AltArrowRight.imageVector,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
