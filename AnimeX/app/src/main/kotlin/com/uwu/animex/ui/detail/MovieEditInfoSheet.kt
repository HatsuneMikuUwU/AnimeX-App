@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.detail

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.then
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.AppMotion
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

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
        labelRes = R.string.str_edit_info_field_synopsis,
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

private val DigitsOnlyTransformation =
    InputTransformation {
        if (asCharSequence().any { !it.isDigit() }) {
            revertAllChanges()
        }
    }

@Composable
fun MovieEditInfoSheet(
    movieId: String,
    movie: Movie,
    onDismiss: () -> Unit,
    onSubmitted: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var selectedField by remember(movieId) { mutableStateOf<MovieEditField?>(null) }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var genres by remember { mutableStateOf<List<ExploreItem>>(emptyList()) }
    var genresLoading by remember { mutableStateOf(false) }
    var genresError by remember { mutableStateOf<String?>(null) }
    var genreReloadTick by remember { mutableIntStateOf(0) }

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

    AppModalBottomSheet(
        onDismissRequest = { if (!busy) onDismiss() },
    ) {
        val motion = MaterialTheme.motionScheme
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
        ) {
            AnimatedContent(
                targetState = selectedField,
                transitionSpec = { AppMotion.crossfade(motion) },
                label = "movie-edit-info-step",
            ) { field ->
                if (field == null) {
                    MovieEditFieldMenu(
                        movie = movie,
                        onSelect = {
                            errorMsg = null
                            selectedField = it
                        },
                    )
                } else {
                    MovieEditFieldEditor(
                        field = field,
                        currentValue = movie.valueFor(field),
                        genres = genres,
                        genresLoading = genresLoading,
                        genresError = genresError,
                        onRetryGenres = { genreReloadTick++ },
                        busy = busy,
                        errorMsg = errorMsg,
                        onClearError = { errorMsg = null },
                        onBack = {
                            if (!busy) {
                                errorMsg = null
                                selectedField = null
                            }
                        },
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
                                        onSubmitted(
                                            serverMsg?.takeIf { it.isNotBlank() }
                                                ?: AppStrings.get(R.string.str_edit_info_submitted),
                                        )
                                        onDismiss()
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

@Composable
private fun MovieEditFieldMenu(
    movie: Movie,
    onSelect: (MovieEditField) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Icon(
                    Icons.Outlined.Edit,
                    contentDescription = null,
                    modifier = Modifier.padding(10.dp).size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = AppStrings.get(R.string.str_edit_anime_info),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = AppStrings.get(R.string.str_edit_anime_info_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                val fields = MovieEditField.entries
                fields.forEachIndexed { idx, field ->
                    val current = movie.valueFor(field)
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable(onClick = hapticClick { onSelect(field) })
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(
                            field.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppStrings.get(field.labelRes),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text =
                                    current.ifBlank {
                                        AppStrings.get(R.string.str_edit_info_empty_value)
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    if (idx < fields.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                    }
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
    onBack: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    val textState = rememberTextFieldState(initialText = currentValue)
    val initialDate = remember(field, currentValue) { parseDateParts(currentValue) }
    val dayState = rememberTextFieldState(initialText = initialDate.first)
    val monthState = rememberTextFieldState(initialText = initialDate.second)
    val yearState = rememberTextFieldState(initialText = initialDate.third)

    var selectedType by remember(field, currentValue) {
        mutableStateOf(
            ANIME_TYPES.firstOrNull { it.equals(currentValue, ignoreCase = true) } ?: ANIME_TYPES.first(),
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

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = hapticClick { onBack() },
                enabled = !busy,
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = AppStrings.get(R.string.str_back),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = AppStrings.get(field.labelRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = AppStrings.get(field.hintRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        when (field) {
            MovieEditField.TITLE,
            MovieEditField.SYNONYMS,
            MovieEditField.STUDIO,
            -> {
                OutlinedTextField(
                    state = textState,
                    label = { Text(AppStrings.get(field.labelRes)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            MovieEditField.SYNOPSIS -> {
                OutlinedTextField(
                    state = textState,
                    label = { Text(AppStrings.get(field.labelRes)) },
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 4, maxHeightInLines = 8),
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            MovieEditField.TYPE -> {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ANIME_TYPES.forEach { option ->
                        val selected = selectedType.equals(option, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick =
                                hapticClick {
                                    if (!busy) {
                                        selectedType = option
                                        localValidationError = null
                                        onClearError()
                                    }
                                },
                            label = { Text(option) },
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

            MovieEditField.AIRED_START,
            MovieEditField.AIRED_END,
            -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        state = dayState,
                        label = { Text(AppStrings.get(R.string.str_edit_info_day)) },
                        placeholder = { Text("DD") },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        inputTransformation = DigitsOnlyTransformation.then(InputTransformation.maxLength(2)),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        enabled = !busy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        state = monthState,
                        label = { Text(AppStrings.get(R.string.str_edit_info_month)) },
                        placeholder = { Text("MM") },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        inputTransformation = DigitsOnlyTransformation.then(InputTransformation.maxLength(2)),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        enabled = !busy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        state = yearState,
                        label = { Text(AppStrings.get(R.string.str_edit_info_year)) },
                        placeholder = { Text("YYYY") },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        inputTransformation = DigitsOnlyTransformation.then(InputTransformation.maxLength(4)),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        enabled = !busy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.3f),
                    )
                }
            }

            MovieEditField.GENRE -> {
                when {
                    genresLoading -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                        }
                    }

                    genresError != null -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = genresError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            TextButton(onClick = hapticClick { onRetryGenres() }) {
                                Text(AppStrings.get(R.string.str_edit_info_retry))
                            }
                        }
                    }

                    else -> {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .verticalScroll(rememberScrollState()),
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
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
            Text(
                text = displayError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Spacer(Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = hapticClick { onBack() },
                enabled = !busy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(AppStrings.get(R.string.str_back))
            }
            Button(
                onClick =
                    hapticClick {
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
                    },
                enabled = !busy && !(field == MovieEditField.GENRE && genresLoading),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text(AppStrings.get(R.string.str_edit_info_submit))
                }
            }
        }
    }
}
