package com.uwu.animex.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.api.TenraiApi
import com.uwu.animex.data.api.TenraiCatalogBridge
import com.uwu.animex.data.local.TenraiPrefs
import com.uwu.animex.data.model.HomeData
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class HomeViewModel :
    LoadViewModel<HomeData>(
        loader = { force -> loadHome(force) },
        needsRevalidate = { !Api.fetchedThisSession(NativeCore.path(NativeCore.HOME_LIST)) },
        revalidateLoader = { loadHome(force = true) },
    ) {
    init {
        viewModelScope.launch {
            TenraiPrefs.enabled.drop(1).collect {
                refresh(force = true, showIndicator = true)
            }
        }
    }

    companion object {
        private suspend fun loadHome(force: Boolean): HomeData =
            coroutineScope {
                val base = Api.home(force)
                if (!TenraiPrefs.enabled.value) return@coroutineScope base

                val hotJob = async {
                    runSuspendCatching {
                        TenraiCatalogBridge.resolveList(TenraiApi.topAnime("airing", limit = 14, force = force), maxResults = 12)
                    }.getOrDefault(emptyList())
                }
                val newJob = async {
                    runSuspendCatching {
                        TenraiCatalogBridge.resolveList(TenraiApi.seasonNow(limit = 14, force = force), maxResults = 12)
                    }.getOrDefault(emptyList())
                }
                val todayJob = async {
                    runSuspendCatching {
                        val day = TenraiCatalogBridge.todayTenraiFilter()
                        TenraiCatalogBridge.resolveList(
                            TenraiApi.schedules(day = day, limit = 16, force = force),
                            maxResults = 12,
                            applyScheduleDay = true,
                        )
                    }.getOrDefault(emptyList())
                }
                val waitingJob = async {
                    runSuspendCatching {
                        TenraiCatalogBridge.resolveList(TenraiApi.seasonUpcoming(limit = 14, force = force), maxResults = 12)
                    }.getOrDefault(emptyList())
                }
                val popularJob = async {
                    runSuspendCatching {
                        TenraiCatalogBridge.resolveList(TenraiApi.topAnime("bypopularity", limit = 14, force = force), maxResults = 12)
                    }.getOrDefault(emptyList())
                }

                val hot = hotJob.await().ifEmpty { base.hot }
                val newTitles = newJob.await().ifEmpty { base.new }
                val today = todayJob.await().ifEmpty { base.today }
                val waiting = waitingJob.await().ifEmpty { base.waiting }
                val popular = popularJob.await().ifEmpty { base.popular }

                base.copy(
                    hot = hot,
                    new = newTitles,
                    today = today,
                    waiting = waiting,
                    popular = popular,
                )
            }
    }
}
