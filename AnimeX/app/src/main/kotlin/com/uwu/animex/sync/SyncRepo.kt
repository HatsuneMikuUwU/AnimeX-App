package com.uwu.animex.sync

import com.uwu.animex.core.network.runSuspendCatching

class SyncRepo(
    override val api: SyncAPI,
) : AuthRepo(api) {
    val mainUrl: String get() = api.mainUrl
    val supportedWatchTypes: Set<SyncWatchType> get() = api.supportedWatchTypes

    var requireLibraryRefresh: Boolean
        get() = api.requireLibraryRefresh
        set(value) {
            api.requireLibraryRefresh = value
        }

    suspend fun updateStatus(
        id: String,
        newStatus: SyncStatus,
    ): Result<Boolean> =
        runSuspendCatching {
            withAuth { api.updateStatus(it, id, newStatus) }
        }

    suspend fun removeStatus(id: String): Result<Boolean> =
        runSuspendCatching {
            withAuth { api.removeStatus(it, id) }
        }

    suspend fun status(id: String): Result<SyncStatus?> =
        runSuspendCatching {
            withAuth { api.status(it, id) }
        }

    suspend fun load(id: String): Result<SyncResult?> =
        runSuspendCatching {
            withAuth { api.load(it, id) }
        }

    suspend fun search(query: String): Result<List<SyncSearchResult>?> =
        runSuspendCatching {
            withAuth { api.search(it, query) }
        }

    suspend fun library(): Result<LibraryMetadata?> =
        runSuspendCatching {
            withAuth { api.library(it) }
        }
}
