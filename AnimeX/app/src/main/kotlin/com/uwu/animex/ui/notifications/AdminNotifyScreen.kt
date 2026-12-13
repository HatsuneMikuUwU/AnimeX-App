@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.uwu.animex.ui.notifications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uwu.animex.BuildConfig
import com.uwu.animex.R
import com.uwu.animex.core.notification.AdminFcmSender
import com.uwu.animex.core.notification.AdminNotifyPayload
import com.uwu.animex.core.notification.AdminNotifyType
import com.uwu.animex.core.notification.AppNotifier
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.BadgeStyle
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.ExpressiveChip
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.ShapedIconBadge
import com.uwu.animex.ui.common.SheetItemSurface
import com.uwu.animex.ui.common.SingleItemShape
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.util.WindowBlurEffect
import kotlinx.coroutines.launch

@Composable
fun AdminNotifyScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var config by remember { mutableStateOf(AdminFcmSender.loadConfig(ctx)) }
    val hasVault = remember { AdminFcmSender.hasEmbeddedVault() }
    val codeState = rememberTextFieldState()
    var showCode by remember { mutableStateOf(false) }
    var unlocking by remember { mutableStateOf(false) }

    var selectedType by remember { mutableStateOf(AdminNotifyType.DEV_ANNOUNCEMENT) }
    val defaultTitle = stringResource(R.string.str_dev_announcement_default_title)
    val titleState = rememberTextFieldState(initialText = defaultTitle)
    val bodyState = rememberTextFieldState()
    val urlState = rememberTextFieldState()
    val versionState = rememberTextFieldState(initialText = BuildConfig.VERSION_NAME)

    var sending by remember { mutableStateOf(false) }
    var showLockDialog by remember { mutableStateOf(false) }
    var showConfirmSend by remember { mutableStateOf(false) }
    var selectedGreetingSlot by remember { mutableStateOf(GreetingTimeSlot.forCurrentHour()) }
    var showGreetingSheet by remember { mutableStateOf(false) }

    fun applyGreetingPreset(
        slot: GreetingTimeSlot,
        message: String,
    ) {
        selectedGreetingSlot = slot
        titleState.setTextAndPlaceCursorAtEnd(MIKU_GREETING_TITLE)
        bodyState.setTextAndPlaceCursorAtEnd(message)
        snackbar.show(
            scope,
            ctx.getString(R.string.admin_notify_preset_applied, ctx.getString(slot.labelRes)),
        )
    }

    fun tryUnlock() {
        val code = codeState.text.toString().trim()
        if (code.isEmpty() || unlocking) return
        unlocking = true
        scope.launch {
            val res = AdminFcmSender.unlockVault(ctx, code)
            unlocking = false
            res.fold(
                onSuccess = { saved ->
                    config = saved
                    codeState.setTextAndPlaceCursorAtEnd("")
                    snackbar.show(scope, ctx.getString(R.string.admin_notify_unlocked_ok))
                },
                onFailure = { err ->
                    snackbar.show(
                        scope,
                        err.message ?: ctx.getString(R.string.admin_notify_unlock_failed),
                    )
                },
            )
        }
    }

    val isAnnouncement = selectedType == AdminNotifyType.DEV_ANNOUNCEMENT
    val canSend =
        config.isConfigured &&
            !sending &&
            if (isAnnouncement) {
                bodyState.text.toString().isNotBlank()
            } else {
                versionState.text.toString().isNotBlank()
            }

    Scaffold(
        containerColor = screenContainerColor(),
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        stringResource(R.string.admin_notify_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon = if (config.isConfigured) Icons.Outlined.Lock else null,
                trailingDescription = stringResource(R.string.admin_notify_lock_action),
                onTrailingClick = { showLockDialog = true },
            )
        },
        snackbarHost = { FloatingBulletinHost(snackbar) },
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            val topInset = LocalTopInset.current
            val bottomInset = LocalBottomInset.current
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(top = topInset + 16.dp, bottom = bottomInset + 24.dp),
            ) {
                if (!config.isConfigured) {
                    SectionHeader(stringResource(R.string.admin_notify_section_unlock))
                    SheetItemSurface(shape = if (hasVault) groupedItemShape(0, 2) else SingleItemShape) {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ShapedIconBadge(Icons.Outlined.Lock, style = BadgeStyle.Default)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.admin_notify_locked_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text =
                                        stringResource(
                                            if (hasVault) {
                                                R.string.admin_notify_locked_subtitle
                                            } else {
                                                R.string.admin_notify_vault_missing
                                            },
                                        ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (hasVault) {
                        val fieldColors =
                            OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = Color.Transparent,
                                focusedBorderColor = Color.Transparent,
                                disabledBorderColor = Color.Transparent,
                            )
                        SheetItemSurface(shape = groupedItemShape(1, 2)) {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ShapedIconBadge(
                                    Icons.Outlined.Key,
                                    contentDescription = stringResource(R.string.admin_notify_code_label),
                                )
                                OutlinedSecureTextField(
                                    state = codeState,
                                    label = { Text(stringResource(R.string.admin_notify_code_label)) },
                                    enabled = !unlocking,
                                    textObfuscationMode =
                                        if (showCode) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
                                    trailingIcon = {
                                        IconButton(onClick = { showCode = !showCode }) {
                                            Icon(
                                                if (showCode) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                contentDescription = null,
                                            )
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    onKeyboardAction = { tryUnlock() },
                                    modifier = Modifier.weight(1f),
                                    colors = fieldColors,
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = hapticClick { tryUnlock() },
                            shapes = ButtonDefaults.shapes(),
                            enabled = codeState.text.toString().isNotBlank() && !unlocking,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 54.dp),
                        ) {
                            if (unlocking) {
                                AppLoadingIndicator(Modifier.size(22.dp), color = cs.onPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.admin_notify_unlocking))
                            } else {
                                Icon(Icons.Outlined.LockOpen, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.admin_notify_unlock_button))
                            }
                        }
                    }
                } else {
                    SheetItemSurface(shape = SingleItemShape) {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ShapedIconBadge(Icons.Outlined.CheckCircle, style = BadgeStyle.Selected)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.admin_notify_unlocked_status, config.projectId),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = config.clientEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    SectionHeader(stringResource(R.string.admin_notify_section_target))
                    SheetItemSurface(shape = SingleItemShape) {
                        Column(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val types =
                                    listOf(
                                        Triple(
                                            AdminNotifyType.DEV_ANNOUNCEMENT,
                                            stringResource(R.string.admin_notify_type_announcement),
                                            1.45f,
                                        ),
                                        Triple(
                                            AdminNotifyType.APP_UPDATE_STABLE,
                                            stringResource(R.string.admin_notify_type_stable),
                                            1f,
                                        ),
                                        Triple(
                                            AdminNotifyType.APP_UPDATE_DEV,
                                            stringResource(R.string.admin_notify_type_dev),
                                            0.85f,
                                        ),
                                    )
                                types.forEach { (type, label, weight) ->
                                    val active = selectedType == type
                                    ExpressiveChip(
                                        label = label,
                                        onClick = { selectedType = type },
                                        modifier = Modifier.weight(weight),
                                        containerColor = if (active) cs.primary else cs.surfaceContainerHighest,
                                        contentColor = if (active) cs.onPrimary else cs.onSurfaceVariant,
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cs.surfaceContainerHighest,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector =
                                            when (selectedType) {
                                                AdminNotifyType.DEV_ANNOUNCEMENT -> Icons.Outlined.Campaign
                                                AdminNotifyType.APP_UPDATE_STABLE -> Icons.Outlined.SystemUpdate
                                                AdminNotifyType.APP_UPDATE_DEV -> Icons.Outlined.NewReleases
                                            },
                                        contentDescription = null,
                                        tint = cs.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.admin_notify_topic_fmt, selectedType.topic),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    if (isAnnouncement) {
                        Spacer(Modifier.height(14.dp))

                        SectionHeader(stringResource(R.string.admin_notify_section_presets))
                        GreetingPresetsCard(
                            selectedSlot = selectedGreetingSlot,
                            enabled = !sending,
                            onSelectSlot = { selectedGreetingSlot = it },
                            onRandom = {
                                val next = selectedGreetingSlot.randomExcluding(bodyState.text.toString().trim())
                                applyGreetingPreset(selectedGreetingSlot, next)
                            },
                            onBrowse = { showGreetingSheet = true },
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    SectionHeader(stringResource(R.string.admin_notify_section_content))
                    if (isAnnouncement) {
                        AdminFieldRow(
                            state = titleState,
                            label = stringResource(R.string.admin_notify_field_title),
                            icon = Icons.Outlined.Title,
                            shape = groupedItemShape(0, 3),
                            enabled = !sending,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        )
                        AdminFieldRow(
                            state = bodyState,
                            label = stringResource(R.string.admin_notify_field_body),
                            icon = Icons.Outlined.Description,
                            shape = groupedItemShape(1, 3),
                            enabled = !sending,
                            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 6),
                        )
                        AdminFieldRow(
                            state = urlState,
                            label = stringResource(R.string.admin_notify_field_url),
                            icon = Icons.Outlined.Link,
                            shape = groupedItemShape(2, 3),
                            enabled = !sending,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done,
                            ),
                        )
                    } else {
                        AdminFieldRow(
                            state = versionState,
                            label = stringResource(R.string.admin_notify_field_version),
                            icon = Icons.Outlined.SystemUpdate,
                            shape = SingleItemShape,
                            enabled = !sending,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        )
                    }

                    Spacer(Modifier.height(20.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick =
                                hapticClick {
                                    val posted =
                                        if (isAnnouncement) {
                                            val b = bodyState.text.toString().trim()
                                            if (b.isEmpty()) {
                                                snackbar.show(scope, ctx.getString(R.string.admin_notify_body_required))
                                                return@hapticClick
                                            }
                                            AppNotifier.showDevAnnouncement(
                                                ctx,
                                                titleState.text.toString(),
                                                b,
                                                urlState.text.toString(),
                                            )
                                        } else {
                                            val v = versionState.text
                                                .toString()
                                                .trim()
                                                .removePrefix(
                                                    "v",
                                                ).removePrefix("V")
                                            if (v.isEmpty()) {
                                                snackbar.show(
                                                    scope,
                                                    ctx.getString(R.string.admin_notify_version_required),
                                                )
                                                return@hapticClick
                                            }
                                            AppNotifier.showAppUpdate(ctx, v)
                                        }
                                    snackbar.show(
                                        scope,
                                        ctx.getString(
                                            if (posted) R.string.admin_notify_test_sent else R.string.admin_notify_test_blocked,
                                        ),
                                    )
                                },
                            shapes = ButtonDefaults.shapes(),
                            enabled = !sending,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.admin_notify_test_local))
                        }

                        Button(
                            onClick = hapticClick { showConfirmSend = true },
                            shapes = ButtonDefaults.shapes(),
                            enabled = canSend,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        ) {
                            if (sending) {
                                AppLoadingIndicator(Modifier.size(22.dp), color = cs.onPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.admin_notify_sending))
                            } else {
                                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.admin_notify_send_button))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLockDialog) {
        AppDialog(
            icon = Icons.Outlined.Lock,
            onDismiss = { showLockDialog = false },
            title = stringResource(R.string.admin_notify_lock_title),
            text = { Text(stringResource(R.string.admin_notify_lock_body)) },
            confirmButton = {
                DialogDestructiveButton(stringResource(R.string.admin_notify_lock_action)) {
                    showLockDialog = false
                    AdminFcmSender.lock(ctx)
                    config = AdminFcmSender.loadConfig(ctx)
                    snackbar.show(scope, ctx.getString(R.string.admin_notify_locked_ok))
                }
            },
            dismissButton = { DialogCancelButton { showLockDialog = false } },
        )
    }

    if (showGreetingSheet) {
        GreetingPresetSheet(
            selectedSlot = selectedGreetingSlot,
            currentBody = bodyState.text.toString().trim(),
            onSelectSlot = { selectedGreetingSlot = it },
            onPick = { slot, message ->
                showGreetingSheet = false
                applyGreetingPreset(slot, message)
            },
            onDismiss = { showGreetingSheet = false },
        )
    }

    if (showConfirmSend) {
        val summary =
            if (isAnnouncement) {
                val t = titleState.text
                    .toString()
                    .trim()
                    .ifEmpty { defaultTitle }
                "$t\n${bodyState.text.toString().trim()}"
            } else {
                "v${versionState.text.toString().trim().removePrefix("v").removePrefix("V")}"
            }
        AppDialog(
            icon = Icons.AutoMirrored.Outlined.Send,
            onDismiss = { showConfirmSend = false },
            title = stringResource(R.string.admin_notify_confirm_title),
            text = {
                Text(
                    stringResource(
                        R.string.admin_notify_confirm_body,
                        selectedType.topic,
                        summary,
                    ),
                )
            },
            confirmButton = {
                DialogConfirmButton(stringResource(R.string.admin_notify_send_now)) {
                    showConfirmSend = false
                    sending = true
                    scope.launch {
                        val payload =
                            AdminNotifyPayload(
                                type = selectedType,
                                title = titleState.text.toString(),
                                body = bodyState.text.toString(),
                                url = urlState.text.toString(),
                                version = versionState.text.toString(),
                            )
                        val result = AdminFcmSender.send(ctx, payload)
                        sending = false
                        result.fold(
                            onSuccess = {
                                snackbar.show(scope, ctx.getString(R.string.admin_notify_sent_ok, selectedType.topic))
                            },
                            onFailure = { err ->
                                snackbar.show(
                                    scope,
                                    err.message ?: ctx.getString(R.string.settings_unknown_error),
                                )
                            },
                        )
                    }
                }
            },
            dismissButton = { DialogCancelButton { showConfirmSend = false } },
        )
    }
}

@Composable
private fun GreetingPresetsCard(
    selectedSlot: GreetingTimeSlot,
    enabled: Boolean,
    onSelectSlot: (GreetingTimeSlot) -> Unit,
    onRandom: () -> Unit,
    onBrowse: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    SheetItemSurface(shape = SingleItemShape) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShapedIconBadge(Icons.Outlined.MusicNote, style = BadgeStyle.Selected)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = MIKU_GREETING_TITLE,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.admin_notify_preset_subtitle, selectedSlot.presets.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GreetingTimeSlot.entries.forEach { slot ->
                    val active = selectedSlot == slot
                    ExpressiveChip(
                        label = stringResource(slot.labelRes),
                        onClick = { if (enabled) onSelectSlot(slot) },
                        modifier = Modifier.weight(1f),
                        containerColor = if (active) cs.primary else cs.surfaceContainerHighest,
                        contentColor = if (active) cs.onPrimary else cs.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = hapticClick { onRandom() },
                    shapes = ButtonDefaults.shapes(),
                    enabled = enabled,
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                ) {
                    Icon(Icons.Outlined.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.admin_notify_preset_random),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FilledTonalButton(
                    onClick = hapticClick { onBrowse() },
                    shapes = ButtonDefaults.shapes(),
                    enabled = enabled,
                    modifier = Modifier.weight(1.25f).heightIn(min = 44.dp),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.admin_notify_preset_browse),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun GreetingPresetSheet(
    selectedSlot: GreetingTimeSlot,
    currentBody: String,
    onSelectSlot: (GreetingTimeSlot) -> Unit,
    onPick: (GreetingTimeSlot, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    val presets = selectedSlot.presets

    AppModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        WindowBlurEffect()
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShapedIconBadge(selectedSlot.icon, style = BadgeStyle.Selected)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = MIKU_GREETING_TITLE,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.admin_notify_preset_subtitle, presets.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GreetingTimeSlot.entries.forEach { slot ->
                    val active = selectedSlot == slot
                    ExpressiveChip(
                        label = stringResource(slot.labelRes),
                        onClick = { onSelectSlot(slot) },
                        modifier = Modifier.weight(1f),
                        containerColor = if (active) cs.primary else cs.surfaceContainerHighest,
                        contentColor = if (active) cs.onPrimary else cs.onSurfaceVariant,
                    )
                }
            }
            LazyColumn(Modifier.weight(1f, fill = false)) {
                itemsIndexed(presets, key = { idx, _ -> "${selectedSlot.name}:$idx" }) { index, message ->
                    val isCurrent = currentBody == message
                    SheetItemSurface(shape = groupedItemShape(index, presets.size)) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = hapticClick { onPick(selectedSlot, message) })
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isCurrent) cs.primary else cs.secondaryContainer,
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isCurrent) cs.onPrimary else cs.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (isCurrent) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = cs.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
                item(key = "bottom") { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
    )
}

@Composable
private fun AdminFieldRow(
    state: TextFieldState,
    label: String,
    icon: ImageVector,
    shape: Shape,
    enabled: Boolean = true,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val fieldColors =
        OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = Color.Transparent,
            focusedBorderColor = Color.Transparent,
            disabledBorderColor = Color.Transparent,
        )
    SheetItemSurface(shape = shape) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapedIconBadge(icon, contentDescription = label)
            OutlinedTextField(
                state = state,
                label = { Text(label) },
                lineLimits = lineLimits,
                enabled = enabled,
                keyboardOptions = keyboardOptions,
                modifier = Modifier.weight(1f),
                colors = fieldColors,
            )
        }
    }
}
