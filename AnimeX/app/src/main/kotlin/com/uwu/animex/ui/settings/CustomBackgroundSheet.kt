@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.settings

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.ui.background.AmbientGlowBackground
import com.uwu.animex.ui.background.BackgroundType
import com.uwu.animex.ui.background.BlurImageProcessor
import com.uwu.animex.ui.background.CUSTOM_BG_BLUR_DEFAULT
import com.uwu.animex.ui.background.CUSTOM_BG_BLUR_MAX
import com.uwu.animex.ui.background.CUSTOM_BG_BLUR_MIN
import com.uwu.animex.ui.background.CUSTOM_BG_BRIGHTNESS_DEFAULT
import com.uwu.animex.ui.background.CUSTOM_BG_BRIGHTNESS_MAX
import com.uwu.animex.ui.background.CUSTOM_BG_BRIGHTNESS_MIN
import com.uwu.animex.ui.background.CUSTOM_BG_CONTRAST_DEFAULT
import com.uwu.animex.ui.background.CUSTOM_BG_CONTRAST_MAX
import com.uwu.animex.ui.background.CUSTOM_BG_CONTRAST_MIN
import com.uwu.animex.ui.background.CustomBlurStyle
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.ShapedIconBadge
import com.uwu.animex.ui.common.SheetItemSurface
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.util.WindowBlurEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@Composable
internal fun CustomBackgroundSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val settings by Appearance.settings.collectAsStateWithLifecycle()

    var sourceFile by remember {
        mutableStateOf(settings.customBgSourcePath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() })
    }
    var sourcePreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var renderedPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var blurStyle by remember { mutableStateOf(settings.customBgBlurStyle) }
    var blurRadius by remember { mutableFloatStateOf(settings.customBgBlurRadius) }
    var brightness by remember { mutableFloatStateOf(settings.customBgBrightness) }
    var contrast by remember { mutableFloatStateOf(settings.customBgContrast) }
    var retainColor by remember { mutableStateOf(settings.customBgRetainColor) }
    var loadingImage by remember { mutableStateOf(false) }
    var baking by remember { mutableStateOf(false) }

    val blurSliderState =
        rememberSliderState(
            value = ((blurRadius - CUSTOM_BG_BLUR_MIN) / (CUSTOM_BG_BLUR_MAX - CUSTOM_BG_BLUR_MIN)).coerceIn(0f, 1f),
        )
    val brightnessSliderState =
        rememberSliderState(
            value =
                ((brightness - CUSTOM_BG_BRIGHTNESS_MIN) / (CUSTOM_BG_BRIGHTNESS_MAX - CUSTOM_BG_BRIGHTNESS_MIN))
                    .coerceIn(0f, 1f),
        )
    val contrastSliderState =
        rememberSliderState(
            value =
                ((contrast - CUSTOM_BG_CONTRAST_MIN) / (CUSTOM_BG_CONTRAST_MAX - CUSTOM_BG_CONTRAST_MIN))
                    .coerceIn(0f, 1f),
        )

    LaunchedEffect(sourceFile) {
        val file = sourceFile
        if (file == null || !file.exists()) {
            sourcePreviewBitmap = null
            renderedPreviewBitmap = null
            return@LaunchedEffect
        }
        loadingImage = true
        sourcePreviewBitmap = BlurImageProcessor.loadDownscaledSource(file, maxDimension = 260)
        loadingImage = false
    }

    LaunchedEffect(sourcePreviewBitmap, blurStyle, blurRadius, brightness, contrast) {
        val src = sourcePreviewBitmap ?: return@LaunchedEffect
        delay(24)
        val preview =
            withContext(Dispatchers.Default) {
                BlurImageProcessor.generatePreviewBitmap(
                    source = src,
                    style = blurStyle,
                    blurRadius = blurRadius,
                    brightness = brightness,
                    contrast = contrast,
                    seed = sourceFile?.lastModified()?.toInt() ?: 0,
                )
            }
        renderedPreviewBitmap = preview
    }

    DisposableEffect(Unit) {
        onDispose {
            sourcePreviewBitmap = null
            renderedPreviewBitmap = null
        }
    }

    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            loadingImage = true
            scope.launch {
                val copied = BlurImageProcessor.copySourceFromUri(context, uri)
                if (copied == null) {
                    loadingImage = false
                    Toast
                        .makeText(
                            context,
                            AppStrings.get(R.string.str_failed_to_read_image_2),
                            Toast.LENGTH_SHORT,
                        ).show()
                } else {
                    sourceFile = copied
                }
            }
        }

    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )

    AppModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = { if (!baking) onDismiss() },
        sheetState = sheetState,
    ) {
        WindowBlurEffect()
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    AppStrings.get(R.string.str_custom_blur_bg_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                )
                OutlinedButton(
                    onClick = {
                        blurStyle = CustomBlurStyle.GAUSSIAN
                        blurRadius = CUSTOM_BG_BLUR_DEFAULT
                        brightness = CUSTOM_BG_BRIGHTNESS_DEFAULT
                        contrast = CUSTOM_BG_CONTRAST_DEFAULT
                        retainColor = false
                        blurSliderState.value =
                            (CUSTOM_BG_BLUR_DEFAULT - CUSTOM_BG_BLUR_MIN) / (CUSTOM_BG_BLUR_MAX - CUSTOM_BG_BLUR_MIN)
                        brightnessSliderState.value =
                            (CUSTOM_BG_BRIGHTNESS_DEFAULT - CUSTOM_BG_BRIGHTNESS_MIN) /
                                (CUSTOM_BG_BRIGHTNESS_MAX - CUSTOM_BG_BRIGHTNESS_MIN)
                        contrastSliderState.value =
                            (CUSTOM_BG_CONTRAST_DEFAULT - CUSTOM_BG_CONTRAST_MIN) /
                                (CUSTOM_BG_CONTRAST_MAX - CUSTOM_BG_CONTRAST_MIN)
                    },
                    enabled = !baking,
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(AppStrings.get(R.string.str_reset))
                }
            }

            // Live preview card
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(cs.surfaceContainerHigh)
                        .border(1.dp, cs.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                        .clickable(enabled = !baking) {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                contentAlignment = Alignment.Center,
            ) {
                val preview = renderedPreviewBitmap
                if (preview != null) {
                    Image(
                        bitmap = preview.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter =
                            if (retainColor) {
                                null
                            } else {
                                ColorFilter.tint(cs.primary.copy(alpha = 0.6f), BlendMode.Color)
                            },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    AmbientGlowBackground(enableParallax = false)
                }

                // Sample UI overlay so the user can check readability
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier =
                            Modifier
                                .clip(CircleShape)
                                .background(cs.surface.copy(alpha = 0.45f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Outlined.BlurOn,
                            contentDescription = null,
                            tint = cs.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            if (preview != null) blurStyle.label else AppStrings.get(R.string.str_custom_blur_tap_pick),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurface,
                        )
                    }
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.CenterHorizontally)
                                .clip(CircleShape)
                                .background(cs.surfaceContainer.copy(alpha = 0.65f))
                                .padding(horizontal = 24.dp, vertical = 8.dp),
                    ) {
                        Text(
                            "AnimeX",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                        )
                    }
                }

                if (loadingImage || baking) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .background(cs.scrim.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            // Pick image action row
            SheetItemSurface(
                shape = groupedItemShape(0, 1),
                onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                enabled = !baking && !loadingImage,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ShapedIconBadge(Icons.Outlined.Image)
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(
                            if (sourceFile != null) {
                                AppStrings.get(R.string.str_custom_blur_change_image)
                            } else {
                                AppStrings.get(R.string.str_custom_blur_pick_image)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.onSurface,
                        )
                        Text(
                            AppStrings.get(R.string.str_custom_blur_pick_image_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            }

            // Blur style selector
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CustomBlurStyle.entries.forEach { style ->
                    FilterChip(
                        selected = blurStyle == style,
                        onClick = { blurStyle = style },
                        enabled = !baking,
                        label = { Text(style.label) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Sliders container
            SheetItemSurface(shape = groupedItemShape(0, 2)) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SliderHeader(
                        label = AppStrings.get(R.string.str_custom_blur_radius),
                        valueText = "${blurRadius.roundToInt()} px",
                    )
                    Slider(
                        state = blurSliderState,
                        enabled = !baking,
                        onValueChange = { frac ->
                            blurSliderState.value = frac
                            blurRadius = CUSTOM_BG_BLUR_MIN + frac * (CUSTOM_BG_BLUR_MAX - CUSTOM_BG_BLUR_MIN)
                        },
                    )

                    SliderHeader(
                        label = AppStrings.get(R.string.str_brightness),
                        valueText = "${(brightness * 100f).roundToInt()}%",
                    )
                    Slider(
                        state = brightnessSliderState,
                        enabled = !baking,
                        onValueChange = { frac ->
                            brightnessSliderState.value = frac
                            brightness =
                                CUSTOM_BG_BRIGHTNESS_MIN +
                                    frac * (CUSTOM_BG_BRIGHTNESS_MAX - CUSTOM_BG_BRIGHTNESS_MIN)
                        },
                    )

                    SliderHeader(
                        label = AppStrings.get(R.string.str_contrast),
                        valueText = "${(contrast * 100f).roundToInt()}%",
                    )
                    Slider(
                        state = contrastSliderState,
                        enabled = !baking,
                        onValueChange = { frac ->
                            contrastSliderState.value = frac
                            contrast =
                                CUSTOM_BG_CONTRAST_MIN +
                                    frac * (CUSTOM_BG_CONTRAST_MAX - CUSTOM_BG_CONTRAST_MIN)
                        },
                    )
                }
            }

            // Retain original color toggle
            SheetItemSurface(
                shape = groupedItemShape(1, 2),
                onClick = { if (!baking) retainColor = !retainColor },
                enabled = !baking,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ShapedIconBadge(Icons.Outlined.Palette)
                    Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                        Text(
                            AppStrings.get(R.string.str_custom_blur_retain_color),
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.onSurface,
                        )
                        Text(
                            AppStrings.get(R.string.str_custom_blur_retain_color_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = retainColor,
                        onCheckedChange = { retainColor = it },
                        enabled = !baking,
                    )
                }
            }

            // Apply button
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !baking,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(AppStrings.get(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val file = sourceFile ?: return@Button
                        baking = true
                        scope.launch {
                            val baked =
                                BlurImageProcessor.bakeToFile(
                                    context = context,
                                    sourceFile = file,
                                    style = blurStyle,
                                    blurRadius = blurRadius,
                                    brightness = brightness,
                                    contrast = contrast,
                                )
                            baking = false
                            if (baked == null) {
                                Toast
                                    .makeText(
                                        context,
                                        AppStrings.get(R.string.str_failed_to_read_image_2),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                            } else {
                                Appearance.setCustomBackground(
                                    bakedPath = baked.absolutePath,
                                    sourcePath = file.absolutePath,
                                    blurStyle = blurStyle,
                                    blurRadius = blurRadius,
                                    brightness = brightness,
                                    contrast = contrast,
                                    retainColor = retainColor,
                                )
                                Appearance.setBackgroundType(BackgroundType.CUSTOM_BLUR)
                                onDismiss()
                            }
                        }
                    },
                    enabled = !baking && !loadingImage && sourceFile != null,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        if (baking) {
                            AppStrings.get(R.string.str_custom_blur_applying)
                        } else {
                            AppStrings.get(R.string.str_apply)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SliderHeader(
    label: String,
    valueText: String,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            valueText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
