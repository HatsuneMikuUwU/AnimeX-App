@file:OptIn(ExperimentalMaterial3Api::class)

package com.uwu.animex.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppLanguagePrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.HomeSection
import com.uwu.animex.data.local.HomeSectionPrefs
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogCheckRow
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.ShapedIconBadge
import com.uwu.animex.ui.common.SheetItemSurface
import com.uwu.animex.ui.common.SheetOptionItem
import com.uwu.animex.ui.common.animateItemExpressive
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.home.icon
import com.uwu.animex.ui.theme.HOME_CARD_SCALE_MAX
import com.uwu.animex.ui.theme.HOME_CARD_SCALE_MIN
import com.uwu.animex.ui.theme.HOME_CARD_SCALE_STEP
import com.uwu.animex.ui.theme.coerceToHomeCardScale
import com.uwu.animex.ui.theme.toUiScalePercent
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowDown
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowUp
import io.github.wolfeleo2.solaricons.lineduotone.ChatRoundOff
import io.github.wolfeleo2.solaricons.lineduotone.EyeClosed
import io.github.wolfeleo2.solaricons.lineduotone.Hashtag
import io.github.wolfeleo2.solaricons.lineduotone.Layers
import io.github.wolfeleo2.solaricons.lineduotone.PostsCarouselHorizontal
import io.github.wolfeleo2.solaricons.lineduotone.RestartCircle
import io.github.wolfeleo2.solaricons.lineduotone.Rows2
import io.github.wolfeleo2.solaricons.lineduotone.Translate
import io.github.wolfeleo2.solaricons.lineduotone.Widget5

@Composable
internal fun HomeGroup() {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val settings by Appearance.settings.collectAsStateWithLifecycle()
    val layout by HomeSectionPrefs.layout.collectAsStateWithLifecycle()
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val autoTranslate by AppLanguagePrefs.autoTranslate.collectAsStateWithLifecycle()
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var showHideDialog by rememberSaveable { mutableStateOf(false) }
    var showCardScaleDialog by rememberSaveable { mutableStateOf(false) }
    val availableSections =
        remember(animeinAccountEnabled) {
            HomeSection.entries.filter { it != HomeSection.Manra || animeinAccountEnabled }
        }
    val hiddenInAvailable =
        remember(layout.hidden, availableSections) {
            availableSections.filter { it in layout.hidden }
        }
    val itemCount = 7

    SettingGroup(
        icon = SolarIcons.LineDuotone.Widget5.imageVector,
        title = stringResource(R.string.settings_home_content),
        initiallyExpanded = false,
    ) {
        PrefItem(
            icon = SolarIcons.LineDuotone.Rows2.imageVector,
            title = stringResource(R.string.settings_home_reorder),
            subtitle =
                stringResource(
                    if (layout.isOrderDefault) {
                        R.string.settings_home_reorder_default
                    } else {
                        R.string.settings_home_reorder_custom
                    },
                ),
            shape = itemShape(0, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            onClick = { showSheet = true },
            badge = cs.primary,
            badgeTint = cs.onPrimary,
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.PostsCarouselHorizontal.imageVector,
            title = AppStrings.get(R.string.str_poster_size),
            subtitle = AppStrings.get(R.string.fmt_of_default_size, settings.homeCardScale.toUiScalePercent()),
            shape = itemShape(1, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showCardScaleDialog = true },
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.Hashtag.imageVector,
            title = AppStrings.get(R.string.str_compact_numbers),
            subtitle = AppStrings.get(R.string.str_shorten_view_and_favorite_counts_e),
            shape = itemShape(2, itemCount),
            checked = settings.compactNumbers,
            enabled = true,
            onChange = Appearance::setCompactNumbers,
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.EyeClosed.imageVector,
            title = AppStrings.get(R.string.str_hide_views_favorites),
            subtitle = AppStrings.get(R.string.str_hide_view_and_favorite_counts_on),
            shape = itemShape(3, itemCount),
            checked = settings.hideStats,
            enabled = true,
            onChange = Appearance::setHideStats,
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.Layers.imageVector,
            title = stringResource(R.string.settings_home_hide_sections),
            subtitle =
                if (hiddenInAvailable.isEmpty()) {
                    stringResource(R.string.settings_home_hide_sections_none)
                } else {
                    stringResource(
                        R.string.settings_home_hide_sections_some,
                        hiddenInAvailable.joinToString { it.title },
                    )
                },
            shape = itemShape(4, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showHideDialog = true },
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.Translate.imageVector,
            title = stringResource(R.string.settings_auto_translate),
            subtitle = stringResource(R.string.settings_auto_translate_subtitle),
            shape = itemShape(5, itemCount),
            checked = autoTranslate,
            enabled = true,
            onChange = { AppLanguagePrefs.setAutoTranslate(ctx, it) },
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.ChatRoundOff.imageVector,
            title = stringResource(R.string.settings_disable_animein_account),
            subtitle = stringResource(R.string.settings_disable_animein_account_subtitle),
            shape = itemShape(6, itemCount),
            checked = !animeinAccountEnabled,
            enabled = true,
            onChange = { AnimeinAccountPrefs.setEnabled(!it) },
        )
    }

    if (showSheet) {
        HomeSectionSheet(onDismiss = { showSheet = false })
    }

    if (showHideDialog) {
        var draft by remember(layout.hidden) { mutableStateOf(layout.hidden) }
        AppDialog(
            icon = SolarIcons.LineDuotone.EyeClosed.imageVector,
            title = stringResource(R.string.settings_home_hide_sections),
            onDismiss = { showHideDialog = false },
            confirmButton = {
                DialogConfirmButton(label = "OK") {
                    HomeSectionPrefs.setHidden(draft)
                    showHideDialog = false
                }
            },
            dismissButton = {
                DialogCancelButton(
                    label = AppStrings.get(R.string.str_cancel),
                    onClick = { showHideDialog = false },
                )
            },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    availableSections.forEach { section ->
                        DialogCheckRow(
                            label = section.title,
                            checked = section in draft,
                            onClick = {
                                draft = if (section in draft) draft - section else draft + section
                            },
                        )
                    }
                }
            },
        )
    }

    if (showCardScaleDialog) {
        LiveScaleDialog(
            icon = SolarIcons.LineDuotone.PostsCarouselHorizontal.imageVector,
            title = AppStrings.get(R.string.str_poster_size),
            description =
                AppStrings.get(R.string.str_adjust_card_width_in_home_rows) +
                    AppStrings.get(R.string.str_changes_preview_live_as_you_drag),
            currentScale = settings.homeCardScale,
            min = HOME_CARD_SCALE_MIN,
            max = HOME_CARD_SCALE_MAX,
            step = HOME_CARD_SCALE_STEP,
            coerce = { it.coerceToHomeCardScale() },
            onApply = Appearance::setHomeCardScale,
            onDismiss = { showCardScaleDialog = false },
        )
    }
}

@Composable
private fun HomeSectionSheet(onDismiss: () -> Unit) {
    val layout by HomeSectionPrefs.layout.collectAsStateWithLifecycle()
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val sections =
        remember(layout.order, layout.hidden, animeinAccountEnabled) {
            layout.order.filter {
                layout.isVisible(it) &&
                    it != HomeSection.Greeting &&
                    (it != HomeSection.Manra || animeinAccountEnabled)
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
        LazyColumn(Modifier.weight(1f, fill = false)) {
            itemsIndexed(sections, key = {
                _,
                section,
                ->
                section.key
            }, contentType = { _, _ -> "section" }) { index, section ->
                HomeSectionRow(
                    section = section,
                    index = index,
                    sections = sections,
                    modifier = animateItemExpressive(),
                )
            }
            if (!layout.isOrderDefault) {
                item(key = "reset") {
                    Column(animateItemExpressive().padding(top = 12.dp)) {
                        SheetOptionItem(
                            index = 0,
                            count = 1,
                            icon = SolarIcons.LineDuotone.RestartCircle.imageVector,
                            label = stringResource(R.string.settings_home_reset_default),
                            selected = false,
                            onClick = HomeSectionPrefs::resetOrder,
                        )
                    }
                }
            }
            item(key = "bottom") { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun HomeSectionRow(
    section: HomeSection,
    index: Int,
    sections: List<HomeSection>,
    modifier: Modifier = Modifier,
) {
    val count = sections.size
    val cs = MaterialTheme.colorScheme
    val moveUp = hapticClick { HomeSectionPrefs.move(section, -1, sections) }
    val moveDown = hapticClick { HomeSectionPrefs.move(section, 1, sections) }
    SheetItemSurface(
        shape = groupedItemShape(index, count),
        modifier = modifier,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapedIconBadge(icon = section.icon)
            Text(
                section.title,
                modifier = Modifier.weight(1f).padding(start = 16.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Normal,
                color = cs.onSurface,
            )
            IconButton(onClick = moveUp, enabled = index > 0) {
                Icon(
                    SolarIcons.LineDuotone.AltArrowUp.imageVector,
                    contentDescription = stringResource(R.string.str_move_up),
                )
            }
            IconButton(onClick = moveDown, enabled = index < count - 1) {
                Icon(
                    SolarIcons.LineDuotone.AltArrowDown.imageVector,
                    contentDescription = stringResource(R.string.str_move_down),
                )
            }
        }
    }
}
