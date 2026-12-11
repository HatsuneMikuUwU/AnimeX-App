package com.uwu.animex.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.concurrent.ConcurrentHashMap
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource

val LocalRouteUid = compositionLocalOf { "" }

internal object DetailTransitionRegistry {
    private val routes = ConcurrentHashMap<String, Route.Detail>()

    private fun key(originUid: String, movieId: String): String = "$originUid:$movieId"

    fun routeFor(originUid: String, movieId: String): Route.Detail =
        routes.getOrPut(key(originUid, movieId)) { Route.Detail(movieId) }

    fun resolve(originUid: String, movieId: String): Route.Detail =
        routes[key(originUid, movieId)] ?: Route.Detail(movieId)

    fun pruneOrigin(originUid: String) {
        val prefix = "$originUid:"
        routes.keys.removeIf { it.startsWith(prefix) }
    }
}

@Composable
fun Modifier.detailTransitionSource(
    movieId: String?,
    cornerRadius: Dp = 20.dp,
): Modifier {
    if (movieId.isNullOrBlank()) return this
    val originUid = LocalRouteUid.current
    if (originUid.isBlank()) return this
    val route = remember(originUid, movieId) { DetailTransitionRegistry.routeFor(originUid, movieId) }
    return navTransitionSource(
        route = route,
        cornerRadius = cornerRadius,
        sourceKey = "$originUid:$movieId",
    )
}
