@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.uwu.animex.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.local.AppIcon
import com.uwu.animex.data.local.AppIconManager
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.IconBackground
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.Widget2

private const val BG_GRID_COLUMNS = 4

@Composable
internal fun AppIconPreview(
    icon: AppIcon,
    size: Dp = 44.dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(icon.backgroundRes),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Image(
            painter = painterResource(icon.foregroundRes),
            contentDescription = icon.label,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
    }
}

@Composable
internal fun AppIconSelectionSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val appliedIcon by AppIconManager.selected.collectAsStateWithLifecycle()
    val backgrounds = IconBackground.entries
    var selectedBackground by remember { mutableStateOf(appliedIcon.background) }
    var selectedMark by remember { mutableStateOf(appliedIcon.mark) }
    var pendingIcon by remember { mutableStateOf<AppIcon?>(null) }

    LaunchedEffect(Unit) {
        val synced = AppIconManager.syncFromSystem(context)
        selectedBackground = synced.background
        selectedMark = synced.mark
    }

    val previewIcon = AppIcon.resolve(selectedBackground, selectedMark)
    val availableVariants = remember(selectedBackground) { AppIcon.forBackground(selectedBackground) }

    LaunchedEffect(selectedBackground) {
        if (availableVariants.none { it.mark == selectedMark }) {
            selectedMark = previewIcon.mark
        }
    }

    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )

    AppModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        val cs = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // 1. Live layered icon preview card (no title/summary above bottom sheet)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = groupedItemShape(0, 3),
                color = cs.surfaceContainer,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(108.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .border(
                                width = 1.5.dp,
                                color = cs.outlineVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(26.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Crossfade(
                            targetState = previewIcon.backgroundRes,
                            animationSpec = tween(260),
                            label = "icon_bg_crossfade",
                        ) { bgRes ->
                            Image(
                                painter = painterResource(bgRes),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                        }
                        AnimatedContent(
                            targetState = previewIcon.foregroundRes,
                            transitionSpec = {
                                (
                                    fadeIn(tween(220)) +
                                        scaleIn(
                                            initialScale = 0.86f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow,
                                            ),
                                        )
                                ) togetherWith (fadeOut(tween(140)) + scaleOut(targetScale = 0.92f))
                            },
                            label = "icon_fg_anim",
                        ) { fgRes ->
                            Image(
                                painter = painterResource(fgRes),
                                contentDescription = previewIcon.label,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    AnimatedContent(
                        targetState = previewIcon.label,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "icon_label_anim",
                    ) { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // 2. Static 2x4 grid of all 8 backgrounds (no horizontal scrolling)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = groupedItemShape(1, 3),
                color = cs.surfaceContainer,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.str_icon_background_label),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurfaceVariant,
                    )

                    backgrounds.chunked(BG_GRID_COLUMNS).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowItems.forEach { bg ->
                                val isSelected = bg == selectedBackground
                                val scale by animateFloatAsState(
                                    targetValue = if (isSelected) 1f else 0.94f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium,
                                    ),
                                    label = "swatch_scale_${bg.name}",
                                )

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                        }
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isSelected) {
                                                cs.primaryContainer.copy(alpha = 0.55f)
                                            } else {
                                                cs.surfaceContainerHigh.copy(alpha = 0.5f)
                                            },
                                        )
                                        .clickable(
                                            role = Role.Button,
                                            onClick = hapticClick { selectedBackground = bg },
                                        )
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .border(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color =
                                                    if (isSelected) {
                                                        cs.primary
                                                    } else {
                                                        cs.outlineVariant.copy(alpha = 0.45f)
                                                    },
                                                shape = CircleShape,
                                            )
                                            .padding(3.dp)
                                            .clip(CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Image(
                                            painter = painterResource(bg.backgroundRes),
                                            contentDescription = bg.label,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop,
                                        )
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        text = bg.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) cs.onPrimaryContainer else cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                            repeat(BG_GRID_COLUMNS - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 3. Logo mark selector card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = groupedItemShape(2, 3),
                color = cs.surfaceContainer,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.str_icon_mark_label),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        availableVariants.forEach { variant ->
                            val isSelectedMark = variant == previewIcon
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSelectedMark) {
                                            cs.primaryContainer
                                        } else {
                                            cs.surfaceContainerHigh
                                        },
                                    )
                                    .clickable(
                                        role = Role.Button,
                                        onClick = hapticClick { selectedMark = variant.mark },
                                    )
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                AppIconPreview(
                                    icon = variant,
                                    size = 26.dp,
                                    cornerRadius = 7.dp,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = variant.mark.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelectedMark) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelectedMark) cs.onPrimaryContainer else cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            val isAlreadyApplied = previewIcon == appliedIcon
            Button(
                onClick = hapticClick {
                    if (isAlreadyApplied) {
                        onDismiss()
                    } else {
                        pendingIcon = previewIcon
                    }
                },
                enabled = !isAlreadyApplied,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Icon(
                    imageVector =
                        if (isAlreadyApplied) {
                            SolarIcons.LineDuotone.CheckCircle.imageVector
                        } else {
                            SolarIcons.LineDuotone.Widget2.imageVector
                        },
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(
                    text =
                        stringResource(
                            if (isAlreadyApplied) {
                                R.string.str_icon_applied
                            } else {
                                R.string.str_icon_apply
                            },
                        ),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
            }
        }
    }

    pendingIcon?.let { targetIcon ->
        AppDialog(
            icon = SolarIcons.LineDuotone.Widget2.imageVector,
            title = AppStrings.get(R.string.str_app_icon_change_title),
            onDismiss = { pendingIcon = null },
            confirmButton = {
                DialogConfirmButton(AppStrings.get(R.string.str_app_icon_change_confirm)) {
                    pendingIcon = null
                    onDismiss()
                    AppIconManager.setIcon(context, targetIcon)
                }
            },
            dismissButton = {
                DialogCancelButton(
                    label = AppStrings.get(R.string.str_cancel),
                    onClick = { pendingIcon = null },
                )
            },
            text = {
                Text(
                    text = AppStrings.get(R.string.fmt_app_icon_change_desc, targetIcon.label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
    }
}
