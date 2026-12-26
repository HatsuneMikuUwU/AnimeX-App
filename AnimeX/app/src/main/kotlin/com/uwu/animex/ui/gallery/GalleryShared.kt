@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.uwu.animex.R
import com.uwu.animex.data.api.AniZipImage
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.model.MovieArtwork
import com.uwu.animex.data.model.MovieArtworkMine
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.UploaderAvatar
import com.uwu.animex.ui.common.hapticClick
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.ClockCircle
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.Download
import io.github.wolfeleo2.solaricons.lineduotone.Earth
import io.github.wolfeleo2.solaricons.lineduotone.Flag
import io.github.wolfeleo2.solaricons.lineduotone.ForbiddenCircle
import io.github.wolfeleo2.solaricons.lineduotone.Like
import io.github.wolfeleo2.solaricons.lineduotone.RefreshSquare
import io.github.wolfeleo2.solaricons.lineduotone.RestartCircle
import io.github.wolfeleo2.solaricons.lineduotone.Share
import io.github.wolfeleo2.solaricons.lineduotone.Star
import io.github.wolfeleo2.solaricons.lineduotone.TrashBinMinimalistic
import top.yukonga.miuix.kmp.squircle.squircleClip
import io.github.wolfeleo2.solaricons.boldduotone.Like as LikeBold

internal enum class GallerySort(
    val apiValue: String,
    val labelRes: Int,
    val icon: ImageVector,
) {
    Top("top", R.string.gallery_sort_top, SolarIcons.LineDuotone.Star.imageVector),
    Newest("new", R.string.gallery_sort_new, SolarIcons.LineDuotone.RefreshSquare.imageVector),
}

internal fun MovieArtwork.withToggledVote(target: String): Pair<MovieArtwork, String> {
    val current = action?.trim()?.uppercase().orEmpty()
    val nextAction = if (current == target) "-" else target
    val delta =
        when {
            current == "Y" && nextAction == "-" -> -1
            current == "N" && nextAction == "-" -> +1
            current == "Y" && nextAction == "N" -> -2
            current == "N" && nextAction == "Y" -> +2
            nextAction == "Y" -> +1
            nextAction == "N" -> -1
            else -> 0
        }
    val nextPoint = (pointValue + delta).toString()
    return copy(action = nextAction, point = nextPoint) to nextAction
}

internal fun MovieArtwork.isOwnedByCurrentUser(): Boolean {
    if (isExternal) return false
    val uid = UserSession.userId()?.trim()
    if (uid.isNullOrEmpty()) return false
    return id_user?.trim() == uid
}

internal fun sameArtworkUrl(
    a: String?,
    b: String?,
): Boolean {
    if (a.isNullOrBlank() || b.isNullOrBlank()) return false
    val ra = (Api.absUrl(a) ?: a).trim()
    val rb = (Api.absUrl(b) ?: b).trim()
    return ra.equals(rb, ignoreCase = true)
}

internal fun List<AniZipImage>.toAniZipArtworks(kind: String): List<MovieArtwork> =
    mapIndexed { index, img ->
        MovieArtwork(
            id = "anizip_${kind}_$index",
            image = img.url,
            username = "AniZip",
            source = "anizip",
            cover_type = img.coverType,
        )
    }

internal fun List<String>.toTenraiArtworks(): List<MovieArtwork> =
    mapIndexed { index, url ->
        MovieArtwork(
            id = "tenrai_poster_$index",
            image = url,
            username = "Tenrai",
            source = "tenrai",
        )
    }

@Composable
internal fun MovieArtwork.externalSourceLabel(): String =
    when {
        isTenrai -> stringResource(R.string.gallery_source_tenrai)
        isAniZip -> stringResource(R.string.gallery_source_anizip)
        else -> username?.takeIf { it.isNotBlank() } ?: stringResource(R.string.gallery_unknown_user)
    }

@Composable
internal fun GalleryMineCard(
    mine: MovieArtworkMine,
    isPortrait: Boolean,
    onView: (String) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val status = mine.status
        ?.trim()
        ?.uppercase()
        .orEmpty()
    val (statusLabel, badgeBg, badgeFg) =
        when (status) {
            "ACTIVE" -> Triple(
                stringResource(R.string.gallery_status_active),
                cs.primaryContainer,
                cs.onPrimaryContainer,
            )
            "WAITING" -> Triple(
                stringResource(R.string.gallery_status_waiting),
                cs.tertiaryContainer,
                cs.onTertiaryContainer,
            )
            "REJECTED" -> Triple(
                stringResource(R.string.gallery_status_rejected),
                cs.errorContainer,
                cs.onErrorContainer,
            )
            "BANNED" -> Triple(stringResource(R.string.gallery_status_banned), cs.errorContainer, cs.onErrorContainer)
            else -> Triple(
                status.ifBlank {
                    stringResource(R.string.gallery_status_waiting)
                },
                cs.secondaryContainer,
                cs.onSecondaryContainer,
            )
        }
    val statusIcon =
        when (status) {
            "ACTIVE" -> SolarIcons.LineDuotone.CheckCircle.imageVector
            "REJECTED" -> SolarIcons.LineDuotone.CloseCircle.imageVector
            "BANNED" -> SolarIcons.LineDuotone.ForbiddenCircle.imageVector
            else -> SolarIcons.LineDuotone.ClockCircle.imageVector
        }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cs.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val thumbModifier =
                if (isPortrait) {
                    Modifier.size(52.dp, 76.dp)
                } else {
                    Modifier.size(92.dp, 52.dp)
                }
            Poster(
                url = mine.image,
                modifier =
                    thumbModifier
                        .squircleClip(12.dp)
                        .clickable(
                            enabled = !mine.image.isNullOrBlank(),
                            onClick = hapticClick { mine.image?.let(onView) },
                        ),
                radius = 12.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.gallery_my_submission),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        shape = CircleShape,
                        color = badgeBg,
                        contentColor = badgeFg,
                        modifier = Modifier.size(22.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = statusLabel,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
                val note = mine.note?.trim().orEmpty()
                if (note.isNotEmpty()) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val mineId = mine.id?.takeIf { it.isNotBlank() }
            if (mineId != null && onDelete != null) {
                IconButton(
                    onClick = hapticClick { onDelete(mineId) },
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        SolarIcons.LineDuotone.TrashBinMinimalistic.imageVector,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = cs.error,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ArtworkBadgesOverlay(
    item: MovieArtwork,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isActive) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        SolarIcons.LineDuotone.CheckCircle.imageVector,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = stringResource(R.string.gallery_active_badge),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        if (item.isAdminChoice) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        SolarIcons.LineDuotone.Star.imageVector,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = stringResource(R.string.gallery_admin_choice),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ArtworkViewerDialog(
    imageUrl: String,
    artwork: MovieArtwork?,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onVote: ((String) -> Unit)? = null,
    onReport: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    isApplied: Boolean = false,
    applyLabel: String? = null,
    onApply: (() -> Unit)? = null,
    onReset: (() -> Unit)? = null,
    onOpenProfile: ((userId: String, username: String?, avatar: String?) -> Unit)? = null,
) {
    val ctx = LocalPlatformContext.current
    val resolved = remember(imageUrl, Api.activeDomain) { Api.absUrl(imageUrl) ?: imageUrl }
    var scale by remember(imageUrl) { mutableFloatStateOf(1f) }
    var offset by remember(imageUrl) { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black),
        ) {
            AsyncImage(
                model =
                    ImageRequest
                        .Builder(ctx)
                        .data(resolved)
                        .crossfade(AppMotion.IMAGE_CROSSFADE_MS)
                        .build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .pointerInput(imageUrl) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = nextScale
                                offset =
                                    if (nextScale > 1f) {
                                        Offset(offset.x + pan.x, offset.y + pan.y)
                                    } else {
                                        Offset.Zero
                                    }
                            }
                        }.graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
            )

            // Top overlay bar
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                            ),
                        ).statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(
                    onClick = hapticClick(block = onDismiss),
                    shapes = IconButtonDefaults.shapes(),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.5f),
                            contentColor = Color.White,
                        ),
                ) {
                    Icon(
                        SolarIcons.LineDuotone.CloseCircle.imageVector,
                        contentDescription = stringResource(R.string.str_close),
                    )
                }
                Spacer(Modifier.weight(1f))
                if (artwork != null) {
                    ArtworkBadgesOverlay(item = artwork, isActive = isApplied)
                } else if (isApplied) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                SolarIcons.LineDuotone.CheckCircle.imageVector,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(R.string.gallery_active_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // Bottom overlay controls
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
                            ),
                        ).navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (artwork != null && !artwork.isExternal) {
                    val uploaderId = artwork.id_user?.takeIf { it.isNotBlank() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .then(
                                    if (uploaderId != null && onOpenProfile != null) {
                                        Modifier.clickable(
                                            onClick =
                                                hapticClick {
                                                    onDismiss()
                                                    onOpenProfile(uploaderId, artwork.username, artwork.pokemon)
                                                },
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                    ) {
                        UploaderAvatar(
                            url = artwork.pokemon,
                            modifier = Modifier.size(30.dp),
                        )
                        Text(
                            text =
                                artwork.username?.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.gallery_unknown_user),
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (artwork != null && artwork.isExternal) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    SolarIcons.LineDuotone.Earth.imageVector,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                text = artwork.externalSourceLabel(),
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else if (artwork != null && onVote != null) {
                        Surface(
                            shape = CircleShape,
                            color =
                                if (artwork.isLiked) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    Color.White.copy(alpha = 0.14f)
                                },
                            contentColor =
                                if (artwork.isLiked) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    Color.White
                                },
                            modifier =
                                Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = hapticClick { onVote("Y") }),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    if (artwork.isLiked) SolarIcons.BoldDuotone.LikeBold.imageVector else SolarIcons.LineDuotone.Like.imageVector,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = artwork.pointValue.toString(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    if (onDelete != null) {
                        FilledTonalIconButton(
                            onClick = hapticClick(block = onDelete),
                            shapes = IconButtonDefaults.shapes(),
                            colors =
                                IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.14f),
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                        ) {
                            Icon(
                                SolarIcons.LineDuotone.TrashBinMinimalistic.imageVector,
                                contentDescription = stringResource(R.string.action_delete),
                            )
                        }
                    } else if (onReport != null) {
                        FilledTonalIconButton(
                            onClick = hapticClick(block = onReport),
                            shapes = IconButtonDefaults.shapes(),
                            colors =
                                IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.14f),
                                    contentColor = Color.White,
                                ),
                        ) {
                            Icon(
                                SolarIcons.LineDuotone.Flag.imageVector,
                                contentDescription = stringResource(R.string.str_report),
                            )
                        }
                    }

                    FilledTonalIconButton(
                        onClick = hapticClick(block = onShare),
                        shapes = IconButtonDefaults.shapes(),
                        colors =
                            IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = Color.White.copy(alpha = 0.14f),
                                contentColor = Color.White,
                            ),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.Share.imageVector,
                            contentDescription = stringResource(R.string.str_share),
                        )
                    }

                    FilledTonalIconButton(
                        onClick = hapticClick { if (!saving) onSave() },
                        shapes = IconButtonDefaults.shapes(),
                        colors =
                            IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                    ) {
                        if (saving) {
                            AppLoadingIndicator(
                                Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        } else {
                            Icon(
                                SolarIcons.LineDuotone.Download.imageVector,
                                contentDescription = null,
                            )
                        }
                    }
                }

                if (isApplied && onReset != null) {
                    FilledTonalButton(
                        onClick = hapticClick(block = onReset),
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.RestartCircle.imageVector,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_home_reset_default))
                    }
                } else if (!isApplied && onApply != null && !applyLabel.isNullOrBlank()) {
                    Button(
                        onClick = hapticClick(block = onApply),
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.CheckCircle.imageVector,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(applyLabel)
                    }
                }
            }
        }
    }
}
