@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.BuildConfig
import com.uwu.animex.R
import com.uwu.animex.data.local.AppIconManager
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.RotatingCookieFrame
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.common.ShapedIconBadge
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowRight
import io.github.wolfeleo2.solaricons.lineduotone.Bell
import io.github.wolfeleo2.solaricons.lineduotone.Bug
import io.github.wolfeleo2.solaricons.lineduotone.Code
import io.github.wolfeleo2.solaricons.lineduotone.Download
import io.github.wolfeleo2.solaricons.lineduotone.Heart
import io.github.wolfeleo2.solaricons.lineduotone.InfoCircle
import io.github.wolfeleo2.solaricons.lineduotone.Palette2
import io.github.wolfeleo2.solaricons.lineduotone.RefreshCircle
import io.github.wolfeleo2.solaricons.lineduotone.SmartphoneUpdate
import io.github.wolfeleo2.solaricons.lineduotone.StarShine

private const val REPO_URL = "https://github.com/HatsuneMikuUwU/AnimeX-App"

private data class AboutHighlight(
    val icon: ImageVector,
    val title: String,
    val desc: String,
)

private data class AboutLink(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit,
)

private val HIGHLIGHTS: List<AboutHighlight>
    get() =
        listOf(
            AboutHighlight(
                SolarIcons.LineDuotone.Download.imageVector,
                AppStrings.get(R.string.str_offline_mode),
                AppStrings.get(R.string.str_download_episodes_watch_offline),
            ),
            AboutHighlight(
                SolarIcons.LineDuotone.RefreshCircle.imageVector,
                AppStrings.get(R.string.str_sync_trackers),
                AppStrings.get(R.string.str_watch_progress_syncs_to_trackers),
            ),
            AboutHighlight(
                SolarIcons.LineDuotone.Bell.imageVector,
                AppStrings.get(R.string.str_release_notifications),
                AppStrings.get(R.string.str_know_right_when_a_new_episode),
            ),
            AboutHighlight(
                SolarIcons.LineDuotone.Palette2.imageVector,
                "Material You",
                AppStrings.get(R.string.str_dynamic_color_follows_system_theme),
            ),
        )

private val STACK =
    listOf(
        "Kotlin",
        "Coroutines",
        "Kotlinx Serialization",
        "Jetpack Compose",
        "Material 3 Expressive",
        "AndroidX",
        "Media3",
        "Room",
        "Apollo Kotlin",
        "Coil",
        "OkHttp",
        "Gson",
        "Work",
        "Firebase Cloud Messaging",
        "Google Play Services",
        "MaterialKolor",
        "Miuix",
        "Compose Placeholder",
    )

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenUpdate: () -> Unit,
) {
    val uri = LocalUriHandler.current
    val links =
        listOf(
            AboutLink(
                SolarIcons.LineDuotone.Code.imageVector,
                AppStrings.get(R.string.str_source_code),
                "HatsuneMikuUwU/AnimeX-App",
            ) {
                uri.openUri(REPO_URL)
            },
            AboutLink(
                SolarIcons.LineDuotone.StarShine.imageVector,
                AppStrings.get(R.string.str_releases),
                AppStrings.get(R.string.str_release_notes_and_latest_apk),
            ) {
                uri.openUri("$REPO_URL/releases/latest")
            },
            AboutLink(
                SolarIcons.LineDuotone.Bug.imageVector,
                AppStrings.get(R.string.str_report_an_issue),
                AppStrings.get(R.string.str_found_a_bug_or_have_a),
            ) {
                uri.openUri("$REPO_URL/issues")
            },
            AboutLink(
                SolarIcons.LineDuotone.SmartphoneUpdate.imageVector,
                AppStrings.get(R.string.str_check_for_updates),
                AppStrings.get(R.string.fmt_you_are_on_v, BuildConfig.VERSION_NAME),
                onOpenUpdate,
            ),
        )
    val backdrop = rememberBlurBackdrop()
    val scrollState = rememberScrollState()
    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        AppStrings.get(R.string.settings_about),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
        containerColor = screenContainerColor(),
    ) { pad ->
        Box(Modifier.fillMaxSize()) {
            BlurContentBox(pad, backdrop, contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp),
                ) {
                    Spacer(Modifier.height(16.dp + LocalTopInset.current))
                    AboutHero(
                        onOpenUpdate = onOpenUpdate,
                        onOpenReleases = { uri.openUri("$REPO_URL/releases/latest") },
                        onOpenSource = { uri.openUri(REPO_URL) },
                    )
                    Spacer(Modifier.height(14.dp))
                    HighlightGrid()
                    Spacer(Modifier.height(20.dp))
                    SectionTitle(AppStrings.get(R.string.str_links))
                    LinkGroup(links)
                    Spacer(Modifier.height(24.dp))
                    SectionTitle(AppStrings.get(R.string.str_built_with))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        STACK.forEach { StackPill(it) }
                    }
                    Spacer(Modifier.height(24.dp))
                    DisclaimerCard()
                    Spacer(Modifier.height(24.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.Heart.imageVector,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            AppStrings.get(R.string.str_made_for_anime_community),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(16.dp + LocalBottomInset.current))
                }
            }
            ScrollEdgeButtons(
                scrollState = scrollState,
                backdrop = backdrop,
                bottomPadding =
                    16.dp + LocalBottomInset.current,
            )
        }
    }
}

@Composable
private fun AboutHero(
    onOpenUpdate: () -> Unit,
    onOpenReleases: () -> Unit,
    onOpenSource: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val appIcon by AppIconManager.selected.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { AppIconManager.syncFromSystem(context) }
    val heroActions =
        listOf(
            ProfileHeroAction(
                label = AppStrings.get(R.string.str_check_for_updates),
                icon = SolarIcons.LineDuotone.SmartphoneUpdate.imageVector,
                primary = true,
                onClick = onOpenUpdate,
            ),
            ProfileHeroAction(
                label = AppStrings.get(R.string.str_releases),
                icon = SolarIcons.LineDuotone.StarShine.imageVector,
                onClick = onOpenReleases,
            ),
            ProfileHeroAction(
                label = "GitHub",
                icon = SolarIcons.LineDuotone.Code.imageVector,
                onClick = onOpenSource,
            ),
        )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = cs.surfaceContainer,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to cs.primaryContainer.copy(alpha = 0.24f),
                            0.55f to cs.surfaceContainer,
                        ),
                    ).padding(horizontal = 18.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                RotatingCookieFrame {
                    Image(
                        painterResource(appIcon.backgroundRes),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                    Image(
                        painterResource(appIcon.foregroundRes),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = cs.primary,
                    contentColor = cs.onPrimary,
                ) {
                    Text(
                        "v${BuildConfig.VERSION_NAME}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "AnimeX",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                AppStrings.get(R.string.str_watching_anime_made_easy),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InfoPill(icon = null, text = "Material 3 Expressive", highlighted = true)
                InfoPill(icon = null, text = "Open Source")
                InfoPill(icon = null, text = "Android")
            }
            Spacer(Modifier.height(16.dp))
            ExpressiveConnectedButtonGroup(actions = heroActions)
        }
    }
}

@Composable
private fun HighlightGrid() {
    val cs = MaterialTheme.colorScheme
    val palette =
        listOf(
            cs.primaryContainer to cs.onPrimaryContainer,
            cs.secondaryContainer to cs.onSecondaryContainer,
            cs.tertiaryContainer to cs.onTertiaryContainer,
            cs.surfaceContainer to cs.onSurface,
        )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HIGHLIGHTS.chunked(2).forEachIndexed { row, pair ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEachIndexed { col, item ->
                    val i = row * 2 + col
                    HighlightTile(
                        item = item,
                        container = palette[i].first,
                        content = palette[i].second,
                        shape = BentoTileShape,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun HighlightTile(
    item: AboutHighlight,
    container: Color,
    content: Color,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.clip(shape).background(container).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(MaterialShapes.Cookie9Sided.toShape())
                .background(content.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(item.icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = content)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = content,
            )
            Text(item.desc, style = MaterialTheme.typography.bodySmall, color = content.copy(alpha = 0.82f))
        }
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
    )
}

internal fun groupedShape(
    index: Int,
    count: Int,
): Shape {
    val outer = 24.dp
    val inner = 6.dp
    return RoundedCornerShape(
        topStart = if (index == 0) outer else inner,
        topEnd = if (index == 0) outer else inner,
        bottomStart = if (index == count - 1) outer else inner,
        bottomEnd = if (index == count - 1) outer else inner,
    )
}

@Composable
private fun LinkGroup(links: List<AboutLink>) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        links.forEachIndexed { i, link ->
            Surface(
                shape = groupedShape(i, links.size),
                color = cs.surfaceContainer,
                modifier = Modifier.fillMaxWidth().hapticClick(onClick = link.onClick),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ShapedIconBadge(icon = link.icon)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            link.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            link.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    Icon(
                        SolarIcons.LineDuotone.AltArrowRight.imageVector,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StackPill(label: String) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = cs.surfaceContainer, contentColor = cs.onSurface) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun DisclaimerCard() {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(cs.tertiaryContainer)
            .padding(18.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(MaterialShapes.Cookie9Sided.toShape())
                .background(cs.onTertiaryContainer.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                SolarIcons.LineDuotone.InfoCircle.imageVector,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = cs.onTertiaryContainer,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                AppStrings.get(R.string.str_unofficial_app),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = cs.onTertiaryContainer,
            )
            Text(
                AppStrings.get(R.string.str_animex_does_not_host_media_files) +
                    AppStrings.get(R.string.str_copyrighted_materials_belong_to_third_party),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onTertiaryContainer.copy(alpha = 0.9f),
            )
        }
    }
}
