package com.uwu.animex.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import top.yukonga.miuix.kmp.nav.core.NavBackStack

/** Background painted by every page, so a page never shows the one underneath through itself. */
val LocalPageBackground = compositionLocalOf<@Composable () -> Unit> { {} }

/** Non-null when predictive back should be intercepted and dispatched as a normal pop. */
internal val LocalPredictiveBackInterceptor = compositionLocalOf<(() -> Unit)?> { null }

/** True when this page is currently the top entry of the navigation back stack. */
val LocalIsTopNavEntry = compositionLocalOf { true }

/** One ViewModelStore per page. Lives in the activity, so it survives rotation. */
class PageStores : ViewModel() {
    private val stores = HashMap<String, ViewModelStore>()
    val composed = HashSet<String>()

    fun store(uid: String): ViewModelStore = stores.getOrPut(uid) { ViewModelStore() }

    /** Drops pages that left the back stack and are no longer on screen. */
    fun prune(
        live: Set<String>,
        saved: SaveableStateHolder,
    ) {
        val dead = stores.keys.filter { it !in live && it !in composed }
        dead.forEach {
            stores.remove(it)?.clear()
            saved.removeState(it)
        }
    }

    override fun onCleared() {
        stores.values.forEach { it.clear() }
        stores.clear()
    }
}

class PageScope(
    private val stack: NavBackStack,
    private val stores: PageStores,
    private val saved: SaveableStateHolder,
    private val parent: ViewModelStoreOwner,
) {
    private fun live(): Set<String> = stack.mapTo(HashSet()) { (it as Route).uid }

    fun prune() = stores.prune(live(), saved)

    @Composable
    fun Page(
        route: Route,
        content: @Composable () -> Unit,
    ) {
        val uid = route.uid
        val isTop = (stack.lastOrNull() as? Route)?.uid == uid
        val interceptBack = LocalPredictiveBackInterceptor.current
        val navigationEventState = rememberNavigationEventState(NavigationEventInfo.None)
        NavigationBackHandler(
            state = navigationEventState,
            isBackEnabled = isTop && interceptBack != null,
            onBackCompleted = { interceptBack?.invoke() },
        )
        val owner = remember(uid) { PageViewModelOwner(stores.store(uid), parent) }
        DisposableEffect(uid) {
            stores.composed.add(uid)
            onDispose {
                stores.composed.remove(uid)
                prune()
            }
        }
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            LocalPageBackground.current()
            CompositionLocalProvider(
                LocalViewModelStoreOwner provides owner,
                LocalIsTopNavEntry provides isTop,
            ) {
                saved.SaveableStateProvider(uid) { content() }
            }
        }
    }
}

private class PageViewModelOwner(
    override val viewModelStore: ViewModelStore,
    private val parent: ViewModelStoreOwner,
) : ViewModelStoreOwner,
    HasDefaultViewModelProviderFactory {
    override val defaultViewModelProviderFactory: ViewModelProvider.Factory
        get() =
            (parent as? HasDefaultViewModelProviderFactory)?.defaultViewModelProviderFactory
                ?: ViewModelProvider.NewInstanceFactory()

    override val defaultViewModelCreationExtras: CreationExtras
        get() =
            (parent as? HasDefaultViewModelProviderFactory)?.defaultViewModelCreationExtras
                ?: CreationExtras.Empty
}

@Composable
fun rememberPageScope(stack: NavBackStack): PageScope {
    val parent = checkNotNull(LocalViewModelStoreOwner.current)
    val stores: PageStores = viewModel()
    val saved = rememberSaveableStateHolder()
    val scope = remember(stack, stores, saved, parent) { PageScope(stack, stores, saved, parent) }
    // Covers pages removed while they were not composed.
    val uids = stack.map { (it as Route).uid }
    LaunchedEffect(uids) { scope.prune() }
    return scope
}
