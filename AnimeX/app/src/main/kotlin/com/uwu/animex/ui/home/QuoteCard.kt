@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.api.AnimeQuote
import com.uwu.animex.data.api.Translator
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.hapticClick

@Composable
internal fun HomeQuoteBanner(
    quote: AnimeQuote,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                .clip(RoundedCornerShape(22.dp))
                .hapticClick(onClick = onClick),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().padding(end = 6.dp),
            ) {
                Icon(
                    Icons.Outlined.FormatQuote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp).padding(top = 1.dp),
                )
                Text(
                    text = "“${quote.content}”",
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.Outlined.ChevronRight,
                    contentDescription = AppStrings.get(R.string.str_see_all_quotes),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp).padding(top = 1.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 30.dp, top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "— ${quote.characterName} · ${quote.animeName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick =
                        hapticClick {
                            if (!refreshing) onRefresh()
                        },
                    enabled = !refreshing,
                    modifier = Modifier.size(34.dp),
                ) {
                    if (refreshing) {
                        AppLoadingIndicator(Modifier.size(16.dp))
                    } else {
                        Icon(
                            Icons.Outlined.Refresh,
                            contentDescription = AppStrings.get(R.string.str_new_quote),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun QuoteCard(
    quote: AnimeQuote,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val contentKey = quote.content
    var showTranslated by rememberSaveable(contentKey) { mutableStateOf(false) }
    var translatedText by remember(contentKey) { mutableStateOf(Translator.cached(contentKey)) }
    var translating by remember(contentKey) { mutableStateOf(false) }
    var translateFailed by remember(contentKey) { mutableStateOf(false) }

    LaunchedEffect(showTranslated, contentKey) {
        if (!showTranslated || translatedText != null) return@LaunchedEffect
        translating = true
        translateFailed = false
        val res = Translator.toIndonesian(listOf(contentKey)).firstOrNull()
        if (res == null) {
            translateFailed = true
            showTranslated = false
        } else {
            translatedText = res
        }
        translating = false
    }

    val shownQuote = if (showTranslated) translatedText ?: quote.content else quote.content

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 6.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
            ) {
                Icon(
                    Icons.Outlined.FormatQuote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp).padding(top = 1.dp),
                )
                Text(
                    text = "“$shownQuote”",
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(10.dp))

            Column(Modifier.padding(start = 32.dp, end = 4.dp)) {
                Text(
                    text = "— ${quote.characterName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = quote.animeName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick =
                        hapticClick {
                            if (translating) return@hapticClick
                            showTranslated = !showTranslated
                        },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    if (translating) {
                        AppLoadingIndicator(Modifier.size(18.dp))
                    } else {
                        Icon(Icons.Outlined.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            translating -> AppStrings.get(R.string.str_translating)
                            translateFailed -> AppStrings.get(R.string.str_failed_try_again)
                            showTranslated -> AppStrings.get(R.string.str_show_original_text)
                            else -> AppStrings.get(R.string.str_translate)
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                IconButton(
                    onClick =
                        hapticClick {
                            val formatted = "“$shownQuote” — ${quote.characterName} (${quote.animeName})"
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Anime Quote", formatted))
                            Toast
                                .makeText(context, AppStrings.get(R.string.str_quote_copied), Toast.LENGTH_SHORT)
                                .show()
                        },
                ) {
                    Icon(
                        Icons.Outlined.ContentCopy,
                        contentDescription = AppStrings.get(R.string.str_copy_quote),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
