@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.update

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.BuildConfig
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.update.AppUpdate
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.common.WavyLinearProgress
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.DocumentText
import io.github.wolfeleo2.solaricons.lineduotone.Download
import io.github.wolfeleo2.solaricons.lineduotone.SmartphoneUpdate
import io.github.wolfeleo2.solaricons.lineduotone.StarShine
import kotlinx.coroutines.launch

@Composable
fun UpdateBanner(
    onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by AppUpdate.state.collectAsStateWithLifecycle()
    var dismissed by remember { mutableStateOf(false) }

    LaunchedEffect(state) {
        if (state is AppUpdate.State.Available ||
            state is AppUpdate.State.Downloading ||
            state is AppUpdate.State.Ready
        ) {
        } else {
            dismissed = false
        }
    }

    val visible =
        !dismissed &&
            when (state) {
                is AppUpdate.State.Available,
                is AppUpdate.State.Downloading,
                is AppUpdate.State.Ready,
                -> true
                else -> false
            }

    AnimatedVisibility(
        visible = visible,
        enter = AppMotion.expandEnter(),
        exit = AppMotion.expandExit(),
        modifier = modifier,
    ) {
        val cs = MaterialTheme.colorScheme
        val (title, subtitle, container, onContainer) =
            when (val s = state) {
                is AppUpdate.State.Downloading ->
                    Quadruple(
                        AppStrings.get(R.string.str_downloading_update),
                        "v${s.release.tag} · ${(s.progress * 100).toInt()}%",
                        cs.secondaryContainer,
                        cs.onSecondaryContainer,
                    )
                is AppUpdate.State.Ready ->
                    Quadruple(
                        AppStrings.get(R.string.str_update_ready_to_install),
                        AppStrings.get(R.string.fmt_v_tap_to_install, s.release.tag),
                        cs.primaryContainer,
                        cs.onPrimaryContainer,
                    )
                is AppUpdate.State.Available ->
                    Quadruple(
                        AppStrings.get(R.string.str_animex_update_available),
                        AppStrings.get(R.string.str_new_version_ready_to_install),
                        cs.primaryContainer,
                        cs.onPrimaryContainer,
                    )
                else -> Quadruple("", "", cs.surface, cs.onSurface)
            }

        Card(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .hapticClick(onClick = onOpenDetails),
            colors = CardDefaults.cardColors(containerColor = container),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            shape = RoundedCornerShape(20.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(onContainer.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (state is AppUpdate.State.Downloading) {
                            SolarIcons.LineDuotone.Download.imageVector
                        } else {
                            SolarIcons.LineDuotone.StarShine.imageVector
                        },
                        contentDescription = null,
                        tint = onContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = onContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = onContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val downloading = state as? AppUpdate.State.Downloading
                    if (downloading != null) {
                        Spacer(Modifier.height(8.dp))
                        WavyLinearProgress(
                            progress = { downloading.progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                        )
                    }
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)

@Composable
fun UpdateScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val state by AppUpdate.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        AppUpdate.init(ctx)
        if (state is AppUpdate.State.Idle || state is AppUpdate.State.Checking) {
            AppUpdate.check()
        }
    }

    val release: AppUpdate.Release?
    val older: List<AppUpdate.Release>
    val progress: Float?
    when (val s = state) {
        is AppUpdate.State.Available -> {
            release = s.release
            older = s.older
            progress = null
        }
        is AppUpdate.State.Downloading -> {
            release = s.release
            older = s.older
            progress = s.progress
        }
        is AppUpdate.State.Ready -> {
            release = s.release
            older = s.older
            progress = 1f
        }
        else -> {
            release = null
            older = emptyList()
            progress = null
        }
    }
    val backdrop = rememberBlurBackdrop()
    val listState = rememberLazyListState()
    Scaffold(
        containerColor = screenContainerColor(),
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        AppStrings.get(R.string.str_update_available),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
    ) { pad ->
        if (release == null) {
            BlurContentBox(pad, backdrop, contentAlignment = Alignment.Center) {
                when (val s = state) {
                    is AppUpdate.State.Checking -> AppLoadingIndicator()
                    is AppUpdate.State.Error ->
                        ErrorState(
                            message = s.message,
                            onRetry = { scope.launch { AppUpdate.check() } },
                        )
                    else ->
                        Text(
                            AppStrings.get(R.string.fmt_no_updates_available_you_are_on, BuildConfig.VERSION_NAME),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                }
            }
            return@Scaffold
        }

        Box(Modifier.fillMaxSize()) {
            BlurContentBox(pad, backdrop) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(bottom = LocalBottomInset.current),
                ) {
                    val allReleases = listOf(release) + older
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f),
                        contentPadding =
                            PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 16.dp + LocalTopInset.current,
                                bottom = 8.dp,
                            ),
                    ) {
                        itemsIndexed(
                            items = allReleases,
                            key = { _, r -> r.tag },
                            contentType = { _, _ -> "release" },
                        ) { index, r ->
                            ChangelogTimelineItem(
                                release = r,
                                isLatest = index == 0,
                                isLast = index == allReleases.lastIndex,
                            )
                        }
                    }

                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when (val s = state) {
                            is AppUpdate.State.Downloading -> {
                                WavyLinearProgress(
                                    progress = { s.progress },
                                    modifier = Modifier.fillMaxWidth().height(8.dp),
                                )
                                Text(
                                    AppStrings.get(R.string.fmt_downloading_percent, (s.progress * 100).toInt()),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                )
                            }
                            is AppUpdate.State.Ready -> {
                                Button(
                                    onClick = hapticClick {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                            !AppUpdate.canRequestInstall(ctx)
                                        ) {
                                            val intent =
                                                Intent(
                                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                    Uri.parse("package:${ctx.packageName}"),
                                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            val _ = runCatching { ctx.startActivity(intent) }
                                        } else {
                                            AppUpdate.install(ctx, s.file)
                                        }
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.fillMaxWidth().height(56.dp),
                                ) {
                                    Icon(
                                        SolarIcons.LineDuotone.SmartphoneUpdate.imageVector,
                                        contentDescription = null,
                                        modifier = Modifier.size(ButtonDefaults.IconSize),
                                    )
                                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                                    Text(
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                            !AppUpdate.canRequestInstall(ctx)
                                        ) {
                                            AppStrings.get(R.string.str_allow_install)
                                        } else {
                                            AppStrings.get(R.string.str_install)
                                        },
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            else -> {
                                Button(
                                    onClick = hapticClick {
                                        scope.launch {
                                            AppUpdate.download(ctx, release, older)
                                        }
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.fillMaxWidth().height(56.dp),
                                ) {
                                    Icon(
                                        SolarIcons.LineDuotone.Download.imageVector,
                                        contentDescription = null,
                                        modifier = Modifier.size(ButtonDefaults.IconSize),
                                    )
                                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                                    Text(AppStrings.get(R.string.str_download), fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = hapticClick {
                                val url =
                                    release.htmlUrl.ifBlank {
                                        "https://github.com/HatsuneMikuUwU/AnimeX-App/releases"
                                    }
                                val _ = runCatching {
                                    ctx.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(
                                SolarIcons.LineDuotone.DocumentText.imageVector,
                                contentDescription = null,
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                            Text(AppStrings.get(R.string.str_view_changelog))
                        }

                        TextButton(
                            onClick = hapticClick {
                                AppUpdate.skipThisVersion(release.tag)
                                onBack()
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Text(
                                AppStrings.get(R.string.str_skip_this_version),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            ScrollEdgeButtons(
                listState = listState,
                backdrop = backdrop,
                bottomPadding =
                    156.dp + LocalBottomInset.current,
            )
        }
    }
}

@Composable
fun UpdateCheckerHost() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        AppUpdate.init(ctx)
        AppUpdate.check()
    }
}
