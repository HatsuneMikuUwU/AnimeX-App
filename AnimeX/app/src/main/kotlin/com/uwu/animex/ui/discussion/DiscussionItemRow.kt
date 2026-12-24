@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.discussion

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppDropdownMenu
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.FloatingGlassMenuItem
import com.uwu.animex.ui.common.UserAvatar
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.rememberStableHapticAction
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.boldduotone.CrownStar
import io.github.wolfeleo2.solaricons.boldduotone.CupStar
import io.github.wolfeleo2.solaricons.boldduotone.Dislike as DislikeBold
import io.github.wolfeleo2.solaricons.boldduotone.Like as LikeBold
import io.github.wolfeleo2.solaricons.boldduotone.MedalRibbonStar
import io.github.wolfeleo2.solaricons.lineduotone.Dislike
import io.github.wolfeleo2.solaricons.lineduotone.Flag
import io.github.wolfeleo2.solaricons.lineduotone.Like
import io.github.wolfeleo2.solaricons.lineduotone.PenNewSquare
import io.github.wolfeleo2.solaricons.lineduotone.Reply
import io.github.wolfeleo2.solaricons.lineduotone.TrashBinTrash
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
private fun SwipeToReply(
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
private fun ActionLabel(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    active: Boolean = false,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val color = if (active) cs.primary else cs.onSurfaceVariant
    Row(
        modifier
            .then(if (enabled && !readOnly) Modifier.hapticClick(onClick = onClick) else Modifier)
            .clip(RoundedCornerShape(12.dp))
            .alpha(if (enabled || readOnly) 1f else 0.38f)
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
private fun ThreadToggle(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .then(if (enabled) Modifier.hapticClick(onClick = onClick) else Modifier)
            .clip(RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = cs.primary,
        )
    }
}

@Composable
private fun ReplyItem(
    reply: UserApi.Discussion,
    canReply: Boolean,
    onReply: () -> Unit,
    currentUserId: String? = null,
    loggedIn: Boolean = false,
    actionBusy: Boolean = false,
    socialActions: Boolean = true,
    onEdit: (UserApi.Discussion, String, () -> Unit) -> Unit = { _, _, _ -> },
    onDelete: (UserApi.Discussion, () -> Unit) -> Unit = { _, _ -> },
    onReport: (UserApi.Discussion, () -> Unit) -> Unit = { _, _ -> },
    onReact: (UserApi.Discussion, String) -> Unit = { _, _ -> },
    highlighted: Boolean = false,
    readOnly: Boolean = false,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
) {
    val cs = MaterialTheme.colorScheme
    val isMine = !currentUserId.isNullOrBlank() && reply.userId == currentUserId
    val hasId = !reply.id.isNullOrBlank()
    var actionsExpanded by remember(reply.id) { mutableStateOf(false) }
    var editDialog by remember(reply.id) { mutableStateOf(false) }
    var deleteDialog by remember(reply.id) { mutableStateOf(false) }
    var reportDialog by remember(reply.id) { mutableStateOf(false) }
    var editText by remember(reply.id, reply.body()) { mutableStateOf(reply.body()) }
    val canOpenActions = !readOnly && loggedIn && hasId && !actionBusy
    val reactEnabled = loggedIn && hasId
    val liked = reply.reaction.equals("Y", true)
    val disliked = reply.reaction.equals("N", true)
    val rawReplyTime = reply.time ?: reply.createdAt
    val time = remember(rawReplyTime) { formatDiscussionTime(rawReplyTime) }
    val meta =
        listOfNotNull(
            time?.takeIf { it.isNotBlank() },
            AppStrings.get(R.string.global_chat_edited).takeIf { !reply.timeUpdated.isNullOrBlank() },
        ).joinToString(" · ")
    val replyUserId = reply.userId?.takeIf { it.isNotBlank() }
    val openReplyProfile = {
        replyUserId?.let { onOpenProfile(it, reply.username, reply.pokemon ?: reply.image) }
        Unit
    }
    val bubbleColor by animateColorAsState(
        targetValue =
            when {
                highlighted -> cs.tertiaryContainer
                isMine -> cs.primaryContainer
                else -> cs.surfaceContainer
            },
        animationSpec = tween(durationMillis = 450),
        label = "reply-highlight",
    )
    SwipeToReply(enabled = canReply, onReply = onReply) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            UserAvatar(
                reply.username,
                size = ReplyAvatarSize,
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .then(if (replyUserId != null) Modifier.hapticClick(onClick = openReplyProfile) else Modifier),
                pokemon = reply.pokemon ?: reply.image,
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Box {
                    Surface(
                        color = bubbleColor,
                        shape = RoundedCornerShape(18.dp),
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .then(
                                    if (replyUserId != null || canOpenActions) {
                                        Modifier.hapticClick(
                                            onLongClick = { if (canOpenActions) actionsExpanded = true },
                                            onClick = openReplyProfile,
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                    ) {
                        Column(
                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                reply.username ?: AppStrings.get(R.string.str_user),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isMine) cs.onPrimaryContainer else cs.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (reply.body().isNotBlank()) {
                                Text(reply.body(), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    AppDropdownMenu(expanded = actionsExpanded, onDismissRequest = { actionsExpanded = false }) {
                        if (isMine) {
                            FloatingGlassMenuItem(
                                text = { Text(AppStrings.get(R.string.str_edit)) },
                                enabled = !actionBusy,
                                onClick = {
                                    actionsExpanded = false
                                    editText = reply.body()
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
                    if (!readOnly) {
                        ActionLabel(
                            AppStrings.get(R.string.str_reply),
                            enabled = canReply,
                            onClick = onReply,
                        )
                    }
                    if (socialActions) {
                        ActionLabel(
                            text = reply.likeCount ?: "0",
                            icon = if (liked) SolarIcons.BoldDuotone.LikeBold.imageVector else SolarIcons.LineDuotone.Like.imageVector,
                            active = liked,
                            enabled = reactEnabled,
                            readOnly = readOnly,
                            onClick = { onReact(reply, if (liked) "-" else "Y") },
                        )
                        ActionLabel(
                            text = reply.dislikeCount ?: "0",
                            icon = if (disliked) SolarIcons.BoldDuotone.DislikeBold.imageVector else SolarIcons.LineDuotone.Dislike.imageVector,
                            active = disliked,
                            enabled = reactEnabled,
                            readOnly = readOnly,
                            onClick = { onReact(reply, if (disliked) "-" else "N") },
                        )
                    }
                }
            }
        }
    }

    if (editDialog) {
        AppDialog(
            icon = SolarIcons.LineDuotone.PenNewSquare.imageVector,
            title = AppStrings.get(R.string.str_edit_comment),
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
                    if (!actionBusy && editText.isNotBlank() && editText.trim() != reply.body().trim()) {
                        onEdit(reply, editText.trim()) { editDialog = false }
                    }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) editDialog = false } },
        )
    }

    if (deleteDialog) {
        AppDialog(
            icon = SolarIcons.LineDuotone.TrashBinTrash.imageVector,
            title = AppStrings.get(R.string.str_delete_comment),
            onDismiss = { if (!actionBusy) deleteDialog = false },
            text = { Text(AppStrings.get(R.string.str_this_action_cannot_be_undone)) },
            confirmButton = {
                DialogDestructiveButton(AppStrings.get(R.string.action_delete)) {
                    if (!actionBusy) onDelete(reply) { deleteDialog = false }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) deleteDialog = false } },
        )
    }

    if (reportDialog) {
        AppDialog(
            icon = SolarIcons.LineDuotone.Flag.imageVector,
            title = AppStrings.get(R.string.str_report_comment),
            onDismiss = { if (!actionBusy) reportDialog = false },
            text = { Text(AppStrings.get(R.string.str_your_report_will_be_sent_to)) },
            confirmButton = {
                DialogConfirmButton(AppStrings.get(R.string.str_report)) {
                    if (!actionBusy) onReport(reply) { reportDialog = false }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) reportDialog = false } },
        )
    }
}

@Composable
internal fun DiscussionRow(
    discussion: UserApi.Discussion,
    currentUserId: String?,
    loggedIn: Boolean,
    isEpisode: Boolean,
    actionBusy: Boolean,
    thread: ThreadState?,
    onToggleReplies: () -> Unit,
    onStartReply: (ReplyTarget) -> Unit,
    onEdit: (UserApi.Discussion, String, () -> Unit) -> Unit,
    onDelete: (UserApi.Discussion, () -> Unit) -> Unit,
    onReport: (UserApi.Discussion, () -> Unit) -> Unit,
    onReact: (UserApi.Discussion, String) -> Unit,
    onReplyEdit: (UserApi.Discussion, String, () -> Unit) -> Unit = { _, _, _ -> },
    onReplyDelete: (UserApi.Discussion, () -> Unit) -> Unit = { _, _ -> },
    onReplyReport: (UserApi.Discussion, () -> Unit) -> Unit = { _, _ -> },
    onReplyReact: (UserApi.Discussion, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    highlightedId: String? = null,
    readOnly: Boolean = false,
    socialActions: Boolean = isEpisode,
    allowReactions: Boolean = !readOnly,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
) {
    val cs = MaterialTheme.colorScheme
    val isMine = !currentUserId.isNullOrBlank() && discussion.userId == currentUserId
    val hasId = !discussion.id.isNullOrBlank()
    var actionsExpanded by remember(discussion.id) { mutableStateOf(false) }
    var editDialog by remember(discussion.id) { mutableStateOf(false) }
    var deleteDialog by remember(discussion.id) { mutableStateOf(false) }
    var reportDialog by remember(discussion.id) { mutableStateOf(false) }
    var editText by remember(discussion.id, discussion.body()) { mutableStateOf(discussion.body()) }
    val canOpenActions = !readOnly && loggedIn && hasId && !actionBusy
    val canReply = !readOnly && socialActions && loggedIn && hasId && !actionBusy
    val replyCount = discussion.replyCount?.toIntOrNull() ?: 0
    val expanded = thread?.expanded == true
    val showThreadLine =
        thread != null && thread.expanded && !thread.loading && thread.replies.isNotEmpty()
    val lineColor = cs.outlineVariant
    val liked = discussion.reaction.equals("Y", true)
    val disliked = discussion.reaction.equals("N", true)
    val reactEnabled = loggedIn && hasId
    val rawDiscussionTime = discussion.time ?: discussion.createdAt
    val time = remember(rawDiscussionTime) { formatDiscussionTime(rawDiscussionTime) }
    val meta =
        listOfNotNull(
            time?.takeIf { it.isNotBlank() },
            AppStrings.get(R.string.global_chat_edited).takeIf { !discussion.timeUpdated.isNullOrBlank() },
        ).joinToString(" · ")
    val replyToComment = {
        onStartReply(
            ReplyTarget(discussion, discussion.username ?: AppStrings.get(R.string.str_user), discussion.body(), false),
        )
    }

    Column(
        modifier
            .fillMaxWidth()
            .drawBehind {
                if (showThreadLine) {
                    val x = AvatarSize.toPx() / 2
                    drawLine(
                        color = lineColor,
                        start = Offset(x, AvatarSize.toPx() + 6.dp.toPx()),
                        end = Offset(x, size.height - 12.dp.toPx()),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SwipeToReply(enabled = canReply, onReply = replyToComment) {
            val authorId = discussion.userId?.takeIf { it.isNotBlank() }
            val openAuthorProfile = {
                authorId?.let { onOpenProfile(it, discussion.username, discussion.pokemon ?: discussion.image) }
                Unit
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                UserAvatar(
                    discussion.username,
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
                    pokemon = discussion.pokemon ?: discussion.image,
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    val isHighlighted = !highlightedId.isNullOrBlank() && discussion.id == highlightedId
                    val bubbleColor by animateColorAsState(
                        targetValue =
                            when {
                                isHighlighted -> cs.tertiaryContainer
                                isMine -> cs.primaryContainer
                                else -> cs.surfaceContainer
                            },
                        animationSpec = tween(durationMillis = 450),
                        label = "discussion-highlight",
                    )
                    Box {
                        Surface(
                            color = bubbleColor,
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
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        discussion.username ?: AppStrings.get(R.string.str_user),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isMine) cs.onPrimaryContainer else cs.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (discussion.type.equals("A", true)) {
                                        Text("Admin", style = MaterialTheme.typography.labelSmall, color = cs.tertiary)
                                    }
                                    discussion.rank?.trim()?.toIntOrNull()?.takeIf { it > 0 }?.let { rank ->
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
                                if (discussion.body().isNotBlank()) {
                                    Text(discussion.body(), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                        AppDropdownMenu(expanded = actionsExpanded, onDismissRequest = { actionsExpanded = false }) {
                            if (isMine) {
                                FloatingGlassMenuItem(
                                    text = { Text(AppStrings.get(R.string.str_edit)) },
                                    enabled = !actionBusy,
                                    onClick = {
                                        actionsExpanded = false
                                        editText = discussion.body()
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
                        if (socialActions) {
                            if (!readOnly) {
                                ActionLabel(
                                    AppStrings.get(R.string.str_reply),
                                    enabled = canReply,
                                    onClick = replyToComment,
                                )
                            }
                            ActionLabel(
                                text = discussion.likeCount ?: "0",
                                icon = if (liked) SolarIcons.BoldDuotone.LikeBold.imageVector else SolarIcons.LineDuotone.Like.imageVector,
                                active = liked,
                                enabled = reactEnabled,
                                readOnly = !allowReactions,
                                onClick = { onReact(discussion, if (liked) "-" else "Y") },
                            )
                            ActionLabel(
                                text = discussion.dislikeCount ?: "0",
                                icon = if (disliked) SolarIcons.BoldDuotone.DislikeBold.imageVector else SolarIcons.LineDuotone.Dislike.imageVector,
                                active = disliked,
                                enabled = reactEnabled,
                                readOnly = !allowReactions,
                                onClick = { onReact(discussion, if (disliked) "-" else "N") },
                            )
                        }
                    }
                }
            }
        }
        if (socialActions && (replyCount > 0 || expanded)) {
            Column(
                Modifier.fillMaxWidth().padding(start = ThreadIndent),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!expanded) {
                    ThreadToggle(
                        AppStrings.get(R.string.fmt_view_replies, replyCount),
                        enabled = hasId,
                        onClick = onToggleReplies,
                    )
                } else {
                    when {
                        thread.loading ->
                            Text(
                                AppStrings.get(R.string.str_loading_replies),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        thread.replies.isEmpty() ->
                            Text(
                                AppStrings.get(R.string.str_no_replies_yet),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        else -> {
                            thread.replies.forEach { reply ->
                                ReplyItem(
                                    reply = reply,
                                    currentUserId = currentUserId,
                                    loggedIn = loggedIn,
                                    actionBusy = actionBusy,
                                    socialActions = socialActions,
                                    onEdit = onReplyEdit,
                                    onDelete = onReplyDelete,
                                    onReport = onReplyReport,
                                    onReact = onReplyReact,
                                    highlighted = !highlightedId.isNullOrBlank() && reply.id == highlightedId,
                                    readOnly = readOnly,
                                    canReply = canReply,
                                    onReply = {
                                        onStartReply(
                                            ReplyTarget(
                                                parent = discussion,
                                                username = reply.username ?: AppStrings.get(R.string.str_user),
                                                snippet = reply.body(),
                                                mention = true,
                                            ),
                                        )
                                    },
                                    onOpenProfile = onOpenProfile,
                                )
                            }
                        }
                    }
                    ThreadToggle(AppStrings.get(R.string.str_hide_replies), enabled = true, onClick = onToggleReplies)
                }
            }
        }
    }

    if (editDialog) {
        AppDialog(
            icon = SolarIcons.LineDuotone.PenNewSquare.imageVector,
            title = if (isEpisode) {
                AppStrings.get(
                    R.string.str_edit_comment,
                )
            } else {
                AppStrings.get(R.string.str_edit_discussion)
            },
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
                    if (!actionBusy && editText.isNotBlank() && editText.trim() != discussion.body().trim()) {
                        onEdit(discussion, editText.trim()) { editDialog = false }
                    }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) editDialog = false } },
        )
    }

    if (deleteDialog) {
        AppDialog(
            icon = SolarIcons.LineDuotone.TrashBinTrash.imageVector,
            title = if (isEpisode) {
                AppStrings.get(
                    R.string.str_delete_comment,
                )
            } else {
                AppStrings.get(R.string.str_delete_discussion)
            },
            onDismiss = { if (!actionBusy) deleteDialog = false },
            text = { Text(AppStrings.get(R.string.str_this_action_cannot_be_undone)) },
            confirmButton = {
                DialogDestructiveButton(AppStrings.get(R.string.action_delete)) {
                    if (!actionBusy) onDelete(discussion) { deleteDialog = false }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) deleteDialog = false } },
        )
    }

    if (reportDialog) {
        AppDialog(
            icon = SolarIcons.LineDuotone.Flag.imageVector,
            title = if (isEpisode) {
                AppStrings.get(
                    R.string.str_report_comment,
                )
            } else {
                AppStrings.get(R.string.str_report_discussion)
            },
            onDismiss = { if (!actionBusy) reportDialog = false },
            text = { Text(AppStrings.get(R.string.str_your_report_will_be_sent_to)) },
            confirmButton = {
                DialogConfirmButton(AppStrings.get(R.string.str_report)) {
                    if (!actionBusy) onReport(discussion) { reportDialog = false }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) reportDialog = false } },
        )
    }
}

private val DiscussionTimePatterns =
    listOf(
        "yyyy-MM-dd HH:mm:ss" to "Asia/Jakarta",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX" to null,
        "yyyy-MM-dd'T'HH:mm:ssXXX" to null,
        "yyyy-MM-dd'T'HH:mm:ss'Z'" to "UTC",
        "yyyy-MM-dd'T'HH:mm:ss" to "Asia/Jakarta",
        "yyyy-MM-dd" to "Asia/Jakarta",
    )

private val RelativeAgoEn =
    Regex(
        """^(\d+|a|an)\s+(second|minute|hour|day|week|month|year)s?\s+ago$""",
        RegexOption.IGNORE_CASE,
    )

private val RelativeAgoId =
    Regex(
        """^(\d+|se)\s*(detik|menit|jam|hari|minggu|bulan|tahun)\s+(?:yang\s+)?lalu$""",
        RegexOption.IGNORE_CASE,
    )

private fun formatRelativeUnit(
    count: Long,
    unitKey: String,
): String {
    val singular = count == 1L
    val unit =
        when (unitKey) {
            "second", "detik" ->
                AppStrings.get(if (singular) R.string.str_time_second_one else R.string.str_time_second_other)
            "minute", "menit" ->
                AppStrings.get(if (singular) R.string.str_time_minute_one else R.string.str_time_minute_other)
            "hour", "jam" ->
                AppStrings.get(if (singular) R.string.str_time_hour_one else R.string.str_time_hour_other)
            "day", "hari" ->
                AppStrings.get(if (singular) R.string.str_time_day_one else R.string.str_time_day_other)
            "week", "minggu" ->
                AppStrings.get(if (singular) R.string.str_time_week_one else R.string.str_time_week_other)
            "month", "bulan" ->
                AppStrings.get(if (singular) R.string.str_time_month_one else R.string.str_time_month_other)
            else ->
                AppStrings.get(if (singular) R.string.str_time_year_one else R.string.str_time_year_other)
        }
    return AppStrings.get(R.string.fmt_ago, count.toString(), unit)
}

private val DiscussionTimeFormatters: ThreadLocal<List<SimpleDateFormat>> =
    object : ThreadLocal<List<SimpleDateFormat>>() {
        override fun initialValue(): List<SimpleDateFormat> =
            DiscussionTimePatterns.map { (pattern, tzId) ->
                SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                    if (tzId != null) timeZone = TimeZone.getTimeZone(tzId)
                }
            }
    }

internal fun formatDiscussionTime(raw: String?): String? {
    val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    RelativeAgoEn.matchEntire(trimmed)?.let { m ->
        val num = m.groupValues[1].toLongOrNull() ?: 1L
        return formatRelativeUnit(num.coerceAtLeast(1L), m.groupValues[2].lowercase(Locale.US))
    }
    RelativeAgoId.matchEntire(trimmed)?.let { m ->
        val num = m.groupValues[1].toLongOrNull() ?: 1L
        return formatRelativeUnit(num.coerceAtLeast(1L), m.groupValues[2].lowercase(Locale.US))
    }
    if (trimmed.length < 10 || !trimmed[0].isDigit() || trimmed[4] != '-') return trimmed
    var parsedMs: Long? = null
    val formatters = DiscussionTimeFormatters.get() ?: emptyList()
    for (fmt in formatters) {
        try {
            val parsed = fmt.parse(trimmed)
            if (parsed != null) {
                parsedMs = parsed.time
                break
            }
        } catch (_: Throwable) {
        }
    }
    val epochMs = parsedMs ?: return trimmed
    val diffSec = ((System.currentTimeMillis() - epochMs) / 1000L).coerceAtLeast(1L)
    val (value, oneRes, otherRes) =
        when {
            diffSec < 60L -> Triple(diffSec, R.string.str_time_second_one, R.string.str_time_second_other)
            diffSec < 3600L -> Triple(diffSec / 60L, R.string.str_time_minute_one, R.string.str_time_minute_other)
            diffSec < 86_400L -> Triple(diffSec / 3600L, R.string.str_time_hour_one, R.string.str_time_hour_other)
            diffSec < 604_800L -> Triple(diffSec / 86_400L, R.string.str_time_day_one, R.string.str_time_day_other)
            diffSec < 2_592_000L -> Triple(diffSec / 604_800L, R.string.str_time_week_one, R.string.str_time_week_other)
            diffSec < 31_536_000L ->
                Triple(diffSec / 2_592_000L, R.string.str_time_month_one, R.string.str_time_month_other)
            else -> Triple(diffSec / 31_536_000L, R.string.str_time_year_one, R.string.str_time_year_other)
        }
    val unit = AppStrings.get(if (value == 1L) oneRes else otherRes)
    return AppStrings.get(R.string.fmt_ago, value.toString(), unit)
}
