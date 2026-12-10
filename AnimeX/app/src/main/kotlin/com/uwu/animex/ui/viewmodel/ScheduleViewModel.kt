package com.uwu.animex.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.api.TenraiApi
import com.uwu.animex.data.api.TenraiCatalogBridge
import com.uwu.animex.data.local.TenraiPrefs
import com.uwu.animex.data.model.Movie
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class ScheduleViewModel :
    LoadViewModel<List<Movie>>(
        loader = { force -> loadSchedule(force) },
        needsRevalidate = { !Api.fetchedThisSession("schedule/data") },
    ) {
    init {
        viewModelScope.launch {
            TenraiPrefs.enabled.drop(1).collect {
                refresh(force = true, showIndicator = true)
            }
        }
    }

    companion object {
        private val TENRAI_DAYS =
            listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")

        private suspend fun loadSchedule(force: Boolean): List<Movie> {
            if (!TenraiPrefs.enabled.value) {
                return Api.schedule(force)
            }
            val tenraiItems =
                runSuspendCatching {
                    coroutineScope {
                        val allSummaries =
                            TENRAI_DAYS
                                .map { day ->
                                    async {
                                        runSuspendCatching {
                                            TenraiApi.schedules(day = day, limit = 16, force = force)
                                        }.getOrDefault(emptyList())
                                    }
                                }.awaitAll()
                                .flatten()
                                .distinctBy { it.malId }
                        TenraiCatalogBridge.resolveList(
                            summaries = allSummaries,
                            maxResults = 96,
                            applyScheduleDay = true,
                        )
                    }
                }.getOrDefault(emptyList())

            return tenraiItems.ifEmpty { Api.schedule(force) }
        }
    }
}
