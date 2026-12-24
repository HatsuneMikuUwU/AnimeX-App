@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.uwu.animex.ui.tv

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.data.tv.TvComment
import com.uwu.animex.data.tv.TvState
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.UserAvatar
import com.uwu.animex.ui.common.hapticClick
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Forward
import io.github.wolfeleo2.solaricons.lineduotone.Login2
import io.github.wolfeleo2.solaricons.lineduotone.Tv
import top.yukonga.miuix.kmp.glass.glassPress

internal val GlassFill = Color(0x78000000)
internal val NobarTextShadow = Shadow(color = Color.Black.copy(alpha = 0.55f), offset = Offset(0f, 1f), blurRadius = 6f)
internal val GlassBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
internal val SleepTimerOptionsMin = listOf(0, 15, 30, 45, 60)

@Composable
internal fun NobarGlassCircleButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    tint: Color = Color.White,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = hapticClick(block = onClick),
        shape = CircleShape,
        color = GlassFill,
        border = GlassBorder,
        interactionSource = interactionSource,
        modifier = Modifier.size(38.dp).glassPress(interactionSource = interactionSource),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
internal fun NobarGlassPillButton(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = hapticClick(block = onClick),
        shape = RoundedCornerShape(50),
        color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f) else GlassFill,
        border = GlassBorder,
        interactionSource = interactionSource,
        modifier = Modifier.glassPress(interactionSource = interactionSource),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun NobarFloatingCommentPill(
    comment: TvComment,
    onOpenProfile: (userId: String, username: String, avatar: String) -> Unit,
) {
    AnimatedVisibility(
        visible = true,
        enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 3 },
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color =
                if (comment.isMine) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                } else {
                    Color(0x8A000000)
                },
            border = GlassBorder,
            modifier =
                if (!comment.userId.isNullOrBlank()) {
                    Modifier.clickable {
                        onOpenProfile(comment.userId, comment.userName, comment.userPokemon.orEmpty())
                    }
                } else {
                    Modifier
                },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                UserAvatar(
                    username = comment.userName,
                    size = 22.dp,
                    pokemon = comment.userPokemon,
                )
                Text(
                    text = "${comment.userName}: ${comment.text}",
                    style = MaterialTheme.typography.bodySmall,
                    color =
                        if (comment.isMine) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            Color.White
                        },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun NobarOverlayInputBar(
    loggedIn: Boolean,
    canComment: Boolean,
    textState: TextFieldState,
    onSend: () -> Unit,
    onNeedLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!loggedIn) {
        Surface(
            onClick = hapticClick(block = onNeedLogin),
            shape = RoundedCornerShape(50),
            color = GlassFill,
            border = GlassBorder,
            modifier = modifier.height(40.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    SolarIcons.LineDuotone.Login2.imageVector,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.nobar_login_to_chat),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        return
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = GlassFill,
            border = GlassBorder,
            modifier = Modifier.weight(1f).height(40.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (textState.text.isEmpty()) {
                    Text(
                        text =
                            if (canComment) {
                                stringResource(R.string.nobar_comment_placeholder)
                            } else {
                                stringResource(R.string.nobar_comment_disabled)
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    state = textState,
                    enabled = canComment,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    onKeyboardAction = { onSend() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        val canSubmit = canComment && textState.text.isNotBlank()
        Surface(
            onClick = hapticClick(block = onSend),
            enabled = canSubmit,
            shape = CircleShape,
            color =
                if (canSubmit) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f)
                } else {
                    GlassFill
                },
            border = GlassBorder,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    SolarIcons.LineDuotone.Forward.imageVector,
                    contentDescription = stringResource(R.string.str_send),
                    tint =
                        if (canSubmit) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            Color.White.copy(alpha = 0.45f)
                        },
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
internal fun NobarOffAirBackdrop(
    state: TvState?,
    loggedIn: Boolean,
    loading: Boolean,
    error: String?,
    isMaintenance: Boolean,
    countdownMs: Long,
    onNeedLogin: () -> Unit,
    onRetry: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color(0xFF0E1115)),
        contentAlignment = Alignment.Center,
    ) {
        val poster = state?.next?.imagePoster ?: state?.current?.imagePoster
        if (!poster.isNullOrBlank()) {
            AsyncImage(
                model = poster,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.22f,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            modifier = Modifier.padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                !loggedIn -> {
                    Icon(
                        SolarIcons.LineDuotone.Tv.imageVector,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(38.dp),
                    )
                    Text(
                        text = stringResource(R.string.nobar_login_required_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    Text(
                        text = stringResource(R.string.nobar_login_required_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                    Button(
                        onClick = hapticClick(block = onNeedLogin),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(R.string.nobar_login_action))
                    }
                }

                loading -> {
                    AppLoadingIndicator(modifier = Modifier.size(42.dp))
                    Text(
                        text = stringResource(R.string.nobar_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }

                error != null -> {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                    Button(
                        onClick = hapticClick(block = onRetry),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(R.string.str_retry))
                    }
                }

                isMaintenance -> {
                    Icon(
                        SolarIcons.LineDuotone.Tv.imageVector,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(38.dp),
                    )
                    Text(
                        text = stringResource(R.string.nobar_maintenance_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    Text(
                        text = stringResource(R.string.nobar_maintenance_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }

                else -> {
                    Icon(
                        SolarIcons.LineDuotone.Tv.imageVector,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(38.dp),
                    )
                    Text(
                        text = stringResource(R.string.nobar_off_air_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    val subtitle =
                        if (countdownMs > 0L && !state?.next?.movieTitle.isNullOrBlank()) {
                            stringResource(
                                R.string.nobar_starts_in,
                                state.next.movieTitle.orEmpty(),
                                formatTimeMs(countdownMs),
                            )
                        } else {
                            stringResource(R.string.nobar_off_air_desc)
                        }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }
            }
        }
    }
}

@Composable
internal fun NobarDisabledView(onBack: () -> Unit) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            SolarIcons.LineDuotone.Tv.imageVector,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.global_chat_disabled),
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White,
        )
        Spacer(Modifier.height(16.dp))
        FilledTonalButton(
            onClick = hapticClick(block = onBack),
            shapes = ButtonDefaults.shapes(),
        ) {
            Text(stringResource(R.string.str_back))
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun resizeModeLabel(mode: Int): String =
    when (mode) {
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> stringResource(R.string.nobar_scale_zoom)
        AspectRatioFrameLayout.RESIZE_MODE_FILL -> stringResource(R.string.nobar_scale_fill)
        else -> stringResource(R.string.str_fit)
    }

internal fun formatViewerCount(count: Int): String =
    when {
        count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000f)
        count >= 1_000 -> String.format("%.1fK", count / 1_000f)
        else -> count.toString()
    }

internal fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1_000L).coerceAtLeast(0L)
    val h = totalSec / 3_600L
    val m = (totalSec % 3_600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format("%d:%02d:%02d", h, m, s)
    } else {
        String.format("%02d:%02d", m, s)
    }
}
