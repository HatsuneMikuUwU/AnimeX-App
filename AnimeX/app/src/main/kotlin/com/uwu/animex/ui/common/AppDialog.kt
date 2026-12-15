@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.ui.theme.GlassStyle
import com.uwu.animex.ui.theme.UiScaled
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.resolveGlassStyle
import kotlinx.coroutines.launch

private val FloatingDialogRadius = 32.dp

private val FullscreenDialogPositionProvider =
    object : PopupPositionProvider {
        override fun calculatePosition(
            anchorBounds: IntRect,
            windowSize: IntSize,
            layoutDirection: LayoutDirection,
            popupContentSize: IntSize,
        ): IntOffset = IntOffset.Zero
    }

@Composable
internal fun FloatingDialogContainer(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier.widthIn(max = 560.dp),
    contentPadding: PaddingValues = PaddingValues(24.dp),
    content: @Composable BoxScope.(glassActive: Boolean) -> Unit,
) {
    RegisterDialogOverlay()
    val backdrop = LocalDialogBackdrop.current ?: LocalSheetBackdrop.current
    val cs = LocalSheetBaseColorScheme.current ?: MaterialTheme.colorScheme
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val glassStyle = resolveGlassStyle(backdrop, appearance.barEffect)
    val glassActive = glassStyle != GlassStyle.Flat
    val isDark = cs.background.luminance() < 0.5f
    val dialogShape = remember { RoundedCornerShape(FloatingDialogRadius) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    var dismissing by remember { mutableStateOf(false) }
    val scaleAnim = remember { Animatable(0.86f) }
    val alphaAnim = remember { Animatable(0f) }

    LaunchedEffect(dismissing) {
        if (!dismissing) {
            launch {
                alphaAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(180, easing = AppMotion.EaseOutQuint),
                )
            }
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec =
                    spring(
                        dampingRatio = 0.78f,
                        stiffness = 480f,
                    ),
            )
        } else {
            launch {
                scaleAnim.animateTo(
                    targetValue = 0.90f,
                    animationSpec = tween(150, easing = AppMotion.EaseOutQuint),
                )
            }
            alphaAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(140, easing = AppMotion.EaseOutQuint),
            )
            latestOnDismiss()
        }
    }

    Popup(
        popupPositionProvider = FullscreenDialogPositionProvider,
        onDismissRequest = { dismissing = true },
        properties =
            PopupProperties(
                focusable = true,
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
                clippingEnabled = false,
            ),
    ) {
        val alpha = alphaAnim.value
        val scale = scaleAnim.value
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (if (isDark) 0.50f else 0.34f) * alpha))
                    .pointerInput(Unit) {
                        detectTapGestures { dismissing = true }
                    }
                    .systemBarsPadding()
                    .imePadding()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                        }
                        .dropShadow(
                            shape = dialogShape,
                            shadow =
                                Shadow(
                                    radius = 22.dp,
                                    color = Color.Black,
                                    alpha = if (isDark) 0.34f else 0.16f,
                                ),
                        )
                        .barGlass(
                            style = glassStyle,
                            backdrop = backdrop,
                            shape = dialogShape,
                            container = cs.surfaceContainerHigh,
                            strokeCornerRadius = FloatingDialogRadius,
                        )
                        .clip(dialogShape)
                        .pointerInput(Unit) { detectTapGestures { } }
                        .padding(contentPadding),
            ) {
                content(glassActive)
            }
        }
    }
}

@Composable
fun AppDialog(
    icon: ImageVector,
    title: String,
    onDismiss: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier.widthIn(max = 560.dp),
    dismissButton: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    val cs = LocalSheetBaseColorScheme.current ?: MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f

    FloatingDialogContainer(
        onDismiss = onDismiss,
        modifier = modifier,
        contentPadding = PaddingValues(24.dp),
    ) { glassActive ->
        val dialogColorScheme = rememberAppGlassColorScheme(cs, glassActive, isDark)
        MaterialTheme(colorScheme = dialogColorScheme) {
            CompositionLocalProvider(
                LocalSheetBaseColorScheme provides cs,
                LocalContentColor provides cs.onSurface,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    UiScaled {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = cs.secondary,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    UiScaled {
                        Text(
                            title,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.headlineSmall,
                            color = cs.onSurface,
                        )
                    }
                    if (text != null) {
                        Spacer(Modifier.height(16.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            CompositionLocalProvider(
                                LocalContentColor provides cs.onSurfaceVariant,
                            ) {
                                ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                                    UiScaled { text() }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (dismissButton != null) {
                            UiScaled { dismissButton() }
                        }
                        UiScaled { confirmButton() }
                    }
                }
            }
        }
    }
}

@Composable
fun DialogOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .hapticClick(onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 16.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun DialogCheckRow(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .hapticClick(hapticType = toggleHaptic(checked), onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(if (checked) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, modifier = Modifier.padding(start = 16.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun DialogCancelButton(
    label: String = stringResource(R.string.action_cancel),
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = hapticClick(block = onClick),
        shapes = ButtonDefaults.shapes(),
        colors =
            ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
    ) {
        Text(label)
    }
}

@Composable
fun DialogConfirmButton(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = hapticClick(block = onClick),
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
        colors =
            ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
    ) {
        Text(label)
    }
}

@Composable
fun DialogDestructiveButton(
    label: String,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = hapticClick(block = onClick),
        shapes = ButtonDefaults.shapes(),
        colors =
            ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
    ) {
        Text(label)
    }
}
