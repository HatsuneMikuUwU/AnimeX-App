package com.uwu.animex.data.local.db

import android.content.Context
import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import java.util.concurrent.TimeUnit

object DbMaintenance {
    private val SEARCH_TTL_MS = TimeUnit.DAYS.toMillis(90)
    private val PROGRESS_TTL_MS = TimeUnit.DAYS.toMillis(365)
    private val DISCUSSION_TTL_MS = TimeUnit.DAYS.toMillis(90)
    private const val CUPLIX_KEEP_CLIPS = 500
    private const val CUPLIX_MAX_WATCHED_ROWS = 2_000

    suspend fun run(
        context: Context,
        now: Long = System.currentTimeMillis(),
    ) {
        val db = AnimeDatabase.get(context)
        val dao = db.animeDao()
        val cuplixDao = db.cuplixDao()
        val discussionDao = db.discussionDao()
        db.withTransaction {
            dao.deleteSearchOlderThan(now - SEARCH_TTL_MS)
            dao.deleteProgressOlderThan(now - PROGRESS_TTL_MS)
            dao.trimHistory()
            dao.trimProgress()
            dao.trimSearch()
            cuplixDao.trimClips(CUPLIX_KEEP_CLIPS)
            cuplixDao.pruneWatchedRows(CUPLIX_MAX_WATCHED_ROWS)
            discussionDao.pruneOldDiscussions(now - DISCUSSION_TTL_MS)
            discussionDao.pruneOldComments(now - DISCUSSION_TTL_MS)
        }

        val _ = runCatching {
            db.openHelper.writableDatabase
                .query(SimpleSQLiteQuery("PRAGMA optimize"))
                .close()
        }
        val _ = runCatching {
            db.openHelper.writableDatabase
                .query(
                    SimpleSQLiteQuery("PRAGMA wal_checkpoint(TRUNCATE)"),
                ).close()
        }
    }
}
