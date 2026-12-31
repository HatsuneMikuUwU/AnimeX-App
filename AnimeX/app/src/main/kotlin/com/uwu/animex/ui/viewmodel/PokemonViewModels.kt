package com.uwu.animex.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.uwu.animex.R
import com.uwu.animex.core.cache.UserDiskCache
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.BattleBannedPokemon
import com.uwu.animex.data.user.BattleHistoryEntry
import com.uwu.animex.data.user.BattleInfo
import com.uwu.animex.data.user.BattlePhase
import com.uwu.animex.data.user.BattlePokemon
import com.uwu.animex.data.user.BattleRankEntry
import com.uwu.animex.data.user.BattleRealtimeClient
import com.uwu.animex.data.user.BattleRealtimeState
import com.uwu.animex.data.user.BattleSliderItem
import com.uwu.animex.data.user.CoinPackage
import com.uwu.animex.data.user.PokemonBagData
import com.uwu.animex.data.user.PokemonShopData
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserApiCore
import com.uwu.animex.data.user.UserSession
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

class PokemonBattleArenaViewModel(
    roomId: String,
    mode: String,
) : ViewModel() {
    val client = BattleRealtimeClient(roomId = roomId, mode = mode)
    val state: StateFlow<BattleRealtimeState> = client.state

    init {
        viewModelScope.launch {
            if (UserSession.needsTokenRefresh()) {
                val _ = runSuspendCatching { UserApiCore.refreshAccessToken() }
            }
            client.connect()
        }
        viewModelScope.launch {
            state
                .map { it.phase }
                .distinctUntilChanged()
                .collectLatest { phase ->
                    if (phase == BattlePhase.BATTLING) {
                        while (true) {
                            delay(5_000L)
                            client.sendPing()
                        }
                    }
                }
        }
    }

    override fun onCleared() {
        client.disconnect()
    }

    companion object {
        fun factory(
            roomId: String,
            mode: String,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    PokemonBattleArenaViewModel(roomId = roomId, mode = mode) as T
            }
    }
}

@Immutable
data class PokemonBattleRealtimeState(
    val info: BattleInfo? = null,
    val pokemonList: List<BattlePokemon> = emptyList(),
    val sliders: List<BattleSliderItem> = emptyList(),
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
)

class PokemonBattleViewModel : ViewModel() {
    private val myId = UserSession.userId()
    private val _ui: MutableStateFlow<PokemonBattleRealtimeState>
    val ui: StateFlow<PokemonBattleRealtimeState>

    init {
        val initialInfo = UserDiskCache.peekBattleInfo(myId)
        val initialPokemon = UserDiskCache.peekBattlePokemonList(myId)
        val initialSliders = UserDiskCache.peekBattleSliders()
        _ui =
            MutableStateFlow(
                PokemonBattleRealtimeState(
                    info = initialInfo,
                    pokemonList = initialPokemon ?: emptyList(),
                    sliders = initialSliders ?: emptyList(),
                    loading = initialInfo == null,
                ),
            )
        ui = _ui.asStateFlow()
        load(isPullRefresh = false)
    }

    fun load(
        isPullRefresh: Boolean = false,
        forceRefresh: Boolean = isPullRefresh,
    ) {
        viewModelScope.launch {
            _ui.update { cur ->
                cur.copy(
                    refreshing = if (isPullRefresh) true else cur.refreshing,
                    loading = if (!isPullRefresh && cur.info == null) true else cur.loading,
                    error = null,
                )
            }
            if (!forceRefresh && _ui.value.info == null) {
                UserDiskCache.readStaleBattleInfo(myId)?.let { stale ->
                    _ui.update { it.copy(info = stale, loading = false) }
                }
                UserDiskCache.readStaleBattlePokemonList(myId)?.let { stale ->
                    _ui.update { it.copy(pokemonList = stale) }
                }
                if (_ui.value.sliders.isEmpty()) {
                    UserDiskCache.readStaleBattleSliders()?.let { stale ->
                        _ui.update { it.copy(sliders = stale) }
                    }
                }
            }
            val infoDeferred = async { runSuspendCatching { UserApi.battleInfo(forceRefresh = forceRefresh) } }
            val listDeferred = async { runSuspendCatching { UserApi.battlePokemonList(forceRefresh = forceRefresh) } }
            val sliderDeferred = async { runSuspendCatching { UserApi.battleSliders(forceRefresh = forceRefresh) } }
            infoDeferred
                .await()
                .onSuccess { v -> _ui.update { it.copy(info = v) } }
                .onFailure { e -> _ui.update { if (it.info == null) it.copy(error = e.message) else it } }
            listDeferred
                .await()
                .onSuccess { v -> _ui.update { it.copy(pokemonList = v) } }
            sliderDeferred
                .await()
                .onSuccess { v -> _ui.update { it.copy(sliders = v) } }
            _ui.update { it.copy(loading = false, refreshing = false) }
        }
    }
}

@Immutable
data class PokemonBattleCollectionUiState(
    val pokemonList: List<BattlePokemon> = emptyList(),
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
)

class PokemonBattleCollectionViewModel : ViewModel() {
    private val myId = UserSession.userId()
    private val _ui: MutableStateFlow<PokemonBattleCollectionUiState>
    val ui: StateFlow<PokemonBattleCollectionUiState>

    init {
        val initialList = UserDiskCache.peekBattlePokemonList(myId)
        _ui =
            MutableStateFlow(
                PokemonBattleCollectionUiState(
                    pokemonList = initialList ?: emptyList(),
                    loading = initialList == null,
                ),
            )
        ui = _ui.asStateFlow()
        load(isPullRefresh = false)
    }

    fun load(
        isPullRefresh: Boolean = false,
        forceRefresh: Boolean = isPullRefresh,
    ) {
        viewModelScope.launch {
            _ui.update { cur ->
                cur.copy(
                    refreshing = if (isPullRefresh) true else cur.refreshing,
                    loading = if (!isPullRefresh && cur.pokemonList.isEmpty()) true else cur.loading,
                    error = null,
                )
            }
            if (!forceRefresh && _ui.value.pokemonList.isEmpty()) {
                UserDiskCache.readStaleBattlePokemonList(myId)?.takeIf { it.isNotEmpty() }?.let { stale ->
                    _ui.update { it.copy(pokemonList = stale, loading = false) }
                }
            }
            runSuspendCatching { UserApi.battlePokemonList(forceRefresh = forceRefresh) }
                .onSuccess { list -> _ui.update { it.copy(pokemonList = list) } }
                .onFailure { e -> _ui.update { if (it.pokemonList.isEmpty()) it.copy(error = e.message) else it } }
            _ui.update { it.copy(loading = false, refreshing = false) }
        }
    }
}

@Immutable
data class PokemonBattleRankUiState(
    val rankList: List<BattleRankEntry> = emptyList(),
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
)

class PokemonBattleRankViewModel : ViewModel() {
    private val myId = UserSession.userId()
    private val _ui: MutableStateFlow<PokemonBattleRankUiState>
    val ui: StateFlow<PokemonBattleRankUiState>

    init {
        val initialRank = UserDiskCache.peekBattleRankList(myId)
        _ui =
            MutableStateFlow(
                PokemonBattleRankUiState(
                    rankList = initialRank ?: emptyList(),
                    loading = initialRank == null,
                ),
            )
        ui = _ui.asStateFlow()
        load(isPullRefresh = false)
    }

    fun load(isPullRefresh: Boolean = false) {
        viewModelScope.launch {
            _ui.update { cur ->
                cur.copy(
                    refreshing = if (isPullRefresh) true else cur.refreshing,
                    loading = if (!isPullRefresh && cur.rankList.isEmpty()) true else cur.loading,
                    error = null,
                )
            }
            if (!isPullRefresh && _ui.value.rankList.isEmpty()) {
                UserDiskCache.readStaleBattleRankList(myId)?.takeIf { it.isNotEmpty() }?.let { stale ->
                    _ui.update { it.copy(rankList = stale, loading = false) }
                }
            }
            runSuspendCatching { UserApi.battleRankList(forceRefresh = isPullRefresh) }
                .onSuccess { list -> _ui.update { it.copy(rankList = list) } }
                .onFailure { e -> _ui.update { if (it.rankList.isEmpty()) it.copy(error = e.message) else it } }
            _ui.update { it.copy(loading = false, refreshing = false) }
        }
    }
}

@Immutable
data class PokemonBattleHistoryUiState(
    val historyList: List<BattleHistoryEntry> = emptyList(),
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
)

class PokemonBattleHistoryViewModel : ViewModel() {
    private val myId = UserSession.userId()
    private val _ui: MutableStateFlow<PokemonBattleHistoryUiState>
    val ui: StateFlow<PokemonBattleHistoryUiState>

    init {
        val initialHistory = UserDiskCache.peekBattleHistory(myId)
        _ui =
            MutableStateFlow(
                PokemonBattleHistoryUiState(
                    historyList = initialHistory ?: emptyList(),
                    loading = initialHistory == null,
                ),
            )
        ui = _ui.asStateFlow()
        load(isPullRefresh = false)
    }

    fun load(isPullRefresh: Boolean = false) {
        viewModelScope.launch {
            _ui.update { cur ->
                cur.copy(
                    refreshing = if (isPullRefresh) true else cur.refreshing,
                    loading = if (!isPullRefresh && cur.historyList.isEmpty()) true else cur.loading,
                    error = null,
                )
            }
            if (!isPullRefresh && _ui.value.historyList.isEmpty()) {
                UserDiskCache.readStaleBattleHistory(myId)?.takeIf { it.isNotEmpty() }?.let { stale ->
                    _ui.update { it.copy(historyList = stale, loading = false) }
                }
            }
            runSuspendCatching { UserApi.battleHistory(forceRefresh = isPullRefresh) }
                .onSuccess { list -> _ui.update { it.copy(historyList = list) } }
                .onFailure { e -> _ui.update { if (it.historyList.isEmpty()) it.copy(error = e.message) else it } }
            _ui.update { it.copy(loading = false, refreshing = false) }
        }
    }
}

@Immutable
data class PokemonBattleBannedUiState(
    val nowBanned: List<BattleBannedPokemon> = emptyList(),
    val nextBanned: List<BattleBannedPokemon> = emptyList(),
    val candidates: List<BattleBannedPokemon> = emptyList(),
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val currentPage: Int = 1,
    val error: String? = null,
)

class PokemonBattleBannedViewModel : ViewModel() {
    private val _ui: MutableStateFlow<PokemonBattleBannedUiState>
    val ui: StateFlow<PokemonBattleBannedUiState>

    init {
        val initialNow = UserDiskCache.peekBattleBanned("now")
        val initialNext = UserDiskCache.peekBattleBanned("next")
        val initialCandidates = UserDiskCache.peekBattleBanned("list_p1")
        _ui =
            MutableStateFlow(
                PokemonBattleBannedUiState(
                    nowBanned = initialNow ?: emptyList(),
                    nextBanned = initialNext ?: emptyList(),
                    candidates = initialCandidates ?: emptyList(),
                    loading = initialNow == null && initialNext == null && initialCandidates == null,
                ),
            )
        ui = _ui.asStateFlow()
        load(isPullRefresh = false)
    }

    fun load(
        isPullRefresh: Boolean = false,
        forceRefresh: Boolean = isPullRefresh,
    ) {
        viewModelScope.launch {
            val cur = _ui.value
            val hasData = cur.nowBanned.isNotEmpty() || cur.nextBanned.isNotEmpty() || cur.candidates.isNotEmpty()
            _ui.update { state ->
                state.copy(
                    refreshing = if (isPullRefresh) true else state.refreshing,
                    loading = if (!isPullRefresh && !hasData) true else state.loading,
                    error = null,
                )
            }
            if (!forceRefresh && !hasData) {
                var restored = false
                UserDiskCache.readStaleBattleBanned("now")?.let { stale ->
                    _ui.update { it.copy(nowBanned = stale) }
                    restored = true
                }
                UserDiskCache.readStaleBattleBanned("next")?.let { stale ->
                    _ui.update { it.copy(nextBanned = stale) }
                    restored = true
                }
                UserDiskCache.readStaleBattleBanned("list_p1")?.let { stale ->
                    _ui.update { it.copy(candidates = stale) }
                    restored = true
                }
                if (restored) _ui.update { it.copy(loading = false) }
            }
            val nowDeferred = async { runSuspendCatching { UserApi.battleBannedNow(forceRefresh = forceRefresh) } }
            val nextDeferred = async { runSuspendCatching { UserApi.battleBannedNext(forceRefresh = forceRefresh) } }
            val listDeferred = async { runSuspendCatching { UserApi.battleBannedList(1, forceRefresh = forceRefresh) } }

            val nowRes = nowDeferred.await()
            val nextRes = nextDeferred.await()
            val listRes = listDeferred.await()

            nowRes.onSuccess { v -> _ui.update { it.copy(nowBanned = v) } }
            nextRes.onSuccess { v -> _ui.update { it.copy(nextBanned = v) } }
            listRes.onSuccess { list ->
                _ui.update {
                    it.copy(
                        candidates = list,
                        currentPage = 1,
                        hasMore = list.isNotEmpty(),
                    )
                }
            }
            if (nowRes.isFailure && nextRes.isFailure && listRes.isFailure) {
                val errMsg = listRes.exceptionOrNull()?.message ?: AppStrings.get(R.string.str_server_returned_error)
                _ui.update { it.copy(error = errMsg) }
            }
            _ui.update { it.copy(loading = false, refreshing = false) }
        }
    }

    fun loadMore() {
        val cur = _ui.value
        if (cur.loading || cur.refreshing || cur.loadingMore || !cur.hasMore) return
        val nextPage = cur.currentPage + 1
        _ui.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            runSuspendCatching { UserApi.battleBannedList(nextPage) }
                .onSuccess { nextItems ->
                    _ui.update { state ->
                        val existingIds = state.candidates.map { it.id }.toHashSet()
                        val uniqueNew = nextItems.filter { existingIds.add(it.id) }
                        if (uniqueNew.isEmpty()) {
                            state.copy(hasMore = false, loadingMore = false)
                        } else {
                            state.copy(
                                candidates = state.candidates + uniqueNew,
                                currentPage = nextPage,
                                loadingMore = false,
                            )
                        }
                    }
                }.onFailure {
                    _ui.update { it.copy(hasMore = false, loadingMore = false) }
                }
        }
    }
}

@Immutable
data class PokemonBagUiState(
    val bag: PokemonBagData = PokemonBagData(),
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
)

class PokemonBagViewModel : ViewModel() {
    private val myId = UserSession.userId()
    private val _ui: MutableStateFlow<PokemonBagUiState>
    val ui: StateFlow<PokemonBagUiState>

    init {
        val initialBag = UserDiskCache.peekPokemonBag(myId)
        _ui =
            MutableStateFlow(
                PokemonBagUiState(
                    bag = initialBag ?: PokemonBagData(),
                    loading = initialBag == null,
                ),
            )
        ui = _ui.asStateFlow()
        load(isPullRefresh = false)
    }

    fun load(
        isPullRefresh: Boolean = false,
        forceRefresh: Boolean = isPullRefresh,
    ) {
        viewModelScope.launch {
            _ui.update { cur ->
                cur.copy(
                    refreshing = if (isPullRefresh) true else cur.refreshing,
                    loading = if (!isPullRefresh && cur.bag.items.isEmpty()) true else cur.loading,
                    error = null,
                )
            }
            if (!forceRefresh &&
                _ui.value.bag.items
                    .isEmpty()
            ) {
                UserDiskCache.readStalePokemonBag(myId)?.takeIf { it.items.isNotEmpty() }?.let { stale ->
                    _ui.update { it.copy(bag = stale, loading = false) }
                }
            }
            runSuspendCatching { UserApi.bagPokemon(forceRefresh = forceRefresh) }
                .onSuccess { v -> _ui.update { it.copy(bag = v) } }
                .onFailure { e -> _ui.update { it.copy(error = e.message) } }
            _ui.update { it.copy(loading = false, refreshing = false) }
        }
    }

    fun setActiveNo(no: String) {
        _ui.update { it.copy(bag = it.bag.copy(activeNo = no)) }
    }
}

@Immutable
data class PokemonShopUiState(
    val shop: PokemonShopData = PokemonShopData(),
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val coinPackages: List<CoinPackage> = emptyList(),
    val coinLoading: Boolean = false,
    val coinError: String? = null,
    val selectedCoinPkgId: String? = null,
)

class PokemonShopViewModel : ViewModel() {
    private val myId = UserSession.userId()
    private val countryCode = Locale.getDefault().country.ifBlank { "ID" }
    private val _ui: MutableStateFlow<PokemonShopUiState>
    val ui: StateFlow<PokemonShopUiState>

    init {
        val initialShop = UserDiskCache.peekPokemonShop(myId)
        val initialCoins = UserDiskCache.peekCoinPackages(countryCode).orEmpty()
        _ui =
            MutableStateFlow(
                PokemonShopUiState(
                    shop = initialShop ?: PokemonShopData(),
                    loading = initialShop == null,
                    coinPackages = initialCoins,
                    selectedCoinPkgId = initialCoins.firstOrNull()?.id,
                ),
            )
        ui = _ui.asStateFlow()
        load(isPullRefresh = false)
    }

    fun load(
        isPullRefresh: Boolean = false,
        forceRefresh: Boolean = isPullRefresh,
    ) {
        viewModelScope.launch {
            _ui.update { cur ->
                cur.copy(
                    refreshing = if (isPullRefresh) true else cur.refreshing,
                    loading = if (!isPullRefresh && cur.shop.items.isEmpty()) true else cur.loading,
                    error = null,
                )
            }
            if (!forceRefresh &&
                _ui.value.shop.items
                    .isEmpty()
            ) {
                UserDiskCache.readStalePokemonShop(myId)?.takeIf { it.items.isNotEmpty() }?.let { stale ->
                    _ui.update { it.copy(shop = stale, loading = false) }
                }
            }
            runSuspendCatching { UserApi.shopPokemon(forceRefresh = forceRefresh) }
                .onSuccess { v -> _ui.update { it.copy(shop = v) } }
                .onFailure { e -> _ui.update { it.copy(error = e.message) } }
            _ui.update { it.copy(loading = false, refreshing = false) }
        }
    }

    fun loadCoinPackages(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _ui.update { cur ->
                cur.copy(
                    coinLoading = if (cur.coinPackages.isEmpty()) true else cur.coinLoading,
                    coinError = null,
                )
            }
            if (!forceRefresh && _ui.value.coinPackages.isEmpty()) {
                UserDiskCache.readStaleCoinPackages(countryCode)?.takeIf { it.isNotEmpty() }?.let { stale ->
                    _ui.update { cur ->
                        val nextSel =
                            if (cur.selectedCoinPkgId == null || stale.none { it.id == cur.selectedCoinPkgId }) {
                                stale.firstOrNull()?.id
                            } else {
                                cur.selectedCoinPkgId
                            }
                        cur.copy(
                            coinPackages = stale,
                            selectedCoinPkgId = nextSel,
                            coinLoading = false,
                        )
                    }
                }
            }
            runSuspendCatching { UserApi.coinPackages(forceRefresh = forceRefresh) }
                .onSuccess { list ->
                    _ui.update { cur ->
                        val nextSel =
                            if (cur.selectedCoinPkgId == null || list.none { it.id == cur.selectedCoinPkgId }) {
                                list.firstOrNull()?.id
                            } else {
                                cur.selectedCoinPkgId
                            }
                        cur.copy(
                            coinPackages = list,
                            selectedCoinPkgId = nextSel,
                        )
                    }
                }.onFailure { err ->
                    _ui.update { cur ->
                        if (cur.coinPackages.isEmpty()) {
                            cur.copy(coinError = err.message ?: AppStrings.get(R.string.str_shop_coin_load_failed))
                        } else {
                            cur
                        }
                    }
                }
            _ui.update { it.copy(coinLoading = false) }
        }
    }

    fun selectCoinPackage(id: String) {
        _ui.update { it.copy(selectedCoinPkgId = id) }
    }
}

@Immutable
data class ProfileOtherPokemonUiState(
    val items: List<BattlePokemon> = emptyList(),
    val page: Int = 1,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val error: String? = null,
)

class ProfileOtherPokemonViewModel(
    private val userId: String,
) : ViewModel() {
    private val myId = UserSession.userId().orEmpty().ifBlank { "0" }
    private val firstPageCacheKey = "other:$myId:${userId.trim()}:1"
    private val _ui: MutableStateFlow<ProfileOtherPokemonUiState>
    val ui: StateFlow<ProfileOtherPokemonUiState>

    init {
        val initialItems = UserDiskCache.peekOtherPokemon(firstPageCacheKey)
        _ui =
            MutableStateFlow(
                ProfileOtherPokemonUiState(
                    items = initialItems ?: emptyList(),
                    loading = initialItems == null,
                ),
            )
        ui = _ui.asStateFlow()
        loadFirstPage(isPullRefresh = false)
    }

    fun loadFirstPage(
        isPullRefresh: Boolean = false,
        forceRefresh: Boolean = isPullRefresh,
    ) {
        viewModelScope.launch {
            _ui.update { cur ->
                cur.copy(
                    refreshing = if (isPullRefresh) true else cur.refreshing,
                    loading = if (!isPullRefresh && cur.items.isEmpty()) true else cur.loading,
                    error = null,
                )
            }
            if (!forceRefresh && _ui.value.items.isEmpty()) {
                UserDiskCache.readStaleOtherPokemon(firstPageCacheKey)?.takeIf { it.isNotEmpty() }?.let { stale ->
                    _ui.update { it.copy(items = stale, loading = false) }
                }
            }
            runSuspendCatching {
                UserApi.otherProfilePokemon(targetUserId = userId, page = 1, forceRefresh = forceRefresh)
            }.onSuccess { list ->
                _ui.update {
                    it.copy(
                        items = list,
                        page = 1,
                        hasMore = list.size >= 10,
                    )
                }
            }.onFailure { err ->
                _ui.update { cur ->
                    if (cur.items.isEmpty()) cur.copy(error = err.toUserMessage()) else cur
                }
            }
            _ui.update { it.copy(loading = false, refreshing = false) }
        }
    }

    fun loadNextPage() {
        val cur = _ui.value
        if (cur.loading || cur.refreshing || cur.loadingMore || !cur.hasMore) return
        val nextPage = cur.page + 1
        _ui.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            runSuspendCatching {
                UserApi.otherProfilePokemon(targetUserId = userId, page = nextPage, forceRefresh = false)
            }.onSuccess { more ->
                _ui.update { state ->
                    if (more.isEmpty()) {
                        state.copy(hasMore = false, loadingMore = false)
                    } else {
                        val existing = state.items.map { "${it.id}:${it.no}" }.toSet()
                        val filtered = more.filter { "${it.id}:${it.no}" !in existing }
                        state.copy(
                            items = state.items + filtered,
                            page = nextPage,
                            hasMore = more.size >= 10 && filtered.isNotEmpty(),
                            loadingMore = false,
                        )
                    }
                }
            }.onFailure {
                _ui.update { it.copy(hasMore = false, loadingMore = false) }
            }
        }
    }

    companion object {
        fun factory(userId: String): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ProfileOtherPokemonViewModel(userId = userId) as T
            }
    }
}
