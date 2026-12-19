package com.uwu.animex.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.api.AniZip
import com.uwu.animex.data.api.MalIdLookup
import com.uwu.animex.data.api.TenraiApi
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.model.MovieArtwork
import com.uwu.animex.data.model.MovieArtworkMine
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.ui.gallery.GallerySort
import com.uwu.animex.ui.gallery.toAniZipArtworks
import com.uwu.animex.ui.gallery.toTenraiArtworks
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal enum class ArtworkGalleryKind {
    POSTER,
    COVER,
}

@Immutable
internal data class ArtworkGalleryUi(
    val sort: GallerySort = GallerySort.Top,
    val items: List<MovieArtwork> = emptyList(),
    val aniZipItems: List<MovieArtwork> = emptyList(),
    val tenraiItems: List<MovieArtwork> = emptyList(),
    val displayItems: List<MovieArtwork> = emptyList(),
    val mine: MovieArtworkMine? = null,
    val page: Int = 0,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val errorMsg: String? = null,
)

internal class ArtworkGalleryViewModel(
    private val movieId: String,
    private val kind: ArtworkGalleryKind,
) : ViewModel() {
    private val _ui = MutableStateFlow(ArtworkGalleryUi())
    val ui: StateFlow<ArtworkGalleryUi> = _ui.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var externalLoaded = false
    private var loadJob: Job? = null

    init {
        loadPage(targetPage = 0, reset = true)
    }

    fun setSort(sort: GallerySort) {
        if (_ui.value.sort == sort) return
        _ui.update { cur ->
            cur.copy(
                sort = sort,
                items = emptyList(),
                displayItems = mergeDisplayItems(cur.aniZipItems, cur.tenraiItems, emptyList()),
                hasMore = true,
            )
        }
        loadPage(targetPage = 0, reset = true)
    }

    fun refresh() {
        loadPage(targetPage = 0, reset = true, isRefresh = true)
    }

    fun loadNextPage() {
        val cur = _ui.value
        if (!cur.loading && !cur.loadingMore && cur.hasMore && cur.items.isNotEmpty()) {
            loadPage(targetPage = cur.page + 1, reset = false)
        }
    }

    fun updateItems(transform: (List<MovieArtwork>) -> List<MovieArtwork>) {
        _ui.update { cur ->
            val next = transform(cur.items)
            cur.copy(
                items = next,
                displayItems = mergeDisplayItems(cur.aniZipItems, cur.tenraiItems, next),
            )
        }
    }

    fun onDeleted(artworkId: String) {
        _ui.update { cur ->
            val next = cur.items.filterNot { it.id == artworkId }
            cur.copy(
                items = next,
                displayItems = mergeDisplayItems(cur.aniZipItems, cur.tenraiItems, next),
                mine = if (cur.mine?.id == artworkId) null else cur.mine,
            )
        }
    }

    fun onUploaded() {
        loadPage(targetPage = 0, reset = true, isRefresh = true)
    }

    private fun loadPage(
        targetPage: Int,
        reset: Boolean,
        isRefresh: Boolean = false,
    ) {
        if (reset) {
            loadJob?.cancel()
        } else if (loadJob?.isActive == true) {
            return
        }

        val activeSort = _ui.value.sort
        _ui.update { cur ->
            if (reset) {
                cur.copy(
                    refreshing = isRefresh,
                    loading = !isRefresh,
                    errorMsg = null,
                )
            } else {
                cur.copy(loadingMore = true)
            }
        }

        loadJob =
            viewModelScope.launch {
                val fetchExternal = reset && (isRefresh || !externalLoaded)
                val aniZipDeferred =
                    if (fetchExternal) {
                        async {
                            runSuspendCatching {
                                if (isRefresh) {
                                    AniZip.refresh(movieId, force = true) ?: AniZip.load(movieId)
                                } else {
                                    AniZip.load(movieId)
                                }
                            }.getOrNull()
                        }
                    } else {
                        null
                    }
                val tenraiDeferred =
                    if (fetchExternal && kind == ArtworkGalleryKind.POSTER) {
                        async {
                            runSuspendCatching {
                                val malId = Mal.malIdFor(movieId) ?: MalIdLookup.find(movieId)
                                if (malId != null) {
                                    TenraiApi.pictures(malId, forceRefresh = isRefresh)
                                } else {
                                    emptyList()
                                }
                            }.getOrDefault(emptyList())
                        }
                    } else {
                        null
                    }
                val communityDeferred =
                    async {
                        runSuspendCatching {
                            when (kind) {
                                ArtworkGalleryKind.POSTER ->
                                    UserApi.moviePosters(
                                        movieId = movieId,
                                        page = targetPage,
                                        sort = activeSort.apiValue,
                                        forceRefresh = isRefresh,
                                    )
                                ArtworkGalleryKind.COVER ->
                                    UserApi.movieCovers(
                                        movieId = movieId,
                                        page = targetPage,
                                        sort = activeSort.apiValue,
                                        forceRefresh = isRefresh,
                                    )
                            }
                        }
                    }

                val aniZipInfo = aniZipDeferred?.await()
                val tenraiUrls = tenraiDeferred?.await()
                val communityResult = communityDeferred.await()

                val nextAniZip =
                    if (fetchExternal) {
                        when (kind) {
                            ArtworkGalleryKind.POSTER -> aniZipInfo?.posters?.toAniZipArtworks("poster").orEmpty()
                            ArtworkGalleryKind.COVER -> aniZipInfo?.covers?.toAniZipArtworks("cover").orEmpty()
                        }
                    } else {
                        _ui.value.aniZipItems
                    }
                val nextTenrai =
                    if (fetchExternal && kind == ArtworkGalleryKind.POSTER) {
                        tenraiUrls.orEmpty().toTenraiArtworks()
                    } else {
                        _ui.value.tenraiItems
                    }
                if (fetchExternal) {
                    externalLoaded = true
                }

                communityResult
                    .onSuccess { res ->
                        _ui.update { cur ->
                            val merged =
                                if (reset) {
                                    res.items
                                } else {
                                    val seen = cur.items.mapNotNull { it.id ?: it.image }.toHashSet()
                                    cur.items + res.items.filter { (it.id ?: it.image) !in seen }
                                }
                            cur.copy(
                                items = merged,
                                aniZipItems = nextAniZip,
                                tenraiItems = nextTenrai,
                                displayItems = mergeDisplayItems(nextAniZip, nextTenrai, merged),
                                mine = if (reset || res.mine != null) res.mine else cur.mine,
                                page = targetPage,
                                hasMore = res.items.isNotEmpty(),
                                loading = false,
                                refreshing = false,
                                loadingMore = false,
                            )
                        }
                    }.onFailure { err ->
                        val msg = err.toUserMessage()
                        var showSnackbar = false
                        _ui.update { cur ->
                            val inlineError = reset && cur.items.isEmpty()
                            if (!inlineError) showSnackbar = true
                            cur.copy(
                                aniZipItems = nextAniZip,
                                tenraiItems = nextTenrai,
                                displayItems = mergeDisplayItems(nextAniZip, nextTenrai, cur.items),
                                errorMsg = if (inlineError) msg else cur.errorMsg,
                                hasMore = false,
                                loading = false,
                                refreshing = false,
                                loadingMore = false,
                            )
                        }
                        if (showSnackbar) {
                            _messages.tryEmit(msg)
                        }
                    }
            }
    }

    private fun mergeDisplayItems(
        aniZipItems: List<MovieArtwork>,
        tenraiItems: List<MovieArtwork>,
        communityItems: List<MovieArtwork>,
    ): List<MovieArtwork> {
        if (aniZipItems.isEmpty() && tenraiItems.isEmpty()) return communityItems
        val seen = HashSet<String>()
        val merged = ArrayList<MovieArtwork>(aniZipItems.size + tenraiItems.size + communityItems.size)
        for (item in aniZipItems) {
            val key = item.image?.trim()?.lowercase()
            if (key == null || seen.add(key)) merged.add(item)
        }
        for (item in tenraiItems) {
            val key = item.image?.trim()?.lowercase()
            if (key == null || seen.add(key)) merged.add(item)
        }
        for (item in communityItems) {
            val key = item.image?.trim()?.lowercase()
            if (key == null || seen.add(key)) merged.add(item)
        }
        return merged
    }

    companion object {
        fun factory(
            movieId: String,
            kind: ArtworkGalleryKind,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    ArtworkGalleryViewModel(movieId, kind)
                }
            }
    }
}
