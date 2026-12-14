package com.uwu.animex.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.uwu.animex.data.user.PokemonAvatar
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.uwu.animex.data.api.Api
import java.util.Locale

object PokemonAvatar {
    private const val BASE_URL = "https://animein.net/assets/images/pokemon/"

    /**
     * Resolves an AnimeIN `pokemon` field into its animated GIF sprite URL.
     * Supports numeric IDs (`"25"` -> `.../pk_025.gif`), `pk_XXX` filenames, full URLs,
     * and relative paths.
     */
    fun resolveUrl(raw: String?): String? {
        val trimmed =
            raw?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                ?: return null
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }
        val num = trimmed.toIntOrNull()
        if (num != null && num >= 0) {
            val padded = String.format(Locale.US, "%03d", num)
            return "${BASE_URL}pk_$padded.gif"
        }
        if (trimmed.startsWith("pk_", ignoreCase = true)) {
            val file = if (trimmed.endsWith(".gif", ignoreCase = true)) trimmed else "$trimmed.gif"
            return BASE_URL + file
        }
        return Api.absUrl(trimmed)
    }
}

@Composable
fun UserAvatar(
    username: String?,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
    pokemon: String? = null,
) {
    val ctx = LocalPlatformContext.current
    val pokemonUrl = remember(pokemon, Api.activeDomain) { PokemonAvatar.resolveUrl(pokemon) }
    var failed by remember(pokemonUrl) { mutableStateOf(false) }

    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val key = username?.trim()?.lowercase().orEmpty()
    val container =
        remember(key, dark) {
            if (key.isEmpty()) null else avatarColors(key, dark)
        }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        if (pokemonUrl == null || failed) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(container?.first ?: MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    username?.trim()?.firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.labelLarge,
                    color = container?.second ?: MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
        if (pokemonUrl != null && !failed) {
            val request =
                remember(pokemonUrl, ctx) {
                    ImageRequest
                        .Builder(ctx)
                        .data(pokemonUrl)
                        .build()
                }
            AsyncImage(
                model = request,
                contentDescription = username,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
                onError = { failed = true },
            )
        }
    }
}

private fun avatarColors(
    key: String,
    dark: Boolean,
): Pair<Color, Color> {
    val hue = (key.hashCode().toLong().mod(360L)).toFloat()
    return if (dark) {
        Color.hsl(hue, 0.35f, 0.28f) to Color.hsl(hue, 0.6f, 0.85f)
    } else {
        Color.hsl(hue, 0.55f, 0.86f) to Color.hsl(hue, 0.6f, 0.25f)
    }
}

@Composable
fun UploaderAvatar(
    url: String?,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalPlatformContext.current
    val resolved = remember(url, Api.activeDomain) { PokemonAvatar.resolveUrl(url) }
    var failed by remember(resolved) { mutableStateOf(false) }
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        if (resolved != null && !failed) {
            AsyncImage(
                model =
                    ImageRequest
                        .Builder(ctx)
                        .data(resolved)
                        .build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
                onError = { failed = true },
            )
        } else {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
