@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.anilist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.anilist.AniList
import com.uwu.animex.data.anilist.AniListLibrary
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Bookmarks
import com.uwu.animex.data.local.WatchStatus
import com.uwu.animex.data.local.statusOf
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.data.tracker.SyncSourcePref
import com.uwu.animex.sync.SyncStatus
import com.uwu.animex.sync.SyncWatchType
import com.uwu.animex.sync.anilist.AniListEditData
import com.uwu.animex.sync.anilist.AniListEditOptions
import com.uwu.animex.sync.anilist.AniListEditUpdate
import com.uwu.animex.ui.common.AppDatePickerDialog
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.hapticToggle
import com.uwu.animex.ui.tracker.DateField
import com.uwu.animex.ui.tracker.DeleteRow
import com.uwu.animex.ui.tracker.Notice
import com.uwu.animex.ui.tracker.PRIORITY_LABELS
import com.uwu.animex.ui.tracker.ProgressRow
import com.uwu.animex.ui.tracker.SheetGroupGap
import com.uwu.animex.ui.tracker.SwitchRow
import com.uwu.animex.ui.tracker.TextRow
import com.uwu.animex.ui.tracker.TrackerMirror
import com.uwu.animex.ui.tracker.TrackerStatusToggleRow
import com.uwu.animex.ui.tracker.ValueRow
import com.uwu.animex.ui.tracker.dateOf
import com.uwu.animex.ui.tracker.millisOf
import com.uwu.animex.ui.tracker.rememberMirrorCandidate
import com.uwu.animex.ui.tracker.todayStr
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CalendarCheck
import io.github.wolfeleo2.solaricons.lineduotone.CalendarDate
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.ClipboardList
import io.github.wolfeleo2.solaricons.lineduotone.ClockCircle
import io.github.wolfeleo2.solaricons.lineduotone.Cloud
import io.github.wolfeleo2.solaricons.lineduotone.DangerTriangle
import io.github.wolfeleo2.solaricons.lineduotone.ExpressionlessCircle
import io.github.wolfeleo2.solaricons.lineduotone.EyeClosed
import io.github.wolfeleo2.solaricons.lineduotone.Lock
import io.github.wolfeleo2.solaricons.lineduotone.Notes
import io.github.wolfeleo2.solaricons.lineduotone.PauseCircle
import io.github.wolfeleo2.solaricons.lineduotone.PlayCircle
import io.github.wolfeleo2.solaricons.lineduotone.RefreshCircle
import io.github.wolfeleo2.solaricons.lineduotone.Repeat
import io.github.wolfeleo2.solaricons.lineduotone.RepeatOne
import io.github.wolfeleo2.solaricons.lineduotone.SadCircle
import io.github.wolfeleo2.solaricons.lineduotone.SmileCircle
import io.github.wolfeleo2.solaricons.lineduotone.Star
import io.github.wolfeleo2.solaricons.lineduotone.TrashBinMinimalistic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private sealed interface AniState {
    data object Loading : AniState

    data class Failed(
        val msg: String,
    ) : AniState

    data class Ready(
        val data: AniListEditData,
    ) : AniState
}

private enum class AniStatus(
    val api: String,
    private val labelProvider: () -> String,
    val icon: ImageVector,
    val watch: WatchStatus,
) {
    CURRENT("CURRENT", {
        AppStrings.get(R.string.str_watching)
    }, SolarIcons.LineDuotone.PlayCircle.imageVector, WatchStatus.WATCHING),
    PLANNING("PLANNING", {
        AppStrings.get(R.string.episode_channel_plan_to_watch_name)
    }, SolarIcons.LineDuotone.ClockCircle.imageVector, WatchStatus.PLAN_TO_WATCH),
    COMPLETED("COMPLETED", {
        AppStrings.get(R.string.str_completed)
    }, SolarIcons.LineDuotone.CheckCircle.imageVector, WatchStatus.COMPLETED),
    DROPPED("DROPPED", {
        AppStrings.get(R.string.str_dropped)
    }, SolarIcons.LineDuotone.TrashBinMinimalistic.imageVector, WatchStatus.DROPPED),
    PAUSED("PAUSED", {
        AppStrings.get(R.string.str_on_hold)
    }, SolarIcons.LineDuotone.PauseCircle.imageVector, WatchStatus.ON_HOLD),
    REPEATING("REPEATING", {
        AppStrings.get(R.string.str_rewatching)
    }, SolarIcons.LineDuotone.Repeat.imageVector, WatchStatus.COMPLETED),
    ;

    val label: String
        get() = labelProvider()

    companion object {
        fun fromApi(value: String?): AniStatus? = entries.firstOrNull { it.api == value }

        fun fromWatch(value: WatchStatus?): AniStatus? =
            when (value) {
                null -> null
                WatchStatus.WATCHING -> CURRENT
                WatchStatus.COMPLETED -> COMPLETED
                WatchStatus.ON_HOLD -> PAUSED
                WatchStatus.DROPPED -> DROPPED
                WatchStatus.PLAN_TO_WATCH -> PLANNING
            }
    }
}

internal val SMILEYS: List<Triple<Int, ImageVector, String>>
    get() =
        listOf(
            Triple(1, SolarIcons.LineDuotone.SadCircle.imageVector, AppStrings.get(R.string.str_decrease_2)),
            Triple(
                2,
                SolarIcons.LineDuotone.ExpressionlessCircle.imageVector,
                AppStrings.get(R.string.str_smiley_okay),
            ),
            Triple(3, SolarIcons.LineDuotone.SmileCircle.imageVector, AppStrings.get(R.string.str_score_good)),
        )

internal fun scoreText(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

@Composable
fun AniListEditSheet(
    movie: Movie,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()

    val mirrorOn by SyncSourcePref.mirror.collectAsStateWithLifecycle()
    val mirrorCandidate = rememberMirrorCandidate(SyncSource.ANILIST)
    val mirrorTo = mirrorCandidate.takeIf { mirrorOn }
    val autoSync by AniList.autoSync.collectAsStateWithLifecycle()
    val bookmarks by Bookmarks.entries.collectAsStateWithLifecycle()

    val pre = remember { AniList.editPreloaded(movie.id) }
    val preEntry = pre?.entry

    val preRes = remember { AniList.preloaded(movie.id) }
    val preStatus = preRes?.myStatus
    val cachedId = remember { preRes?.id?.toIntOrNull() ?: AniList.aniListIdFor(movie.id) }
    val libItem =
        remember {
            cachedId?.let { id -> AniListLibrary.items.value.firstOrNull { it.syncId == id.toString() } }
        }
    val cachedTotal = remember { cachedId?.let { AniList.cachedTotal(it) } }
    val canPrefill =
        pre == null &&
            cachedId != null &&
            (preRes != null || libItem != null || AniListLibrary.items.value.isNotEmpty())
    val libStatus = libItem?.status?.toWatchStatus()
    val preAniStatus =
        if (preStatus?.isRewatching == true) {
            AniStatus.REPEATING
        } else {
            AniStatus.fromWatch(preStatus?.status?.toWatchStatus())
        }

    var state by remember {
        mutableStateOf<AniState>(
            when {
                pre != null -> AniState.Ready(pre)
                canPrefill ->
                    AniState.Ready(
                        AniListEditData(
                            mediaId = cachedId,
                            totalEpisodes =
                                preRes?.totalEpisodes ?: libItem?.episodesTotal ?: cachedTotal?.takeIf { it > 0 },
                            entry = null,
                            options = AniList.lastEditOptions ?: AniListEditOptions(),
                        ),
                    )
                else -> AniState.Loading
            },
        )
    }
    var detailsLoaded by remember { mutableStateOf(!canPrefill) }
    var isNew by remember {
        mutableStateOf(
            if (canPrefill) (if (preRes != null) preStatus == null else libItem == null) else preEntry == null,
        )
    }
    var status by remember {
        mutableStateOf(
            AniStatus.fromApi(preEntry?.status)
                ?: preAniStatus
                ?: AniStatus.fromWatch(libStatus)
                ?: AniStatus.fromWatch(Bookmarks.status(movie.id)),
        )
    }
    var progress by remember {
        mutableIntStateOf(preEntry?.progress ?: preStatus?.watchedEpisodes ?: libItem?.episodesCompleted ?: 0)
    }
    var score by remember { mutableDoubleStateOf(preEntry?.score ?: libItem?.personalRating?.toDouble() ?: 0.0) }
    val advanced = remember { mutableStateMapOf<String, Double>().apply { putAll(preEntry?.advancedScores.orEmpty()) } }
    var startDate by remember { mutableStateOf(preEntry?.startedAt ?: preStatus?.startDate ?: libItem?.startDate) }
    var endDate by remember { mutableStateOf(preEntry?.completedAt ?: preStatus?.finishDate ?: libItem?.finishDate) }
    var repeat by remember { mutableIntStateOf(preEntry?.repeat ?: preStatus?.rewatchCount ?: 0) }
    var priority by remember { mutableIntStateOf(preEntry?.priority ?: 0) }
    var isPrivate by remember { mutableStateOf(preEntry?.isPrivate ?: false) }
    var hidden by remember { mutableStateOf(preEntry?.hiddenFromStatusLists ?: false) }
    var notes by remember { mutableStateOf(preEntry?.notes ?: preStatus?.comments.orEmpty()) }
    var customSelected by remember { mutableStateOf(preEntry?.customLists.orEmpty()) }
    var total by remember {
        mutableStateOf(
            pre?.totalEpisodes ?: preRes?.totalEpisodes ?: libItem?.episodesTotal ?: cachedTotal?.takeIf { it > 0 },
        )
    }

    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var picker by remember { mutableStateOf<Int?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showCustomLists by remember { mutableStateOf(false) }

    val ready = state as? AniState.Ready
    val options = ready?.data?.options ?: AniListEditOptions()
    val advancedVisible =
        options.advancedScoringEnabled &&
            options.advancedScoring.isNotEmpty() &&
            (options.scoreFormat == "POINT_100" || options.scoreFormat == "POINT_10_DECIMAL")

    LaunchedEffect(Unit) {
        if (pre != null) return@LaunchedEffect
        state =
            try {
                val data = AniList.editData(movie)
                val entry = data.entry
                isNew = entry == null
                total = data.totalEpisodes
                if (entry != null) {
                    status = AniStatus.fromApi(entry.status) ?: status
                    progress = entry.progress ?: 0
                    score = entry.score ?: 0.0
                    startDate = entry.startedAt
                    endDate = entry.completedAt
                    repeat = entry.repeat ?: 0
                    priority = entry.priority ?: 0
                    isPrivate = entry.isPrivate ?: false
                    hidden = entry.hiddenFromStatusLists ?: false
                    notes = entry.notes.orEmpty()
                    customSelected = entry.customLists
                    advanced.putAll(entry.advancedScores)
                }
                detailsLoaded = true
                AniState.Ready(data)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                detailsLoaded = true
                AniState.Failed(e.toUserMessage())
            }
    }

    fun changeStatus(value: AniStatus) {
        val started = (isNew || status == AniStatus.PLANNING) && value == AniStatus.CURRENT
        if (started) startDate = todayStr()
        if (value == AniStatus.COMPLETED) {
            total?.let { progress = it }
            if (startDate == null) startDate = todayStr()
            if (endDate == null) endDate = todayStr()
        }
        status = value
    }

    fun changeProgress(value: Int) {
        val t = total
        val p = value.coerceIn(0, t ?: Int.MAX_VALUE)
        val current = status
        progress = p
        if (t != null && p >= t && p > 0) {
            if (current == AniStatus.REPEATING) repeat++
            if (current != AniStatus.COMPLETED) changeStatus(AniStatus.COMPLETED)
        } else if (p > 0 && (current == null || current == AniStatus.PLANNING || current == AniStatus.PAUSED)) {
            changeStatus(AniStatus.CURRENT)
        }
    }

    fun changeAdvanced(
        name: String,
        value: Double,
    ) {
        advanced[name] = value
        val positives = advanced.values.filter { it > 0.0 }
        score = if (positives.isEmpty()) 0.0 else positives.sum() / positives.size
    }

    fun apply() {
        scope.launch {
            saving = true
            error = null
            try {
                val s = state
                if (s is AniState.Ready && status == null) {
                    if (!isNew &&
                        !AniList.delete(s.data.mediaId)
                    ) {
                        throw IllegalStateException(AppStrings.get(R.string.str_failed_to_remove_from_anilist))
                    }
                } else if (s is AniState.Ready) {
                    val opts = s.data.options
                    AniList.saveEntry(
                        s.data.mediaId,
                        AniListEditUpdate(
                            status = status?.api,
                            score = score,
                            progress = progress,
                            startedAt = startDate,
                            completedAt = endDate,
                            repeat = repeat,
                            priority = priority,
                            isPrivate = isPrivate,
                            hiddenFromStatusLists = hidden,
                            notes = notes,
                            advancedScores =
                                if (advancedVisible) opts.advancedScoring.map { advanced[it] ?: 0.0 } else null,
                            customLists = if (opts.customLists.isNotEmpty()) customSelected.toList() else null,
                        ),
                    )
                    if (mirrorTo != null) {
                        val mirrored =
                            SyncStatus(
                                status = SyncWatchType.from(status?.watch),
                                score = opts.scoreToTen(score),
                                watchedEpisodes = progress,
                                startDate = startDate?.takeIf { it.length == 10 },
                                finishDate = endDate?.takeIf { it.length == 10 },
                                isRewatching = status == AniStatus.REPEATING,
                                rewatchCount = repeat,
                                comments = notes,
                            )
                        TrackerMirror.update(mirrorTo, movie, mirrored)
                    }
                }
                Bookmarks.setStatus(movie, status?.watch)
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.toUserMessage()
            } finally {
                saving = false
            }
        }
    }

    fun delete() {
        scope.launch {
            saving = true
            error = null
            try {
                val s = state
                if (s is AniState.Ready &&
                    !isNew &&
                    !AniList.delete(s.data.mediaId)
                ) {
                    throw IllegalStateException(AppStrings.get(R.string.str_failed_to_remove_from_anilist))
                }
                if (mirrorTo != null) {
                    TrackerMirror.delete(mirrorTo, movie)
                }
                Bookmarks.setStatus(movie, null)
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.toUserMessage()
            } finally {
                saving = false
                confirmDelete = false
            }
        }
    }

    val pickerIndex = picker
    if (pickerIndex != null) {
        val initial = millisOf(if (pickerIndex == 0) startDate else endDate)
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initial)
        AppDatePickerDialog(
            onDismissRequest = { picker = null },
            modifier =
                Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 560.dp),
            shape = MaterialTheme.shapes.extraLarge,
            confirmButton = {
                DialogConfirmButton("OK") {
                    pickerState.selectedDateMillis?.let {
                        if (pickerIndex == 0) startDate = dateOf(it) else endDate = dateOf(it)
                    }
                    picker = null
                }
            },
            dismissButton = { DialogCancelButton { picker = null } },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showCustomLists) {
        var draft by remember { mutableStateOf(customSelected) }
        AppDialog(
            icon = SolarIcons.LineDuotone.ClipboardList.imageVector,
            onDismiss = { showCustomLists = false },
            title = AppStrings.get(R.string.str_custom_list),
            text = {
                if (options.customLists.isEmpty()) {
                    Text(AppStrings.get(R.string.str_your_anilist_account_has_no_custom))
                } else {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        options.customLists.forEach { name ->
                            val checked = name in draft
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        onClick = hapticToggle(checked) {
                                            draft =
                                                if (checked) draft - name else draft + name
                                        },
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = null,
                                )
                                Text(name)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                DialogConfirmButton("OK") {
                    customSelected = draft
                    showCustomLists = false
                }
            },
            dismissButton = { DialogCancelButton { showCustomLists = false } },
        )
    }

    if (confirmDelete) {
        AppDialog(
            icon = SolarIcons.LineDuotone.TrashBinMinimalistic.imageVector,
            onDismiss = { confirmDelete = false },
            title = AppStrings.get(R.string.str_remove_from_list),
            text = {
                Text(
                    if (ready != null && !isNew) {
                        AppStrings.get(R.string.str_this_entry_will_be_removed_from)
                    } else {
                        AppStrings.get(R.string.str_this_anime_s_status_will_be)
                    },
                )
            },
            confirmButton = { DialogDestructiveButton(AppStrings.get(R.string.action_delete)) { delete() } },
            dismissButton = { DialogCancelButton { confirmDelete = false } },
        )
    }

    AppModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = onDismiss,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = hapticClick(block = onDismiss),
                    shapes = ButtonDefaults.shapes(),
                ) { Text(AppStrings.get(R.string.str_cancel)) }
                Button(
                    onClick = hapticClick { apply() },
                    enabled = !saving && state != AniState.Loading && detailsLoaded,
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(if (isNew) AppStrings.get(R.string.str_add) else AppStrings.get(R.string.str_save))
                }
            }

            TrackerStatusToggleRow(
                isSelected = { status != AniStatus.REPEATING && status?.watch == it },
                onSelect = { option ->
                    val target = AniStatus.fromWatch(option)
                    if (target == null) status = null else changeStatus(target)
                },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )

            when (val s = state) {
                is AniState.Failed -> Notice(AppStrings.get(R.string.fmt_anilist_only_local_status_will_be, s.msg))
                AniState.Loading, is AniState.Ready -> {
                    ProgressRow(
                        icon = SolarIcons.LineDuotone.PlayCircle.imageVector,
                        value = progress,
                        total = total,
                        label = AppStrings.get(R.string.str_episode),
                        max = total,
                        shape = groupedItemShape(0, 2),
                        onValueChange = { changeProgress(it) },
                        onMinus = { changeProgress(progress - 1) },
                        onPlus = { changeProgress(progress + 1) },
                    )

                    ScoreSection(
                        format = options.scoreFormat,
                        score = score,
                        shape = groupedItemShape(1, 2),
                        onChange = { score = it },
                    )

                    Spacer(Modifier.height(SheetGroupGap))

                    DateField(
                        SolarIcons.LineDuotone.CalendarDate.imageVector,
                        AppStrings.get(R.string.str_start_date),
                        startDate,
                        { picker = 0 },
                        { startDate = null },
                        groupedItemShape(0, 2),
                    )
                    DateField(
                        SolarIcons.LineDuotone.CalendarCheck.imageVector,
                        AppStrings.get(R.string.str_finish_date),
                        endDate,
                        { picker = 1 },
                        { endDate = null },
                        groupedItemShape(1, 2),
                    )

                    Spacer(Modifier.height(SheetGroupGap))

                    ValueRow(
                        icon = SolarIcons.LineDuotone.DangerTriangle.imageVector,
                        label = AppStrings.get(R.string.fmt_priority, PRIORITY_LABELS[priority.coerceIn(0, 2)]),
                        shape = groupedItemShape(0, 3),
                        minusEnabled = priority > 0,
                        plusEnabled = priority < 2,
                        onMinus = { priority = (priority - 1).coerceIn(0, 2) },
                        onPlus = { priority = (priority + 1).coerceIn(0, 2) },
                    )
                    SwitchRow(
                        SolarIcons.LineDuotone.Repeat.imageVector,
                        AppStrings.get(R.string.str_rewatching),
                        status == AniStatus.REPEATING,
                        { status = if (it) AniStatus.REPEATING else AniStatus.CURRENT },
                        groupedItemShape(1, 3),
                    )
                    ProgressRow(
                        icon = SolarIcons.LineDuotone.RepeatOne.imageVector,
                        value = repeat,
                        total = null,
                        label = AppStrings.get(R.string.str_total_rewatches),
                        max = null,
                        shape = groupedItemShape(2, 3),
                        onValueChange = { repeat = it },
                        onMinus = { repeat = (repeat - 1).coerceAtLeast(0) },
                        onPlus = { repeat++ },
                    )

                    Spacer(Modifier.height(SheetGroupGap))

                    ActionRow(
                        icon = SolarIcons.LineDuotone.ClipboardList.imageVector,
                        title = AppStrings.get(R.string.str_custom_list),
                        shape = groupedItemShape(0, 3),
                    ) { showCustomLists = true }
                    SwitchRow(
                        SolarIcons.LineDuotone.EyeClosed.imageVector,
                        AppStrings.get(R.string.str_hide_from_status_lists),
                        hidden,
                        { hidden = it },
                        groupedItemShape(1, 3),
                    )
                    SwitchRow(
                        SolarIcons.LineDuotone.Lock.imageVector,
                        AppStrings.get(
                            R.string.str_private,
                        ),
                        isPrivate,
                        {
                            isPrivate = it
                        },
                        groupedItemShape(2, 3),
                    )

                    Spacer(Modifier.height(SheetGroupGap))

                    TextRow(
                        SolarIcons.LineDuotone.Notes.imageVector,
                        AppStrings.get(
                            R.string.str_personal_notes,
                        ),
                        notes,
                        {
                            notes =
                                it
                        },
                    )

                    if (advancedVisible) {
                        Spacer(Modifier.height(SheetGroupGap))
                        val advancedCount = options.advancedScoring.size
                        options.advancedScoring.forEachIndexed { index, name ->
                            val value = advanced[name] ?: 0.0
                            if (options.scoreFormat == "POINT_100") {
                                ProgressRow(
                                    icon = SolarIcons.LineDuotone.Star.imageVector,
                                    value = value.toInt(),
                                    total = 100,
                                    label = name,
                                    max = 100,
                                    shape = groupedItemShape(index, advancedCount),
                                    onValueChange = { changeAdvanced(name, it.coerceIn(0, 100).toDouble()) },
                                    onMinus = { changeAdvanced(name, (value - 1).coerceAtLeast(0.0)) },
                                    onPlus = { changeAdvanced(name, (value + 1).coerceAtMost(100.0)) },
                                )
                            } else {
                                DecimalScoreRow(
                                    icon = SolarIcons.LineDuotone.Star.imageVector,
                                    value = value,
                                    label = name,
                                    shape = groupedItemShape(index, advancedCount),
                                    onChange = { changeAdvanced(name, it) },
                                )
                            }
                        }
                    }
                }
            }

            error?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            Spacer(Modifier.height(SheetGroupGap))
            val footerCount = if (mirrorCandidate != null) 3 else 2
            var footerIndex = 0
            if (mirrorCandidate != null) {
                SwitchRow(
                    SolarIcons.LineDuotone.Cloud.imageVector,
                    AppStrings.get(R.string.str_also_sync_to_mal),
                    mirrorOn,
                    { SyncSourcePref.setMirror(it) },
                    groupedItemShape(footerIndex++, footerCount),
                )
            }
            SwitchRow(
                SolarIcons.LineDuotone.RefreshCircle.imageVector,
                AppStrings.get(R.string.str_auto_sync),
                autoSync,
                { AniList.updateAutoSync(it) },
                groupedItemShape(footerIndex++, footerCount),
            )

            val canDelete = (ready != null && !isNew) || bookmarks.statusOf(movie.id) != null
            DeleteRow(
                enabled = canDelete && !saving,
                shape = groupedItemShape(footerIndex, footerCount),
            ) { confirmDelete = true }
        }
    }
}
