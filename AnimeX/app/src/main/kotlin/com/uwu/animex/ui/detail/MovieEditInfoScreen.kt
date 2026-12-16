@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.then
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.ExploreItem
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AppDatePickerDialog
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.BadgeStyle
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalMiniPlayerInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.ShapedIconBadge
import com.uwu.animex.ui.common.SheetItemSurface
import com.uwu.animex.ui.common.SheetOptionItem
import com.uwu.animex.ui.common.SingleItemShape
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.formatReadableDate
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

private enum class MovieEditField(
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

private val ANIME_TYPES = listOf("TV", "OVA", "Movie", "Special", "ONA", "Music")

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

private fun parseDateParts(raw: String): Triple<String, String, String> {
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

private fun millisFromDateParts(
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

private val DigitsOnlyTransformation =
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
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val backdrop = rememberBlurBackdrop()

    var movie by remember(movieId) { mutableStateOf<Movie?>(null) }
    var loadingMovie by remember(movieId) { mutableStateOf(true) }
    var loadError by remember(movieId) { mutableStateOf<String?>(null) }
    var reloadTick by remember(movieId) { mutableIntStateOf(0) }

    var selectedField by remember(movieId) { mutableStateOf<MovieEditField?>(null) }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var submitAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    var genres by remember { mutableStateOf<List<ExploreItem>>(emptyList()) }
    var genresLoading by remember { mutableStateOf(false) }
    var genresError by remember { mutableStateOf<String?>(null) }
    var genreReloadTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(movieId, reloadTick) {
        loadingMovie = true
        loadError = null
        runSuspendCatching { Api.detail(movieId) }.fold(
            onSuccess = { loaded ->
                movie = loaded ?: Movie(id = movieId, title = movieTitle)
            },
            onFailure = { err ->
                loadError =
                    err.message?.takeIf { it.isNotBlank() } ?: AppStrings.get(R.string.str_edit_info_submit_failed)
            },
        )
        loadingMovie = false
    }

    LaunchedEffect(selectedField, genreReloadTick) {
        if (selectedField == MovieEditField.GENRE && genres.isEmpty()) {
            genresLoading = true
            genresError = null
            runSuspendCatching { Api.exploreGenres() }.fold(
                onSuccess = { list ->
                    genres = list.filter { !it.id.isNullOrBlank() && it.displayName.isNotBlank() }
                    if (genres.isEmpty()) {
                        genresError = AppStrings.get(R.string.str_edit_info_genre_load_failed)
                    }
                },
                onFailure = {
                    genresError =
                        it.message?.takeIf { m -> m.isNotBlank() }
                            ?: AppStrings.get(R.string.str_edit_info_genre_load_failed)
                },
            )
            genresLoading = false
        }
    }

    BackHandler(enabled = selectedField != null) {
        if (!busy) {
            errorMsg = null
            selectedField = null
        }
    }

    val effectiveTitle = movie?.title?.takeIf { it.isNotBlank() } ?: movieTitle

    Scaffold(
        containerColor = screenContainerColor(),
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { FloatingBulletinHost(snackbar, backdrop = backdrop) },
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = {
                    if (selectedField != null) {
                        if (!busy) {
                            errorMsg = null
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
                visible = selectedField != null && movie != null,
                enter = AppMotion.popEnter(),
                exit = AppMotion.popExit(),
            ) {
                val canSubmit = !busy && !(selectedField == MovieEditField.GENRE && genresLoading)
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
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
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
                loadingMovie -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                loadError != null && movie == null -> {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = loadError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.height(12.dp))
                        TextButton(
                            onClick = hapticClick { reloadTick++ },
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Text(AppStrings.get(R.string.str_retry))
                        }
                    }
                }

                else -> {
                    val currentMovie = movie ?: return@BlurContentBox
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
                                        errorMsg = null
                                        selectedField = it
                                    },
                                )
                            } else {
                                MovieEditFieldEditor(
                                    field = field,
                                    currentValue = currentMovie.valueFor(field),
                                    genres = genres,
                                    genresLoading = genresLoading,
                                    genresError = genresError,
                                    onRetryGenres = { genreReloadTick++ },
                                    busy = busy,
                                    errorMsg = errorMsg,
                                    onClearError = { errorMsg = null },
                                    onBindSubmit = { action -> submitAction = action },
                                    onSubmit = { value ->
                                        if (busy) return@MovieEditFieldEditor
                                        scope.launch {
                                            busy = true
                                            errorMsg = null
                                            runSuspendCatching {
                                                UserApi.editMovieInfo(
                                                    movieId = movieId,
                                                    type = field.apiType,
                                                    value = value,
                                                )
                                            }.fold(
                                                onSuccess = { serverMsg ->
                                                    busy = false
                                                    selectedField = null
                                                    snackbar.show(
                                                        scope,
                                                        serverMsg?.takeIf { it.isNotBlank() }
                                                            ?: AppStrings.get(R.string.str_edit_info_submitted),
                                                    )
                                                },
                                                onFailure = { err ->
                                                    busy = false
                                                    errorMsg =
                                                        err.message?.takeIf { it.isNotBlank() }
                                                            ?: AppStrings.get(R.string.str_edit_info_submit_failed)
                                                },
                                            )
                                        }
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

@Composable
private fun MovieEditFieldEditor(
    field: MovieEditField,
    currentValue: String,
    genres: List<ExploreItem>,
    genresLoading: Boolean,
    genresError: String?,
    onRetryGenres: () -> Unit,
    busy: Boolean,
    errorMsg: String?,
    onClearError: () -> Unit,
    onBindSubmit: (() -> Unit) -> Unit,
    onSubmit: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val textState = rememberTextFieldState(initialText = currentValue)
    val initialDate = remember(field, currentValue) { parseDateParts(currentValue) }
    val dayState = rememberTextFieldState(initialText = initialDate.first)
    val monthState = rememberTextFieldState(initialText = initialDate.second)
    val yearState = rememberTextFieldState(initialText = initialDate.third)
    var showDatePicker by remember(field) { mutableStateOf(false) }

    var selectedType by remember(field, currentValue) {
        val normalized =
            when (currentValue.trim().lowercase(Locale.ROOT)) {
                "series", "serial" -> "TV"
                else -> currentValue.trim()
            }
        mutableStateOf(
            ANIME_TYPES.firstOrNull { it.equals(normalized, ignoreCase = true) } ?: ANIME_TYPES.first(),
        )
    }

    val initialGenreNames =
        remember(field, currentValue) {
            currentValue
                .split(",")
                .map { it.trim().lowercase(Locale.ROOT) }
                .filter { it.isNotEmpty() }
                .toSet()
        }
    var selectedGenreIds by remember(field, genres) {
        mutableStateOf(
            genres
                .filter { it.displayName.trim().lowercase(Locale.ROOT) in initialGenreNames }
                .mapNotNull { it.id?.trim()?.takeIf { id -> id.isNotEmpty() } }
                .toSet(),
        )
    }
    var localValidationError by remember(field) { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        val pickerState =
            rememberDatePickerState(
                initialSelectedDateMillis =
                    millisFromDateParts(
                        dayState.text.toString(),
                        monthState.text.toString(),
                        yearState.text.toString(),
                    ),
            )
        AppDatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            shape = MaterialTheme.shapes.extraLarge,
            confirmButton = {
                DialogConfirmButton(AppStrings.get(R.string.str_save)) {
                    pickerState.selectedDateMillis?.let { ms ->
                        val cal =
                            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = ms
                            }
                        dayState.setTextAndPlaceCursorAtEnd(
                            String.format(Locale.US, "%02d", cal.get(Calendar.DAY_OF_MONTH)),
                        )
                        monthState.setTextAndPlaceCursorAtEnd(
                            String.format(Locale.US, "%02d", cal.get(Calendar.MONTH) + 1),
                        )
                        yearState.setTextAndPlaceCursorAtEnd(
                            String.format(Locale.US, "%04d", cal.get(Calendar.YEAR)),
                        )
                        localValidationError = null
                        onClearError()
                    }
                    showDatePicker = false
                }
            },
            dismissButton = {
                DialogCancelButton(AppStrings.get(R.string.action_cancel)) {
                    showDatePicker = false
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    SideEffect {
        onBindSubmit {
        localValidationError = null
        onClearError()
        val payloadValue =
            when (field) {
                MovieEditField.TITLE,
                MovieEditField.SYNONYMS,
                MovieEditField.SYNOPSIS,
                MovieEditField.STUDIO,
                -> {
                    val v = textState.text.toString().trim()
                    if (v.isEmpty()) {
                        localValidationError = AppStrings.get(R.string.str_edit_info_validation_empty)
                        null
                    } else {
                        v
                    }
                }

                MovieEditField.TYPE -> selectedType

                MovieEditField.AIRED_START,
                MovieEditField.AIRED_END,
                -> {
                    val dStr = dayState.text.toString().trim()
                    val mStr = monthState.text.toString().trim()
                    val yStr = yearState.text.toString().trim()
                    if (dStr.isEmpty() && mStr.isEmpty() && yStr.isEmpty()) {
                        localValidationError = AppStrings.get(R.string.str_edit_info_validation_date)
                        null
                    } else {
                        val d = dStr.toIntOrNull() ?: 0
                        val m = mStr.toIntOrNull() ?: 0
                        val y = yStr.toIntOrNull() ?: 0
                        if ((dStr.isNotEmpty() && d !in 1..31) ||
                            (mStr.isNotEmpty() && m !in 1..12) ||
                            (yStr.isNotEmpty() && y !in 1900..2100)
                        ) {
                            localValidationError = AppStrings.get(R.string.str_edit_info_validation_date)
                            null
                        } else {
                            String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
                        }
                    }
                }

                MovieEditField.GENRE -> {
                    val chosen = genres.filter { it.id?.trim() in selectedGenreIds }
                    if (chosen.isEmpty()) {
                        localValidationError = AppStrings.get(R.string.str_edit_info_validation_genre)
                        null
                    } else {
                        val arr = JSONArray()
                        chosen.forEach { item ->
                            arr.put(
                                JSONObject()
                                    .put("id", item.id?.trim().orEmpty())
                                    .put("name", item.displayName),
                            )
                        }
                        arr.toString()
                    }
                }
            }
        if (payloadValue != null) {
            onSubmit(payloadValue)
        }
        }
    }

    Column(Modifier.fillMaxWidth()) {
        EditInfoBanner(AppStrings.get(field.hintRes))

        val borderlessColors =
            OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = Color.Transparent,
                focusedBorderColor = Color.Transparent,
                disabledBorderColor = Color.Transparent,
            )

        when (field) {
            MovieEditField.TITLE,
            MovieEditField.SYNONYMS,
            MovieEditField.STUDIO,
            -> {
                SheetItemSurface(shape = SingleItemShape) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ShapedIconBadge(field.icon, contentDescription = AppStrings.get(field.labelRes))
                        OutlinedTextField(
                            state = textState,
                            placeholder = { Text(AppStrings.get(field.labelRes)) },
                            lineLimits = TextFieldLineLimits.SingleLine,
                            enabled = !busy,
                            colors = borderlessColors,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            MovieEditField.SYNOPSIS -> {
                SheetItemSurface(shape = SingleItemShape) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(Modifier.padding(top = 8.dp)) {
                            ShapedIconBadge(field.icon, contentDescription = AppStrings.get(field.labelRes))
                        }
                        OutlinedTextField(
                            state = textState,
                            placeholder = { Text(AppStrings.get(field.labelRes)) },
                            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 6, maxHeightInLines = 16),
                            enabled = !busy,
                            colors = borderlessColors,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            MovieEditField.TYPE -> {
                ANIME_TYPES.forEachIndexed { index, option ->
                    SheetOptionItem(
                        index = index,
                        count = ANIME_TYPES.size,
                        icon = Icons.Outlined.Category,
                        label = AppStrings.animeType(option),
                        selected = selectedType.equals(option, ignoreCase = true),
                        onClick = {
                            if (!busy) {
                                selectedType = option
                                localValidationError = null
                                onClearError()
                            }
                        },
                    )
                }
            }

            MovieEditField.AIRED_START,
            MovieEditField.AIRED_END,
            -> {
                val previewDate =
                    buildString {
                        val y = yearState.text.toString().trim()
                        val m = monthState.text.toString().trim()
                        val d = dayState.text.toString().trim()
                        if (y.isNotEmpty() || m.isNotEmpty() || d.isNotEmpty()) {
                            append(y.ifEmpty { "0000" }.padStart(4, '0'))
                            append('-')
                            append(m.ifEmpty { "00" }.padStart(2, '0'))
                            append('-')
                            append(d.ifEmpty { "00" }.padStart(2, '0'))
                        }
                    }
                SheetItemSurface(
                    shape = groupedItemShape(0, 2),
                    onClick = { if (!busy) showDatePicker = true },
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ShapedIconBadge(Icons.Outlined.CalendarToday, contentDescription = null)
                        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                            Text(
                                text = AppStrings.get(field.labelRes),
                                style = MaterialTheme.typography.bodyLarge,
                                color = cs.onSurface,
                            )
                            val displayPreview =
                                previewDate.takeIf { it.isNotBlank() }?.let { formatReadableDate(it) ?: it }.orEmpty()
                            Text(
                                text =
                                    displayPreview.ifBlank {
                                        AppStrings.get(R.string.str_edit_info_empty_value)
                                    },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (displayPreview.isNotBlank()) cs.primary else cs.onSurfaceVariant,
                            )
                        }
                        Icon(
                            Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant,
                        )
                    }
                }

                SheetItemSurface(shape = groupedItemShape(1, 2)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        OutlinedTextField(
                            state = dayState,
                            label = {
                                Text(
                                    AppStrings.get(R.string.str_edit_info_day),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            placeholder = { Text(AppStrings.get(R.string.str_edit_info_day_hint)) },
                            lineLimits = TextFieldLineLimits.SingleLine,
                            inputTransformation = DigitsOnlyTransformation.then(InputTransformation.maxLengthReject(2)),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            enabled = !busy,
                            colors = borderlessColors,
                            modifier = Modifier.weight(1.15f),
                        )
                        OutlinedTextField(
                            state = monthState,
                            label = {
                                Text(
                                    AppStrings.get(R.string.str_edit_info_month),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            placeholder = { Text(AppStrings.get(R.string.str_edit_info_month_hint)) },
                            lineLimits = TextFieldLineLimits.SingleLine,
                            inputTransformation = DigitsOnlyTransformation.then(InputTransformation.maxLengthReject(2)),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            enabled = !busy,
                            colors = borderlessColors,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            state = yearState,
                            label = {
                                Text(
                                    AppStrings.get(R.string.str_edit_info_year),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            placeholder = { Text(AppStrings.get(R.string.str_edit_info_year_hint)) },
                            lineLimits = TextFieldLineLimits.SingleLine,
                            inputTransformation = DigitsOnlyTransformation.then(InputTransformation.maxLengthReject(4)),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            enabled = !busy,
                            colors = borderlessColors,
                            modifier = Modifier.weight(1.15f),
                        )
                    }
                }
            }

            MovieEditField.GENRE -> {
                SheetItemSurface(shape = SingleItemShape) {
                    when {
                        genresLoading -> {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                            }
                        }

                        genresError != null -> {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = genresError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.error,
                                )
                                TextButton(
                                    onClick = hapticClick { onRetryGenres() },
                                    shapes = ButtonDefaults.shapes(),
                                ) {
                                    Text(AppStrings.get(R.string.str_retry))
                                }
                            }
                        }

                        else -> {
                            FlowRow(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                genres.forEach { genreItem ->
                                    val gid = genreItem.id?.trim().orEmpty()
                                    val selected = gid in selectedGenreIds
                                    FilterChip(
                                        selected = selected,
                                        onClick =
                                            hapticClick {
                                                if (!busy && gid.isNotEmpty()) {
                                                    selectedGenreIds =
                                                        if (selected) selectedGenreIds - gid else selectedGenreIds + gid
                                                    localValidationError = null
                                                    onClearError()
                                                }
                                            },
                                        label = { Text(genreItem.displayName) },
                                        leadingIcon =
                                            if (selected) {
                                                {
                                                    Icon(
                                                        Icons.Outlined.Check,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val displayError = localValidationError ?: errorMsg
        if (!displayError.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            SheetItemSurface(
                shape = SingleItemShape,
                container = cs.errorContainer,
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ShapedIconBadge(
                        Icons.Outlined.ErrorOutline,
                        style = BadgeStyle.Error,
                        size = 34.dp,
                        iconSize = 18.dp,
                    )
                    Text(
                        text = displayError,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun EditInfoBanner(text: String) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(cs.tertiaryContainer)
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.Info,
            contentDescription = null,
            tint = cs.onTertiaryContainer,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onTertiaryContainer,
        )
    }
}
