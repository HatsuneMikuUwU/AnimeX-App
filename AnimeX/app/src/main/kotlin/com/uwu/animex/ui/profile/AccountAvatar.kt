@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.profile

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.anilist.AniList
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.data.tracker.SyncSourcePref
import com.uwu.animex.ui.common.SteadyAsyncImage
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.boldduotone.UserCircle as UserCircleBold
import io.github.wolfeleo2.solaricons.lineduotone.UserCircle

@Composable
fun AccountAvatar(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    selected: Boolean = false,
) {
    val malUser by Mal.user.collectAsStateWithLifecycle()
    val malLoggedIn by Mal.loggedIn.collectAsStateWithLifecycle()
    val aniUser by AniList.user.collectAsStateWithLifecycle()
    val aniLoggedIn by AniList.loggedIn.collectAsStateWithLifecycle()
    val syncPref by SyncSourcePref.source.collectAsStateWithLifecycle()
    val pic =
        when (SyncSourcePref.effective(syncPref, malLoggedIn, aniLoggedIn)) {
            SyncSource.MAL -> malUser?.picture
            SyncSource.ANILIST -> aniUser?.avatar
            SyncSource.LOCAL -> null
        }
    if (!pic.isNullOrBlank()) {
        SteadyAsyncImage(
            url = pic,
            contentDescription = AppStrings.get(R.string.nav_profile),
            contentScale = ContentScale.Crop,
            modifier =
                modifier
                    .size(size)
                    .clip(CircleShape)
                    .then(
                        if (selected) {
                            Modifier.border(1.5.dp, LocalContentColor.current, CircleShape)
                        } else {
                            Modifier
                        },
                    ),
        )
    } else {
        Icon(
            if (selected) SolarIcons.BoldDuotone.UserCircleBold.imageVector else SolarIcons.LineDuotone.UserCircle.imageVector,
            contentDescription = if (malLoggedIn ||
                aniLoggedIn
            ) {
                AppStrings.get(R.string.nav_profile)
            } else {
                AppStrings.get(R.string.str_log_in)
            },
            modifier = modifier.size(size),
        )
    }
}
