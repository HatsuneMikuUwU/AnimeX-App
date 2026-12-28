@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.api.AnimeQuote
import com.uwu.animex.data.api.Translator
import com.uwu.animex.data.local.AppLanguagePrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.OverlayChip
import com.uwu.animex.ui.common.hapticClick
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Copy
import io.github.wolfeleo2.solaricons.lineduotone.StarShine
import kotlinx.coroutines.delay

@Composable
fun AnimeQuoteCard(
    quote: AnimeQuote,
    onClick: (displayQuote: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val displayQuote = rememberQuoteText(quote.content)
    var hasOverflow by remember(displayQuote) { mutableStateOf(false) }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 4.dp),
    ) {
        val cardShape = RoundedCornerShape(22.dp)
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = 11.dp)
                    .hapticClick { onClick(displayQuote) },
            shape = cardShape,
            color = cs.surfaceContainer,
            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.14f)),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "\u201C$displayQuote\u201D",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { result -> hasOverflow = result.hasVisualOverflow },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = quote.anime,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (hasOverflow) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = AppStrings.get(R.string.str_ellipsis_more),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.primary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Surface(
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 14.dp),
            shape = CircleShape,
            color = cs.primary,
            contentColor = cs.onPrimary,
            shadowElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier.padding(start = 8.dp, end = 11.dp, top = 3.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = SolarIcons.LineDuotone.StarShine.imageVector,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = quote.character,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun AnimeQuoteSheet(
    quote: AnimeQuote,
    displayQuote: String,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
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
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                OverlayChip(
                    icon = SolarIcons.LineDuotone.StarShine.imageVector,
                    text = quote.character,
                    iconTint = cs.onPrimary,
                    containerColor = cs.primary,
                    contentColor = cs.onPrimary,
                    cornerRadius = 10.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = quote.anime,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }

            Text(
                text = "\u201C$displayQuote\u201D",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
            )

            Spacer(Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val formatted = "\u201C$displayQuote\u201D \u2014 ${quote.character} (${quote.anime})"
                        cm?.setPrimaryClip(ClipData.newPlainText("anime_quote", formatted))
                        Toast.makeText(ctx, AppStrings.get(R.string.str_quote_copied), Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.Copy.imageVector,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.str_quote_copy))
                }
                FilledTonalButton(
                    onClick = onDismiss,
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(R.string.str_close))
                }
            }
        }
    }
}

@Composable
private fun rememberQuoteText(raw: String): String {
    val autoTranslate by AppLanguagePrefs.autoTranslate.collectAsStateWithLifecycle()
    val normalized = raw.trim()
    if (normalized.isEmpty()) return normalized
    var translated by remember(normalized) { mutableStateOf(Translator.cached(normalized)) }

    LaunchedEffect(autoTranslate, normalized) {
        if (!autoTranslate || translated != null) return@LaunchedEffect
        val cached = Translator.cached(normalized)
        if (cached != null) {
            translated = cached
            return@LaunchedEffect
        }
        delay(120L)
        val result = Translator.toIndonesian(normalized, skipRecentlyFailed = true)
        if (result != null) translated = result
    }

    return if (autoTranslate) translated ?: normalized else normalized
}
