package com.uwu.animex.ui.character

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.data.api.AnimeCharacter
import com.uwu.animex.data.api.CharacterRole
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.CharacterListPlaceholder
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.common.fabClearance
import com.uwu.animex.ui.common.rememberHeldPhase
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.UsersGroupRounded
import top.yukonga.miuix.kmp.squircle.squircleSurface

private enum class CharacterPhase { Loading, Empty, Content }

@Composable
fun CharacterListTab(
    characters: List<AnimeCharacter>,
    loading: Boolean,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val targetPhase =
        when {
            loading && characters.isEmpty() -> CharacterPhase.Loading
            characters.isEmpty() -> CharacterPhase.Empty
            else -> CharacterPhase.Content
        }
    val phase = rememberHeldPhase(targetPhase, CharacterPhase.Loading)
    AnimatedContent(
        targetState = phase,
        transitionSpec = {
            AppMotion.fadeThrough()
        },
        label = "character-phase",
        modifier = modifier.fillMaxSize(),
    ) { p ->
        when (p) {
            CharacterPhase.Loading -> CharacterListPlaceholder()
            CharacterPhase.Empty ->
                AnimatedEmptyState(
                    icon = SolarIcons.LineDuotone.UsersGroupRounded.imageVector,
                    title = AppStrings.get(R.string.str_character_not_found),
                )
            CharacterPhase.Content ->
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding =
                            PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 6.dp + LocalTopInset.current,
                                bottom = LocalBottomInset.current,
                            ),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        itemsIndexed(
                            characters,
                            key = { idx, item -> item.id ?: "${item.character.name}-$idx" },
                            contentType = { _, _ -> "character" },
                        ) { _, item ->
                            CharacterListRow(item, Modifier)
                        }
                        item(key = "character-spacer") { Spacer(Modifier.height(fabClearance() - 14.dp)) }
                    }
                    ScrollEdgeButtons(
                        listState = listState,
                        bottomPadding = 16.dp + LocalBottomInset.current,
                    )
                }
        }
    }
}

@Composable
private fun CharacterListRow(
    item: AnimeCharacter,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val placeholder = MaterialTheme.colorScheme.surfaceContainer
        AsyncImage(
            model = item.character.image,
            contentDescription = item.character.name,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .size(64.dp)
                    .squircleSurface(color = placeholder, cornerRadius = 10.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.character.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            roleLabel(item.role)?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            item.voiceActor?.name?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        item.voiceActor?.image?.let { va ->
            AsyncImage(
                model = va,
                contentDescription = item.voiceActor.name,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(placeholder),
            )
        }
    }
}

private fun roleLabel(r: CharacterRole?): String? =
    when (r) {
        CharacterRole.MAIN -> AppStrings.get(R.string.str_role_main)
        CharacterRole.SUPPORTING -> AppStrings.get(R.string.str_role_supporting)
        CharacterRole.BACKGROUND -> AppStrings.get(R.string.str_role_background)
        null -> null
    }
