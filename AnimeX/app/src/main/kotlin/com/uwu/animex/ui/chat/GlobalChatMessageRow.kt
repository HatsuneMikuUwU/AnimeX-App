@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalFoundationApi::class,
)

package com.uwu.animex.ui.chat

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.GlobalChatMessage
import com.uwu.animex.data.model.Movie
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppDropdownMenu
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.FloatingGlassMenuItem
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.UserAvatar
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.rememberStableHapticAction
import com.uwu.animex.ui.common.resolvedPoster
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.boldduotone.CrownStar
import io.github.wolfeleo2.solaricons.boldduotone.CupStar
import io.github.wolfeleo2.solaricons.boldduotone.MedalRibbonStar
import io.github.wolfeleo2.solaricons.lineduotone.Flag
import io.github.wolfeleo2.solaricons.lineduotone.PenNewSquare
import io.github.wolfeleo2.solaricons.lineduotone.Reply
import io.github.wolfeleo2.solaricons.lineduotone.TrashBinTrash
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
private fun ChatSwipeToReply(
    enabled: Boolean,
    onReply: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val triggerPx = with(LocalDensity.current) { SwipeTrigger.toPx() }
    val maxPx = triggerPx * 1.35f
    val scope = rememberCoroutineScope()
    var offset by remember { mutableFloatStateOf(0f) }
    val passed by remember(triggerPx) { derivedStateOf { offset <= -triggerPx } }
    val tick = rememberStableHapticAction(HapticFeedbackType.SegmentTick)
    val latestReply by rememberUpdatedState(onReply)

    Box(
        modifier
            .fillMaxWidth()
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                var crossed = false
                val settle: () -> Unit = {
                    scope.launch {
                        animate(
                            initialValue = offset,
                            targetValue = 0f,
                            animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
                        ) { value, _ -> offset = value }
                    }
                }
                detectHorizontalDragGestures(
                    onDragStart = { crossed = false },
                    onDragEnd = {
                        val triggered = offset <= -triggerPx
                        settle()
                        if (triggered) latestReply()
                    },
                    onDragCancel = { settle() },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val step = if (offset <= -triggerPx) dragAmount * 0.4f else dragAmount
                        offset = (offset + step).coerceIn(-maxPx, 0f)
                        val nowCrossed = offset <= -triggerPx
                        if (nowCrossed && !crossed) tick()
                        crossed = nowCrossed
                    },
                )
            },
    ) {
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp)
                .size(36.dp)
                .graphicsLayer {
                    val progress = (-offset / triggerPx).coerceIn(0f, 1f)
                    alpha = progress
                    scaleX = 0.6f + 0.4f * progress
                    scaleY = scaleX
                }.background(if (passed) cs.primary else cs.surfaceContainerHighest, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                SolarIcons.LineDuotone.Reply.imageVector,
                contentDescription = null,
                tint = if (passed) cs.onPrimary else cs.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Box(Modifier.offset { IntOffset(offset.roundToInt(), 0) }) { content() }
    }
}

@Composable
private fun ChatActionLabel(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val color = if (active) cs.primary else cs.onSurfaceVariant
    Row(
        modifier
            .then(if (enabled) Modifier.hapticClick(onClick = onClick) else Modifier)
            .clip(RoundedCornerShape(12.dp))
            .alpha(if (enabled) 1f else 0.38f)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        if (text.isNotEmpty()) {
            Text(
                text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                color = color,
            )
        }
    }
}

@Composable
internal fun GlobalChatRow(
    message: GlobalChatMessage,
    currentUserId: String?,
    loggedIn: Boolean,
    actionBusy: Boolean,
    highlighted: Boolean = false,
    onStartReply: () -> Unit,
    onJumpToReply: (String) -> Unit = {},
    onCopy: (String) -> Unit,
    onEdit: (GlobalChatMessage, String, () -> Unit) -> Unit,
    onDelete: (GlobalChatMessage, () -> Unit) -> Unit,
    onReport: (GlobalChatMessage, () -> Unit) -> Unit,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit,
    onOpenMovie: (String) -> Unit,
    onOpenImage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isMine = !currentUserId.isNullOrBlank() && message.id_user == currentUserId
    val hasId = !message.id.isNullOrBlank()
    val bodyText = message.text?.takeIf { it.isNotBlank() && !it.equals("null", true) }.orEmpty()
    val imgUrl = message.image_url?.takeIf { it.isNotBlank() && !it.equals("null", true) }
    var actionsExpanded by remember(message.id) { mutableStateOf(false) }
    var editDialog by remember(message.id) { mutableStateOf(false) }
    var deleteDialog by remember(message.id) { mutableStateOf(false) }
    var reportDialog by remember(message.id) { mutableStateOf(false) }
    var editText by remember(message.id, bodyText) { mutableStateOf(bodyText) }
    val canOpenActions = (loggedIn && hasId && !actionBusy) || bodyText.isNotBlank()
    val canReply = loggedIn && hasId && !actionBusy
    val timeLabel =
        message.time_hour?.takeIf { it.isNotBlank() }
            ?: message.time?.takeIf { it.isNotBlank() }
    val isEdited = !message.time_updated.isNullOrBlank() && !message.time_updated.equals("null", true)
    val meta =
        listOfNotNull(
            timeLabel,
            AppStrings.get(R.string.global_chat_edited).takeIf { isEdited },
        ).joinToString(" · ")
    val baseBubbleColor = if (isMine) cs.primaryContainer else cs.surfaceContainer
    val highlightBubbleColor =
        if (isMine) {
            cs.primary.copy(alpha = 0.28f).compositeOver(baseBubbleColor)
        } else {
            cs.primaryContainer.copy(alpha = 0.7f).compositeOver(baseBubbleColor)
        }
    val bubbleColor by animateColorAsState(
        targetValue = if (highlighted) highlightBubbleColor else baseBubbleColor,
        animationSpec = tween(durationMillis = 320),
        label = "chat-bubble-highlight",
    )
    val bubbleFg = if (isMine) cs.onPrimaryContainer else cs.onSurface
    val subFg = if (isMine) cs.onPrimaryContainer.copy(alpha = 0.72f) else cs.onSurfaceVariant

    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ChatSwipeToReply(enabled = canReply, onReply = onStartReply) {
            val authorId = message.id_user?.takeIf { it.isNotBlank() }
            val openAuthorProfile = {
                authorId?.let { onOpenProfile(it, message.username, message.pokemon) }
                Unit
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                UserAvatar(
                    message.username,
                    size = AvatarSize,
                    modifier =
                        Modifier
                            .clip(CircleShape)
                            .then(
                                if (authorId !=
                                    null
                                ) {
                                    Modifier.hapticClick(onClick = openAuthorProfile)
                                } else {
                                    Modifier
                                },
                            ),
                    pokemon = message.pokemon,
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Box {
                        Surface(
                            color = bubbleColor,
                            contentColor = bubbleFg,
                            shape = BubbleShape,
                            modifier =
                                Modifier
                                    .clip(BubbleShape)
                                    .hapticClick(
                                        onLongClick = { if (canOpenActions) actionsExpanded = true },
                                        onClick = openAuthorProfile,
                                    ),
                        ) {
                            Column(
                                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        message.username?.takeIf { it.isNotBlank() }
                                            ?: AppStrings.get(R.string.str_user),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isMine) cs.onPrimaryContainer else cs.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (message.type.equals("A", true)) {
                                        Text("Admin", style = MaterialTheme.typography.labelSmall, color = cs.tertiary)
                                    }
                                    message.rank?.trim()?.toIntOrNull()?.takeIf { it > 0 }?.let { rank ->
                                        if (rank in 1..10) {
                                            val (rankIcon, rankBg, rankFg) =
                                                when (rank) {
                                                    1 -> Triple(
                                                        SolarIcons.BoldDuotone.CupStar.imageVector,
                                                        cs.primaryContainer,
                                                        cs.onPrimaryContainer,
                                                    )
                                                    2 -> Triple(
                                                        SolarIcons.BoldDuotone.CrownStar.imageVector,
                                                        cs.secondaryContainer,
                                                        cs.onSecondaryContainer,
                                                    )
                                                    else -> Triple(
                                                        SolarIcons.BoldDuotone.MedalRibbonStar.imageVector,
                                                        cs.tertiaryContainer,
                                                        cs.onTertiaryContainer,
                                                    )
                                                }
                                            Surface(shape = CircleShape, color = rankBg) {
                                                Icon(
                                                    imageVector = rankIcon,
                                                    contentDescription = "#$rank",
                                                    tint = rankFg,
                                                    modifier = Modifier
                                                        .padding(
                                                            horizontal = 6.dp,
                                                            vertical = 3.dp,
                                                        ).size(14.dp),
                                                )
                                            }
                                        } else {
                                            Surface(shape = CircleShape, color = cs.surfaceContainerHighest) {
                                                Text(
                                                    "#$rank",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = cs.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }

                                val replyId = message.id_chat_replay?.takeIf { it.isNotBlank() }
                                if (replyId != null &&
                                    (!message.text_replay.isNullOrBlank() || !message.user_name_replay.isNullOrBlank())
                                ) {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(bubbleFg.copy(alpha = 0.08f))
                                            .hapticClick(onClick = { onJumpToReply(replyId) })
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            Modifier
                                                .width(3.dp)
                                                .height(26.dp)
                                                .clip(CircleShape)
                                                .background(if (isMine) cs.onPrimaryContainer else cs.primary),
                                        )
                                        Column(Modifier.weight(1f)) {
                                            message.user_name_replay?.takeIf { it.isNotBlank() }?.let { ru ->
                                                Text(
                                                    text = ru,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isMine) cs.onPrimaryContainer else cs.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text(
                                                text =
                                                    message.text_replay?.takeIf { it.isNotBlank() }
                                                        ?: AppStrings.get(R.string.global_chat_image_attached),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = subFg,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }

                                if (imgUrl != null) {
                                    val platformCtx = LocalPlatformContext.current
                                    val imgRequest =
                                        remember(imgUrl, platformCtx) {
                                            ImageRequest
                                                .Builder(platformCtx)
                                                .data(imgUrl)
                                                .size(720)
                                                .build()
                                        }
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 120.dp, max = 220.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .hapticClick { onOpenImage(imgUrl) },
                                    ) {
                                        AsyncImage(
                                            model = imgRequest,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }

                                if (bodyText.isNotBlank()) {
                                    Text(bodyText, style = MaterialTheme.typography.bodyMedium)
                                }

                                message.movie?.let { m ->
                                    val mid = m.id?.takeIf { it.isNotBlank() }
                                    if (mid != null && !m.title.isNullOrBlank()) {
                                        AttachedMovieCard(
                                            movie = m,
                                            onClick = { onOpenMovie(mid) },
                                        )
                                    }
                                }
                            }
                        }
                        AppDropdownMenu(expanded = actionsExpanded, onDismissRequest = { actionsExpanded = false }) {
                            if (bodyText.isNotBlank()) {
                                FloatingGlassMenuItem(
                                    text = { Text(AppStrings.get(R.string.crash_log_copy)) },
                                    onClick = {
                                        actionsExpanded = false
                                        onCopy(bodyText)
                                    },
                                )
                            }
                            if (loggedIn && hasId) {
                                if (isMine) {
                                    FloatingGlassMenuItem(
                                        text = { Text(AppStrings.get(R.string.str_edit)) },
                                        enabled = !actionBusy,
                                        onClick = {
                                            actionsExpanded = false
                                            editText = bodyText
                                            editDialog = true
                                        },
                                    )
                                    FloatingGlassMenuItem(
                                        text = { Text(AppStrings.get(R.string.action_delete)) },
                                        enabled = !actionBusy,
                                        isDestructive = true,
                                        onClick = {
                                            actionsExpanded = false
                                            deleteDialog = true
                                        },
                                    )
                                } else {
                                    FloatingGlassMenuItem(
                                        text = { Text(AppStrings.get(R.string.str_report)) },
                                        enabled = !actionBusy,
                                        isDestructive = true,
                                        onClick = {
                                            actionsExpanded = false
                                            reportDialog = true
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Row(Modifier.padding(start = 6.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (meta.isNotEmpty()) {
                            Text(
                                meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false).padding(horizontal = 8.dp),
                            )
                        }
                        ChatActionLabel(
                            AppStrings.get(R.string.str_reply),
                            enabled = canReply,
                            onClick = onStartReply,
                        )
                    }
                }
            }
        }
    }

    if (editDialog) {
        AppDialog(
            icon = SolarIcons.LineDuotone.PenNewSquare.imageVector,
            title = AppStrings.get(R.string.global_chat_editing),
            onDismiss = { if (!actionBusy) editDialog = false },
            text = {
                val editState = rememberTextFieldState(initialText = editText)
                LaunchedEffect(editState) {
                    snapshotFlow { editState.text.toString() }.collect { editText = it }
                }
                OutlinedTextField(
                    state = editState,
                    label = { Text(AppStrings.get(R.string.str_text)) },
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 6),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                DialogConfirmButton(AppStrings.get(R.string.str_save)) {
                    if (!actionBusy && editText.isNotBlank() && editText.trim() != bodyText.trim()) {
                        onEdit(message, editText.trim()) { editDialog = false }
                    }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) editDialog = false } },
        )
    }

    if (deleteDialog) {
        AppDialog(
            icon = SolarIcons.LineDuotone.TrashBinTrash.imageVector,
            title = AppStrings.get(R.string.action_delete),
            onDismiss = { if (!actionBusy) deleteDialog = false },
            text = { Text(AppStrings.get(R.string.global_chat_delete_confirm)) },
            confirmButton = {
                DialogDestructiveButton(AppStrings.get(R.string.action_delete)) {
                    if (!actionBusy) onDelete(message) { deleteDialog = false }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) deleteDialog = false } },
        )
    }

    if (reportDialog) {
        AppDialog(
            icon = SolarIcons.LineDuotone.Flag.imageVector,
            title = AppStrings.get(R.string.str_report),
            onDismiss = { if (!actionBusy) reportDialog = false },
            text = { Text(AppStrings.get(R.string.global_chat_report_confirm)) },
            confirmButton = {
                DialogConfirmButton(AppStrings.get(R.string.str_report)) {
                    if (!actionBusy) onReport(message) { reportDialog = false }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) reportDialog = false } },
        )
    }
}

@Composable
private fun AttachedMovieCard(
    movie: Movie,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cs.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth().hapticClick(role = Role.Button, onClick = onClick),
    ) {
        Row(
            Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Poster(
                url = movie.resolvedPoster(),
                modifier = Modifier.size(40.dp, 56.dp),
                radius = 8.dp,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = movie.title.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta =
                    listOfNotNull(
                        movie.type?.takeIf { it.isNotBlank() }?.let(AppStrings::animeType),
                        movie.year?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
