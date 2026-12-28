package com.uwu.animex.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.data.api.Translator
import com.uwu.animex.data.local.AppLanguagePrefs
import kotlinx.coroutines.delay

@Composable
fun rememberAutoTranslatedText(
    text: String?,
    debounceMs: Long = 250L,
): String? {
    val autoTranslate by AppLanguagePrefs.autoTranslate.collectAsStateWithLifecycle()
    val normalized = text?.trim()?.takeIf { it.isNotEmpty() }
    var translated by remember(normalized) { mutableStateOf(normalized?.let { Translator.cached(it) }) }

    LaunchedEffect(autoTranslate, normalized) {
        if (!autoTranslate || normalized == null) return@LaunchedEffect
        val cached = Translator.cached(normalized)
        if (cached != null) {
            translated = cached
            return@LaunchedEffect
        }
        if (translated != null) return@LaunchedEffect
        if (debounceMs > 0L) {
            delay(debounceMs)
        }
        val result = Translator.toIndonesian(normalized, skipRecentlyFailed = true)
        if (result != null) {
            translated = result
        }
    }

    return if (autoTranslate) translated ?: normalized else normalized
}
