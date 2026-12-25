@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.uwu.animex.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.local.AppFontFamily
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.BadgeStyle
import com.uwu.animex.ui.common.ShapedIconBadge
import com.uwu.animex.ui.common.SheetItemSurface
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.CustomFontManager
import com.uwu.animex.ui.theme.ExpressiveBodyFontFamily
import com.uwu.animex.ui.theme.ExpressiveDisplayFontFamily
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.CloudUpload
import io.github.wolfeleo2.solaricons.lineduotone.DocumentText
import io.github.wolfeleo2.solaricons.lineduotone.Smartphone2
import io.github.wolfeleo2.solaricons.lineduotone.StarsMinimalistic
import io.github.wolfeleo2.solaricons.lineduotone.TextFormat
import io.github.wolfeleo2.solaricons.lineduotone.TextHeading
import io.github.wolfeleo2.solaricons.lineduotone.TrashBinTrash
import kotlinx.coroutines.launch

@Composable
internal fun FontSelectionSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val settings by Appearance.settings.collectAsStateWithLifecycle()
    var importing by remember { mutableStateOf(false) }

    val customLoadedFamily =
        remember(settings.customFontFile) {
            CustomFontManager.loadComposeFontFamily(context, settings.customFontFile)
        }
    val hasCustomFont = settings.customFontFile.isNotBlank() && customLoadedFamily != null

    val fontPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            importing = true
            scope.launch {
                val result = CustomFontManager.importFromUri(context, uri)
                importing = false
                result
                    .onSuccess { imported ->
                        Appearance.setCustomFont(
                            fileName = imported.fileName,
                            displayName = imported.displayName,
                        )
                        Toast
                            .makeText(
                                context,
                                AppStrings.get(R.string.fmt_font_import_success, imported.displayName),
                                Toast.LENGTH_SHORT,
                            ).show()
                    }.onFailure {
                        Toast
                            .makeText(
                                context,
                                AppStrings.get(R.string.str_font_import_failed),
                                Toast.LENGTH_LONG,
                            ).show()
                    }
            }
        }

    val launchPicker = {
        fontPicker.launch(
            arrayOf(
                "font/ttf",
                "font/otf",
                "application/x-font-ttf",
                "application/x-font-otf",
                "application/font-sfnt",
                "application/octet-stream",
                "*/*",
            ),
        )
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
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            val options = AppFontFamily.entries
            options.forEachIndexed { index, option ->
                val isSelected = settings.appFontFamily == option
                val previewFamily =
                    when (option) {
                        AppFontFamily.GOOGLE_SANS_FLEX -> ExpressiveDisplayFontFamily
                        AppFontFamily.SYSTEM -> FontFamily.Default
                        AppFontFamily.SANS_SERIF -> FontFamily.SansSerif
                        AppFontFamily.SERIF -> FontFamily.Serif
                        AppFontFamily.MONOSPACE -> FontFamily.Monospace
                        AppFontFamily.CUSTOM -> customLoadedFamily ?: ExpressiveBodyFontFamily
                    }
                val optionSubtitle =
                    when (option) {
                        AppFontFamily.GOOGLE_SANS_FLEX -> AppStrings.get(R.string.str_font_google_sans_flex_desc)
                        AppFontFamily.SYSTEM -> AppStrings.get(R.string.str_font_system_desc)
                        AppFontFamily.SANS_SERIF -> AppStrings.get(R.string.str_font_sans_serif_desc)
                        AppFontFamily.SERIF -> AppStrings.get(R.string.str_font_serif_desc)
                        AppFontFamily.MONOSPACE -> AppStrings.get(R.string.str_font_monospace_desc)
                        AppFontFamily.CUSTOM ->
                            if (hasCustomFont) {
                                settings.customFontName.ifBlank { AppStrings.get(R.string.str_font_custom) }
                            } else {
                                AppStrings.get(R.string.str_font_custom_empty_desc)
                            }
                    }

                FontOptionRow(
                    index = index,
                    count = options.size,
                    icon = option.icon(),
                    title = option.label,
                    subtitle = optionSubtitle,
                    previewFontFamily = previewFamily,
                    selected = isSelected,
                    onClick = {
                        if (option == AppFontFamily.CUSTOM && !hasCustomFont) {
                            launchPicker()
                        } else {
                            Appearance.setAppFontFamily(option)
                        }
                    },
                    trailing =
                        if (option == AppFontFamily.CUSTOM && hasCustomFont) {
                            {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            SolarIcons.LineDuotone.CheckCircle.imageVector,
                                            contentDescription = null,
                                            tint = cs.onPrimaryContainer,
                                        )
                                    }
                                    IconButton(
                                        onClick =
                                            hapticClick {
                                                CustomFontManager.clearCustomFonts(context)
                                                Appearance.clearCustomFont()
                                            },
                                    ) {
                                        Icon(
                                            SolarIcons.LineDuotone.TrashBinTrash.imageVector,
                                            contentDescription = AppStrings.get(R.string.str_font_remove_custom),
                                            tint = if (isSelected) cs.onPrimaryContainer else cs.error,
                                        )
                                    }
                                }
                            }
                        } else {
                            null
                        },
                )
            }

            Spacer(Modifier.height(12.dp))

            FilledTonalButton(
                onClick = hapticClick { launchPicker() },
                enabled = !importing,
                shape = RoundedCornerShape(50),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(52.dp),
            ) {
                if (importing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        SolarIcons.LineDuotone.CloudUpload.imageVector,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text =
                        if (hasCustomFont) {
                            AppStrings.get(R.string.str_font_replace_from_storage)
                        } else {
                            AppStrings.get(R.string.str_font_import_from_storage)
                        },
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
            }
        }
    }
}

@Composable
private fun FontOptionRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    previewFontFamily: FontFamily,
    selected: Boolean,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val container = if (selected) cs.primaryContainer else cs.surfaceContainer
    val content = if (selected) cs.onPrimaryContainer else cs.onSurface
    val subColor = if (selected) cs.onPrimaryContainer.copy(alpha = 0.8f) else cs.onSurfaceVariant

    SheetItemSurface(
        shape = groupedItemShape(index, count),
        onClick = onClick,
        container = container,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapedIconBadge(
                icon = icon,
                style = if (selected) BadgeStyle.Selected else BadgeStyle.Default,
            )
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style =
                        MaterialTheme.typography.titleMedium.copy(
                            fontFamily = previewFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style =
                        MaterialTheme.typography.bodySmall.copy(
                            fontFamily = previewFontFamily,
                        ),
                    color = subColor,
                )
            }
            if (trailing != null) {
                trailing()
            } else if (selected) {
                Icon(
                    SolarIcons.LineDuotone.CheckCircle.imageVector,
                    contentDescription = null,
                    tint = content,
                )
            }
        }
    }
}

private fun AppFontFamily.icon(): ImageVector =
    when (this) {
        AppFontFamily.GOOGLE_SANS_FLEX -> SolarIcons.LineDuotone.StarsMinimalistic.imageVector
        AppFontFamily.SYSTEM -> SolarIcons.LineDuotone.Smartphone2.imageVector
        AppFontFamily.SANS_SERIF -> SolarIcons.LineDuotone.TextFormat.imageVector
        AppFontFamily.SERIF -> SolarIcons.LineDuotone.TextHeading.imageVector
        AppFontFamily.MONOSPACE -> SolarIcons.LineDuotone.DocumentText.imageVector
        AppFontFamily.CUSTOM -> SolarIcons.LineDuotone.CloudUpload.imageVector
    }
