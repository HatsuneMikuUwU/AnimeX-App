@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.ExploreItem
import com.uwu.animex.ui.common.AppDatePickerDialog
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.DialogOptionRow
import com.uwu.animex.ui.common.ExpressiveToggleChip
import com.uwu.animex.ui.common.formatReadableDate
import com.uwu.animex.ui.common.hapticClick
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowRight
import io.github.wolfeleo2.solaricons.lineduotone.CalendarDate
import io.github.wolfeleo2.solaricons.lineduotone.DangerCircle
import io.github.wolfeleo2.solaricons.lineduotone.InfoCircle
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun MovieEditFieldDialog(
    field: MovieEditField,
    currentValue: String,
    genres: List<ExploreItem>,
    genresLoading: Boolean,
    genresError: String?,
    onRetryGenres: () -> Unit,
    busy: Boolean,
    errorMsg: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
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

    fun triggerSubmit() {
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
                        val d = dStr.toIntOrNull()
                        val m = mStr.toIntOrNull()
                        val y = yStr.toIntOrNull()
                        val validDay = dStr.isEmpty() || (d != null && d in 1..31)
                        val validMonth = mStr.isEmpty() || (m != null && m in 1..12)
                        val validYear = yStr.isEmpty() || (y != null && y in 1900..2100)
                        if (!validDay || !validMonth || !validYear) {
                            localValidationError = AppStrings.get(R.string.str_edit_info_validation_date)
                            null
                        } else {
                            JSONObject()
                                .put("d", dStr.ifEmpty { "00" }.padStart(2, '0'))
                                .put("m", mStr.ifEmpty { "00" }.padStart(2, '0'))
                                .put("y", yStr.ifEmpty { "0000" }.padStart(4, '0'))
                                .toString()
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
                        chosen.forEach { g ->
                            arr.put(
                                JSONObject()
                                    .put("id", g.id.orEmpty())
                                    .put("name", g.displayName),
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
                DialogCancelButton(AppStrings.get(R.string.str_cancel)) {
                    showDatePicker = false
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    val canSubmit = !busy && !(field == MovieEditField.GENRE && genresLoading)

    AppDialog(
        icon = field.icon,
        title = AppStrings.get(field.labelRes),
        onDismiss = { if (!busy) onDismiss() },
        dismissButton = {
            DialogCancelButton(AppStrings.get(R.string.str_cancel)) {
                if (!busy) onDismiss()
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = hapticClick { if (canSubmit) triggerSubmit() },
                enabled = canSubmit,
                shapes = ButtonDefaults.shapes(),
                colors =
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = cs.primaryContainer,
                        contentColor = cs.onPrimaryContainer,
                    ),
            ) {
                if (busy) {
                    AppLoadingIndicator(modifier = Modifier.size(18.dp))
                } else {
                    Text(AppStrings.get(R.string.str_edit_info_submit))
                }
            }
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = AppStrings.get(field.hintRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )

                when (field) {
                    MovieEditField.TITLE,
                    MovieEditField.SYNONYMS,
                    MovieEditField.STUDIO,
                    -> {
                        val lineLimits =
                            when (field) {
                                MovieEditField.SYNONYMS -> TextFieldLineLimits.MultiLine(
                                    minHeightInLines = 2,
                                    maxHeightInLines = 6,
                                )
                                else -> TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 4)
                            }
                        OutlinedTextField(
                            state = textState,
                            placeholder = { Text(AppStrings.get(field.labelRes)) },
                            lineLimits = lineLimits,
                            enabled = !busy,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    MovieEditField.SYNOPSIS -> {
                        OutlinedTextField(
                            state = textState,
                            placeholder = { Text(AppStrings.get(field.labelRes)) },
                            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 5, maxHeightInLines = 12),
                            enabled = !busy,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    MovieEditField.TYPE -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ANIME_TYPES.forEach { option ->
                                DialogOptionRow(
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
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.surfaceContainerHigh,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .hapticClick { if (!busy) showDatePicker = true },
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    SolarIcons.LineDuotone.CalendarDate.imageVector,
                                    contentDescription = null,
                                    tint = cs.primary,
                                )
                                val displayPreview =
                                    previewDate
                                        .takeIf { it.isNotBlank() }
                                        ?.let {
                                            formatReadableDate(
                                                it,
                                            ) ?: it
                                        }.orEmpty()
                                Text(
                                    text =
                                        displayPreview.ifBlank {
                                            AppStrings.get(R.string.str_edit_info_empty_value)
                                        },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (displayPreview.isNotBlank()) cs.onSurface else cs.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    SolarIcons.LineDuotone.AltArrowRight.imageVector,
                                    contentDescription = null,
                                    tint = cs.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                inputTransformation = DigitsOnlyTransformation.then(
                                    InputTransformation.maxLengthReject(2),
                                ),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                enabled = !busy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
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
                                inputTransformation = DigitsOnlyTransformation.then(
                                    InputTransformation.maxLengthReject(2),
                                ),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                enabled = !busy,
                                shape = RoundedCornerShape(14.dp),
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
                                inputTransformation = DigitsOnlyTransformation.then(
                                    InputTransformation.maxLengthReject(4),
                                ),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                enabled = !busy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1.25f),
                            )
                        }
                    }

                    MovieEditField.GENRE -> {
                        when {
                            genresLoading -> {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AppLoadingIndicator(modifier = Modifier.size(32.dp))
                                }
                            }

                            genresError != null -> {
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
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
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    genres.forEach { genreItem ->
                                        val gid = genreItem.id?.trim().orEmpty()
                                        val selected = gid in selectedGenreIds
                                        ExpressiveToggleChip(
                                            selected = selected,
                                            onClick = {
                                                if (!busy && gid.isNotEmpty()) {
                                                    selectedGenreIds =
                                                        if (selected) selectedGenreIds - gid else selectedGenreIds + gid
                                                    localValidationError = null
                                                    onClearError()
                                                }
                                            },
                                            label = genreItem.displayName,
                                            enabled = !busy,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                val displayError = localValidationError ?: errorMsg
                if (!displayError.isNullOrBlank()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.errorContainer)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.DangerCircle.imageVector,
                            contentDescription = null,
                            tint = cs.onErrorContainer,
                            modifier = Modifier.size(18.dp),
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
        },
    )
}

@Composable
internal fun EditInfoBanner(text: String) {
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
            SolarIcons.LineDuotone.InfoCircle.imageVector,
            contentDescription = null,
            tint = cs.onTertiaryContainer,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onTertiaryContainer,
            modifier = Modifier.weight(1f),
        )
    }
}
