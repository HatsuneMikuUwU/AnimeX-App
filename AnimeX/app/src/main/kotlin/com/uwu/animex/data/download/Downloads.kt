package com.uwu.animex.data.download

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import com.google.gson.Gson
import com.uwu.animex.R
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.network.UrlSecurity
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.core.storage.PrefKeys
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.service.AnimeDownloadService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.File
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

object Downloads {
    const val CHANNEL_ID = "downloads"
    const val NOTIFICATION_ID = 1001
    private const val MAX_PARALLEL = 2
    private const val UA = "okhttp/4.12.0"

    enum class Status { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED }

    data class Meta(
        val movieId: String? = null,
        val movieTitle: String? = null,
        val epIndex: String? = null,
        val epTitle: String? = null,
        val image: String? = null,
        val quality: String? = null,
        val views: String? = null,
        val favorites: String? = null,
        val clipStartMs: Long? = null,
        val clipEndMs: Long? = null,
    ) {
        val isClip: Boolean get() = clipStartMs != null
    }

    data class Item(
        val id: String,
        val status: Status,
        val percent: Float,
        val bytes: Long,
        val startTimeMs: Long,
        val url: String,
        val meta: Meta,
        val fileUri: String? = null,
        val segDone: Int = 0,
        val error: String? = null,
        val headers: Map<String, String>? = null,
    )

    private class Seg(
        val url: String,
        val keyUri: String?,
        val iv: String?,
        val seq: Long,
    )

    private val gson = Gson()
    private val lock = Any()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = HashMap<String, Job>()

    @Volatile
    private var app: Context? = null
    private var prefs: SharedPreferences? = null

    @Volatile
    private var lastSave = 0L

    private val http =
        NetworkModule.client
            .newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

    private val _items = MutableStateFlow<Map<String, Item>>(emptyMap())
    val items: StateFlow<Map<String, Item>> = _items.asStateFlow()

    private val _folderUri = MutableStateFlow<String?>(null)
    val folderUri: StateFlow<String?> = _folderUri.asStateFlow()

    fun itemFlow(id: String?): Flow<Item?> = _items.map { m -> id?.let { m[it] } }.distinctUntilChanged()

    @Synchronized
    fun init(context: Context) {
        if (app != null) return
        val c = context.applicationContext
        app = c
        val p = c.getSharedPreferences(PrefKeys.Downloads.FILE, Context.MODE_PRIVATE)
        prefs = p
        _folderUri.value = p.getString(PrefKeys.Downloads.FOLDER, null)
        val loaded =
            runCatching {
                gson.fromJson(p.getString(PrefKeys.Downloads.ITEMS, null), Array<Item>::class.java)?.toList()
            }.getOrNull().orEmpty()
        _items.value =
            loaded.associate {
                it.id to if (it.status == Status.DOWNLOADING) it.copy(status = Status.QUEUED) else it
            }
        scope.launch {
            _items.value.values.filter { it.status == Status.COMPLETED }.forEach { d ->
                val exists =
                    d.fileUri?.let {
                        runCatching { DocumentFile.fromSingleUri(c, Uri.parse(it))?.exists() == true }.getOrDefault(
                            false,
                        )
                    } ?: false
                if (!exists) _items.update { it - d.id }
            }
            persist()
            pump()
        }
    }

    fun setFolder(
        context: Context,
        uri: Uri,
    ) {
        val _ = runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        prefs?.edit()?.putString(PrefKeys.Downloads.FOLDER, uri.toString())?.apply()
        _folderUri.value = uri.toString()
    }

    fun item(id: String?): Item? = _items.value[id ?: return null]

    fun completedUrl(id: String?): String? = item(id)?.takeIf { it.status == Status.COMPLETED }?.fileUri

    fun enqueue(
        context: Context,
        epId: String,
        url: String,
        meta: Meta,
        headers: Map<String, String> = emptyMap(),
    ) {
        if (app == null) init(context)
        val staleJob: Job?
        synchronized(lock) {
            val existing = _items.value[epId]
            val sameUrl = existing?.url == url
            staleJob = if (existing != null && !sameUrl) jobs.remove(epId) else null
            val old = existing?.takeIf { sameUrl }
            val next =
                old?.copy(
                    status = Status.QUEUED,
                    error = null,
                    headers = headers.takeIf { it.isNotEmpty() } ?: old.headers,
                )
                    ?: Item(
                        id = epId,
                        status = Status.QUEUED,
                        percent = 0f,
                        bytes = 0L,
                        startTimeMs = System.currentTimeMillis(),
                        url = url,
                        meta = meta,
                        headers = headers.takeIf { it.isNotEmpty() },
                    )
            _items.update { it + (epId to next) }
        }
        staleJob?.cancel()
        persist()
        pump()
    }

    fun pause(
        context: Context,
        id: String,
    ) {
        update(id, save = true) {
            if (it.status == Status.QUEUED || it.status == Status.DOWNLOADING) it.copy(status = Status.PAUSED) else it
        }
        synchronized(lock) { jobs[id] }?.cancel()
        pump()
    }

    fun pauseAll() {
        val ids =
            synchronized(lock) {
                _items.value.values
                    .filter { it.status == Status.QUEUED || it.status == Status.DOWNLOADING }
                    .map { it.id }
            }
        ids.forEach { id ->
            update(id, save = true) { it.copy(status = Status.PAUSED) }
            synchronized(lock) { jobs[id] }?.cancel()
        }
    }

    fun resume(
        context: Context,
        id: String,
    ) = requeue(id)

    fun retry(
        context: Context,
        id: String,
    ) = requeue(id)

    private fun requeue(id: String) {
        update(id, save = true) {
            if (it.status == Status.PAUSED || it.status == Status.FAILED) {
                it.copy(status = Status.QUEUED, error = null)
            } else {
                it
            }
        }
        pump()
    }

    fun remove(
        context: Context,
        id: String,
    ) {
        val appCtx = context.applicationContext
        val item: Item?
        val job: Job?
        synchronized(lock) {
            item = _items.value[id]
            job = jobs[id]
            _items.update { it - id }
        }
        persist()
        job?.cancel()
        scope.launch {
            job?.join()
            item?.fileUri?.let { val _ = runCatching { DocumentFile.fromSingleUri(appCtx, Uri.parse(it))?.delete() } }
            pump()
        }
    }

    private fun update(
        id: String,
        save: Boolean = false,
        block: (Item) -> Item,
    ) {
        synchronized(lock) {
            if (_items.value[id] == null) return
            _items.update { m ->
                val cur = m[id]
                if (cur == null) m else m + (id to block(cur))
            }
        }
        if (save) persist()
    }

    private fun persist() {
        lastSave = System.currentTimeMillis()
        prefs?.edit()?.putString(PrefKeys.Downloads.ITEMS, gson.toJson(_items.value.values.toList()))?.apply()
    }

    private fun progress(
        id: String,
        bytes: Long,
        percent: Float,
        segDone: Int? = null,
    ) {
        update(id) { it.copy(bytes = bytes, percent = percent, segDone = segDone ?: it.segDone) }
        if (segDone != null || System.currentTimeMillis() - lastSave > 2000) persist()
    }

    private fun pump() {
        val c = app ?: return
        var started = false
        synchronized(lock) {
            val free = MAX_PARALLEL - jobs.size
            if (free <= 0) return@synchronized
            val next =
                _items.value.values
                    .filter { it.status == Status.QUEUED && it.id !in jobs }
                    .sortedBy { it.startTimeMs }
                    .take(free)
            next.forEach { item ->
                _items.update { it + (item.id to item.copy(status = Status.DOWNLOADING, error = null)) }
                val expectedUrl = item.url
                val job = scope.launch(start = CoroutineStart.LAZY) { run(c, item.id, expectedUrl) }
                jobs[item.id] = job
                job.invokeOnCompletion {
                    synchronized(lock) {
                        if (jobs[item.id] === job) jobs.remove(item.id)
                    }
                    pump()
                }
                job.start()
                started = true
            }
        }
        if (started) {
            persist()
            try {
                ContextCompat.startForegroundService(c, Intent(c, AnimeDownloadService::class.java))
            } catch (e: IllegalStateException) {
            } catch (e: SecurityException) {
            }
        }
    }

    private suspend fun run(
        ctx: Context,
        id: String,
        expectedUrl: String,
    ) {
        try {
            val tree = _folderUri.value ?: error(AppStrings.get(R.string.str_you_haven_t_selected_a_download))
            val root = DocumentFile.fromTreeUri(ctx, Uri.parse(tree))
            if (root == null ||
                !root.canWrite()
            ) {
                error(AppStrings.get(R.string.str_download_folder_is_inaccessible_please_choose))
            }
            val item = _items.value[id]?.takeIf { it.url == expectedUrl } ?: return
            when {
                item.meta.isClip -> clip(ctx, id, root)
                ".m3u8" in item.url.lowercase() -> hls(ctx, id, root)
                else -> progressive(ctx, id, root)
            }
            update(id, save = true) { cur ->
                if (cur.url == expectedUrl) {
                    cur.copy(status = Status.COMPLETED, percent = 100f, error = null)
                } else {
                    cur
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            update(id, save = true) { cur ->
                if (cur.url == expectedUrl) {
                    cur.copy(status = Status.FAILED, error = e.toUserMessage())
                } else {
                    cur
                }
            }
        }
    }

    private fun baseName(item: Item): String {
        val raw =
            if (item.meta.isClip) {
                val tag = item.id.takeLast(6)
                "${item.meta.movieTitle.orEmpty()} - Cuplix ${item.meta.epIndex.orEmpty()} $tag".trim()
            } else {
                "${item.meta.movieTitle.orEmpty()} - Ep ${item.meta.epIndex.orEmpty()}".trim()
            }
        val clean = raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        return clean.ifBlank { item.id }
    }

    private fun openStreamForWrite(
        ctx: Context,
        uri: Uri,
        append: Boolean,
    ): OutputStream {
        val resolver = ctx.contentResolver
        if (!append) {
            return resolver.openOutputStream(uri, "wt")
                ?: resolver.openOutputStream(uri)
                ?: error(AppStrings.get(R.string.str_cannot_write_to_download_folder))
        }
        runCatching { resolver.openOutputStream(uri, "wa") }.getOrNull()?.let { return it }
        val pfd =
            resolver.openFileDescriptor(uri, "rw")
                ?: error(AppStrings.get(R.string.str_cannot_write_to_download_folder))
        return try {
            ParcelFileDescriptor.AutoCloseOutputStream(pfd).also { stream ->
                stream.channel.position(stream.channel.size())
            }
        } catch (e: Exception) {
            val _ = runCatching { pfd.close() }
            throw e
        }
    }

    private fun docFor(
        ctx: Context,
        root: DocumentFile,
        item: Item,
        mime: String,
    ): Pair<DocumentFile, Boolean> {
        val existing =
            item.fileUri
                ?.let { DocumentFile.fromSingleUri(ctx, Uri.parse(it)) }
                ?.takeIf { it.exists() }
        if (existing != null) return existing to false
        val created =
            root.createFile(mime, baseName(item))
                ?: error(AppStrings.get(R.string.str_cannot_create_file_in_download_folder))
        update(item.id, save = true) { it.copy(fileUri = created.uri.toString(), segDone = 0, bytes = 0L) }
        return created to true
    }

    private fun Job.guarded(
        call: Call,
        block: () -> Unit,
    ) {
        val handle = invokeOnCompletion { call.cancel() }
        try {
            block()
        } finally {
            handle.dispose()
        }
    }

    private fun request(
        url: String,
        range: String? = null,
        headers: Map<String, String>? = null,
    ): Request =
        Request
            .Builder()
            .url(UrlSecurity.secure(url))
            .header("User-Agent", UA)
            .apply {
                headers?.forEach { (k, v) -> header(k, v) }
                if (range != null) header("Range", range)
            }.build()

    private suspend fun progressive(
        ctx: Context,
        id: String,
        root: DocumentFile,
    ) {
        val job = currentCoroutineContext().job
        val item = _items.value[id] ?: return
        val (doc, fresh) = docFor(ctx, root, item, "video/mp4")
        var have = if (fresh) 0L else doc.length()
        var allowRangeRetry = have > 0L
        while (true) {
            var retryFull = false
            val call = http.newCall(request(item.url, if (have > 0) "bytes=$have-" else null, item.headers))
            job.guarded(call) {
                call.execute().use { resp ->
                    if (resp.code == 416 && allowRangeRetry) {
                        allowRangeRetry = false
                        have = 0L
                        retryFull = true
                        return@use
                    }
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val partial = resp.code == 206 && have > 0L
                    val start = if (partial) have else 0L
                    val len = resp.body.contentLength()
                    val total = if (len > 0) start + len else -1L
                    val out = openStreamForWrite(ctx, doc.uri, append = partial)
                    out.use { o ->
                        val input = resp.body.byteStream()
                        val buf = ByteArray(64 * 1024)
                        var written = start
                        var lastUi = 0L
                        while (true) {
                            job.ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            o.write(buf, 0, n)
                            written += n
                            val now = System.currentTimeMillis()
                            if (now - lastUi > 500) {
                                lastUi = now
                                progress(id, written, if (total > 0) written * 100f / total else -1f)
                            }
                        }
                        o.flush()
                        progress(id, written, if (total > 0) written * 100f / total else -1f)
                        if (total > 0 && written < total) error(AppStrings.get(R.string.str_download_interrupted))
                    }
                }
            }
            if (!retryFull) break
        }
    }

    private suspend fun clip(
        ctx: Context,
        id: String,
        root: DocumentFile,
    ) {
        val item = _items.value[id] ?: return
        val start = item.meta.clipStartMs ?: 0L
        val end = item.meta.clipEndMs?.takeIf { it > start }
            ?: error(AppStrings.get(R.string.str_download_interrupted))
        val temp = File(ctx.cacheDir, "cuplix_${id.replace(Regex("[^A-Za-z0-9]"), "_")}.mp4")
        try {
            CuplixClipExport.export(ctx, item.url, start, end, temp, headers = item.headers) { percent ->
                withContext(Dispatchers.IO) {
                    progress(id, temp.length(), percent * 0.95f)
                }
            }
            val (doc, _) = docFor(ctx, root, item, "video/mp4")
            val out = openStreamForWrite(ctx, doc.uri, append = false)
            out.use { o -> temp.inputStream().use { it.copyTo(o, 64 * 1024) } }
            progress(id, temp.length(), 100f)
        } finally {
            temp.delete()
        }
    }

    private fun resolve(
        base: String,
        ref: String,
    ): String = base.toHttpUrl().resolve(ref)?.toString() ?: error(AppStrings.get(R.string.str_invalid_playlist_url))

    private fun fetchBytes(
        job: Job,
        url: String,
        headers: Map<String, String>? = null,
    ): ByteArray {
        var last: Exception? = null
        repeat(3) {
            job.ensureActive()
            try {
                val call = http.newCall(request(url, headers = headers))
                var data: ByteArray? = null
                job.guarded(call) {
                    call.execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code}")
                        data = resp.body.bytes()
                    }
                }
                return data ?: ByteArray(0)
            } catch (e: Exception) {
                job.ensureActive()
                last = e
            }
        }
        throw last ?: IllegalStateException(AppStrings.get(R.string.str_failed_to_download_segment))
    }

    private suspend fun hls(
        ctx: Context,
        id: String,
        root: DocumentFile,
    ) {
        val job = currentCoroutineContext().job
        val item = _items.value[id] ?: return
        val hdr = item.headers
        var playlistUrl = item.url
        var text = String(fetchBytes(job, playlistUrl, hdr))

        if ("#EXT-X-STREAM-INF" in text) {
            val lines = text.lines().map { it.trim() }
            var bestBw = -1L
            var bestUrl: String? = null
            lines.forEachIndexed { i, l ->
                if (l.startsWith("#EXT-X-STREAM-INF")) {
                    val bw = hlsAttribute(l, "BANDWIDTH")?.toLongOrNull() ?: 0L
                    val u = lines.drop(i + 1).firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                    if (u != null && bw > bestBw) {
                        bestBw = bw
                        bestUrl = u
                    }
                }
            }
            playlistUrl = resolve(playlistUrl, bestUrl ?: error(AppStrings.get(R.string.str_invalid_playlist)))
            text = String(fetchBytes(job, playlistUrl, hdr))
        }

        var seq = 0L
        var keyUri: String? = null
        var keyIv: String? = null
        var mapUri: String? = null
        var ended = false
        val segs = ArrayList<Seg>()
        for (raw in text.lines()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") ->
                    seq = line.substringAfter(':').trim().toLongOrNull() ?: 0L
                line.startsWith("#EXT-X-KEY:") -> {
                    when (val method = hlsAttribute(line, "METHOD")) {
                        "NONE", null -> {
                            keyUri = null
                            keyIv = null
                        }
                        "AES-128" -> {
                            keyUri = hlsAttribute(line, "URI")?.let { resolve(playlistUrl, it) }
                            keyIv = hlsAttribute(line, "IV")
                        }
                        else -> error(AppStrings.get(R.string.fmt_encryption_is_not_supported_yet, method))
                    }
                }
                line.startsWith("#EXT-X-MAP:") ->
                    mapUri = hlsAttribute(line, "URI")?.let { resolve(playlistUrl, it) }
                line.startsWith(
                    "#EXT-X-BYTERANGE",
                ) -> error(AppStrings.get(R.string.str_byte_range_playlists_are_not_supported))
                line.startsWith("#EXT-X-ENDLIST") -> ended = true
                line.isNotEmpty() && !line.startsWith("#") ->
                    segs += Seg(resolve(playlistUrl, line), keyUri, keyIv, seq + segs.size)
            }
        }
        if (!ended) error(AppStrings.get(R.string.str_live_streams_cannot_be_downloaded))
        if (segs.isEmpty()) error(AppStrings.get(R.string.str_empty_playlist))

        val (doc, fresh) =
            if (mapUri != null) {
                docFor(ctx, root, item, "video/mp4")
            } else {
                docFor(ctx, root, item, "video/mp2t")
            }
        val startIdx = if (fresh) 0 else (_items.value[id]?.segDone ?: 0).coerceIn(0, segs.size)
        var written = if (startIdx == 0) 0L else _items.value[id]?.bytes ?: 0L
        val keys = HashMap<String, ByteArray>()

        val out = openStreamForWrite(ctx, doc.uri, append = startIdx > 0)
        out.use { o ->
            if (startIdx == 0 && mapUri != null) {
                val init = fetchBytes(job, mapUri, hdr)
                o.write(init)
                written += init.size
            }
            for (i in startIdx until segs.size) {
                job.ensureActive()
                val s = segs[i]
                var data = fetchBytes(job, s.url, hdr)
                if (s.keyUri != null) {
                    val key = keys.getOrPut(s.keyUri) { fetchBytes(job, s.keyUri, hdr) }
                    val iv =
                        s.iv
                            ?.trim()
                            ?.removePrefix("0x")
                            ?.removePrefix("0X")
                            ?.let { hex ->
                                runCatching {
                                    val padded = hex.takeLast(32).padStart(32, '0')
                                    ByteArray(16) { idx -> padded.substring(idx * 2, idx * 2 + 2).toInt(16).toByte() }
                                }.getOrNull()
                            } ?: ByteArray(16).also { b ->
                            var v = s.seq
                            for (k in 15 downTo 8) {
                                b[k] = (v and 0xFF).toByte()
                                v = v shr 8
                            }
                        }
                    val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                    cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
                    data = cipher.doFinal(data)
                }
                o.write(data)
                o.flush()
                written += data.size
                progress(id, written, (i + 1) * 100f / segs.size, segDone = i + 1)
            }
        }
    }
}
