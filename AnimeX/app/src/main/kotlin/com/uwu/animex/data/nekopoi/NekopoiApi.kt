package com.uwu.animex.data.nekopoi

import android.os.SystemClock
import android.util.Log
import androidx.core.text.HtmlCompat
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.network.ApiException
import com.uwu.animex.core.network.DohDns
import com.uwu.animex.core.security.NativeCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.Collections
import java.util.Locale
import java.util.concurrent.TimeUnit

object NekopoiApi {
    private data class CacheEntry<T>(
        val value: T,
        val at: Long,
    )

    private fun <T> lruMap(maxEntries: Int): MutableMap<String, CacheEntry<T>> =
        Collections.synchronizedMap(
            object : LinkedHashMap<String, CacheEntry<T>>(16, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry<T>>?): Boolean =
                    size > maxEntries
            },
        )

    private val CATEGORY_ID_MAP: Map<String, String> =
        mapOf(
            "jav cosplay" to "1",
            "hentai" to "2",
            "jav" to "4",
            "3d hentai" to "81",
            "2d animation" to "682",
        )

    val DEFAULT_CATEGORIES: List<String> =
        listOf("Hentai", "3D Hentai", "JAV", "JAV Cosplay", "2D Animation")

    fun resolveCategoryParam(category: String): String {
        val trimmed = category.trim()
        return CATEGORY_ID_MAP[trimmed.lowercase(Locale.ROOT)] ?: trimmed
    }

    private val recentCache = lruMap<NekopoiRecent>(maxEntries = 4)
    private val pageCache = lruMap<NekopoiPage>(maxEntries = 48)
    private val genreCache = lruMap<List<NekopoiGenre>>(maxEntries = 4)
    private val postCache = lruMap<NekopoiPostDetail>(maxEntries = 64)
    private val seriesCache = lruMap<NekopoiSeriesDetail>(maxEntries = 64)

    private val baseUrl: String by lazy { NativeCore.path(NativeCore.NEKOPOI_BASE_URL).trim() }
    private val apiToken: String by lazy { NativeCore.path(NativeCore.NEKOPOI_TOKEN).trim() }
    private val apiSignature: String by lazy { NativeCore.path(NativeCore.NEKOPOI_SIGNATURE).trim() }
    private val appBuildCode: String by lazy { NativeCore.path(NativeCore.NEKOPOI_BUILD_CODE).trim() }

    @Volatile
    private var useSwappedAuth: Boolean = false

    @Volatile
    private var useBrowserUa: Boolean = false

    private val hybridDns =
        object : Dns {
            override fun lookup(hostname: String): List<InetAddress> =
                try {
                    Dns.SYSTEM.lookup(hostname)
                } catch (_: UnknownHostException) {
                    DohDns.lookup(hostname)
                }
        }

    private val client: OkHttpClient by lazy {
        OkHttpClient
            .Builder()
            .dns(hybridDns)
            .connectTimeout(40, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .writeTimeout(40, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private fun buildRequest(
        url: okhttp3.HttpUrl,
        swappedAuth: Boolean,
        browserUa: Boolean,
    ): Request {
        val tokenHeader = if (swappedAuth) apiSignature else apiToken
        val sigHeader = if (swappedAuth) apiToken else apiSignature
        val builder =
            Request
                .Builder()
                .url(url)
                .header("Token", tokenHeader)
                .header("Accept", "application/json")
                .header("AppBuildCode", appBuildCode)
                .header("AppSignature", sigHeader)
                .get()
        if (browserUa) {
            builder.header("User-Agent", NekopoiStreamExtractor.BROWSER_UA)
        }
        return builder.build()
    }

    private fun <T> CacheEntry<T>.isFresh(kind: CacheKind): Boolean {
        val ttl = CachePolicy.ttlMs(kind)
        return ttl == Long.MAX_VALUE || SystemClock.elapsedRealtime() - at < ttl
    }

    fun trimMemory() = clearCache()

    fun clearCache() {
        recentCache.clear()
        pageCache.clear()
        genreCache.clear()
        postCache.clear()
        seriesCache.clear()
    }

    fun peekRecent(): NekopoiRecent? = recentCache["recent"]?.takeIf { it.isFresh(CacheKind.HOME) }?.value

    suspend fun recent(force: Boolean = false): NekopoiRecent {
        if (!force) {
            peekRecent()?.let { return it }
        }
        val obj = getJsonObject("recent")
        val root = obj.obj("data") ?: obj
        val carousel = root.objArray("carousel").mapNotNull { it.toRecentItem(category = null) }
        val sections =
            root.objArray("posts").mapNotNull { sectionObj ->
                val cat = sectionObj.str("category") ?: return@mapNotNull null
                val items = sectionObj.objArray("data").mapNotNull { it.toRecentItem(category = cat) }
                if (items.isEmpty()) null else NekopoiCategorySection(category = cat, items = items)
            }
        val result = NekopoiRecent(carousel = carousel, sections = sections)
        recentCache["recent"] = CacheEntry(result, SystemClock.elapsedRealtime())
        return result
    }

    suspend fun byCategory(
        category: String,
        page: Int = 1,
        force: Boolean = false,
    ): NekopoiPage {
        val key = "cat|$category|$page"
        if (!force) {
            pageCache[key]?.takeIf { it.isFresh(CacheKind.LIST) }?.let { return it.value }
        }
        val categoryParam = resolveCategoryParam(category)
        val obj = getJsonObject("all", listOf("page" to page.toString(), "category" to categoryParam))
        val items =
            obj.objArray("result").mapNotNull { row ->
                val id = row.intVal("id")
                val title = row.str("title") ?: return@mapNotNull null
                if (id <= 0) return@mapNotNull null
                NekopoiItem(
                    id = id,
                    title = cleanHtmlText(title),
                    image = row.str("image"),
                    date = row.str("date"),
                    slug = row.str("slug"),
                    type = "post",
                    category = category,
                )
            }
        val parsed =
            NekopoiPage(
                items = items,
                total = obj.intVal("total", items.size),
                totalPages = obj.intVal("totalPages", 1).coerceAtLeast(1),
            )
        pageCache[key] = CacheEntry(parsed, SystemClock.elapsedRealtime())
        return parsed
    }

    suspend fun index(
        letter: String = "A",
        type: String = "hentai",
        page: Int = 1,
        force: Boolean = false,
    ): NekopoiPage {
        val key = "idx|$letter|$type|$page"
        if (!force) {
            pageCache[key]?.takeIf { it.isFresh(CacheKind.LIST) }?.let { return it.value }
        }
        val obj =
            getJsonObject(
                "listall",
                listOf("letter" to letter, "type" to type, "page" to page.toString()),
            )
        val items =
            obj.objArray("result").mapNotNull { row ->
                val id = row.intVal("id")
                val title = row.str("title") ?: return@mapNotNull null
                if (id <= 0) return@mapNotNull null
                NekopoiItem(
                    id = id,
                    title = cleanHtmlText(title),
                    image = row.str("image"),
                    date = row.str("date"),
                    type = row.str("type") ?: type,
                )
            }
        val parsed =
            NekopoiPage(
                items = items,
                total = obj.intVal("total", items.size),
                totalPages = obj.intVal("totalPages", 1).coerceAtLeast(1),
            )
        pageCache[key] = CacheEntry(parsed, SystemClock.elapsedRealtime())
        return parsed
    }

    suspend fun search(
        query: String,
        page: Int = 1,
        force: Boolean = false,
    ): NekopoiPage {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return NekopoiPage(emptyList(), 0, 1)
        val key = "search|${trimmed.lowercase(Locale.ROOT)}|$page"
        if (!force) {
            pageCache[key]?.takeIf { it.isFresh(CacheKind.SEARCH) }?.let { return it.value }
        }
        val obj = getJsonObject("search", listOf("q" to trimmed, "page" to page.toString()))
        val items =
            obj.objArray("result").mapNotNull { row ->
                val id = row.intVal("id")
                val title = row.str("title") ?: return@mapNotNull null
                if (id <= 0) return@mapNotNull null
                NekopoiItem(
                    id = id,
                    title = cleanHtmlText(title),
                    image = row.str("image"),
                    date = row.str("date"),
                    slug = row.str("slug"),
                    type = row.str("type"),
                )
            }
        val parsed =
            NekopoiPage(
                items = items,
                total = obj.intVal("total", items.size),
                totalPages = obj.intVal("totalPages", 1).coerceAtLeast(1),
            )
        pageCache[key] = CacheEntry(parsed, SystemClock.elapsedRealtime())
        return parsed
    }

    suspend fun genres(force: Boolean = false): List<NekopoiGenre> {
        if (!force) {
            genreCache["genres"]?.takeIf { it.isFresh(CacheKind.STABLE) }?.let { return it.value }
        }
        val obj = getJsonObject("genre")
        val list =
            obj
                .objArray("data")
                .mapNotNull { row ->
                    val id = row.intVal("id")
                    val name = row.str("name") ?: return@mapNotNull null
                    if (id <= 0) return@mapNotNull null
                    NekopoiGenre(
                        id = id,
                        name = cleanHtmlText(name),
                        active = row.boolVal("active", true),
                    )
                }.sortedBy { it.name.lowercase(Locale.ROOT) }
        genreCache["genres"] = CacheEntry(list, SystemClock.elapsedRealtime())
        return list
    }

    suspend fun searchByGenre(
        termIds: List<Int>,
        force: Boolean = false,
    ): NekopoiPage {
        val sorted = termIds.distinct().sorted()
        if (sorted.isEmpty()) return NekopoiPage(emptyList(), 0, 1)
        val key = "genre|${sorted.joinToString(",")}"
        if (!force) {
            pageCache[key]?.takeIf { it.isFresh(CacheKind.LIST) }?.let { return it.value }
        }
        val params = sorted.map { "term" to it.toString() }
        val obj = getJsonObject("searchByGenre", params)
        val items =
            obj.objArray("result").mapNotNull { row ->
                val id = row.intVal("id")
                val title = row.str("title") ?: return@mapNotNull null
                if (id <= 0) return@mapNotNull null
                NekopoiItem(
                    id = id,
                    title = cleanHtmlText(title),
                    image = row.str("image"),
                    date = row.str("date"),
                    slug = row.str("slug"),
                    type = row.str("type"),
                )
            }
        val parsed =
            NekopoiPage(
                items = items,
                total = obj.intVal("total", items.size),
                totalPages = obj.intVal("totalPages", 1).coerceAtLeast(1),
            )
        pageCache[key] = CacheEntry(parsed, SystemClock.elapsedRealtime())
        return parsed
    }

    suspend fun post(
        id: Int,
        force: Boolean = false,
    ): NekopoiPostDetail {
        val key = "post|$id"
        if (!force) {
            postCache[key]?.takeIf { it.isFresh(CacheKind.DETAIL) }?.let { return it.value }
        }
        val obj = getJsonObject("post", listOf("id" to id.toString()))
        val streams =
            obj
                .objArray("stream")
                .mapNotNull { it.str("link") }
                .distinct()
        val downloads =
            obj.objArray("download").mapNotNull { dlObj ->
                val type = dlObj.str("type") ?: return@mapNotNull null
                val links =
                    dlObj.objArray("links").mapNotNull { linkObj ->
                        val link = linkObj.str("link") ?: return@mapNotNull null
                        val name = linkObj.str("name") ?: link
                        NekopoiDownloadLink(name = cleanHtmlText(name), link = link)
                    }
                if (links.isEmpty()) null else NekopoiDownloadGroup(type = cleanHtmlText(type), links = links)
            }
        val seriesRef =
            obj.obj("series")?.let { sObj ->
                val sId = sObj.intVal("id")
                val sTitle = sObj.str("title")
                if (sId > 0 && !sTitle.isNullOrBlank()) {
                    NekopoiSeriesRef(
                        id = sId,
                        title = cleanHtmlText(sTitle),
                        image = sObj.str("image"),
                        content = sObj.str("content")?.let(::cleanHtmlText),
                        genre = sObj.str("genre")?.let(::cleanHtmlText),
                    )
                } else {
                    null
                }
            }
        val detail =
            NekopoiPostDetail(
                id = obj.intVal("id", id),
                title = cleanHtmlText(obj.str("title").orEmpty()),
                slug = obj.str("slug"),
                date = obj.str("date"),
                image = obj.str("image"),
                content = obj.str("content")?.let(::cleanHtmlText),
                note = obj.str("note")?.let(::cleanHtmlText),
                streamNote = obj.str("streamnote")?.let(::cleanHtmlText),
                streams = streams,
                downloads = downloads,
                series = seriesRef,
            )
        postCache[key] = CacheEntry(detail, SystemClock.elapsedRealtime())
        return detail
    }

    suspend fun series(
        id: Int,
        force: Boolean = false,
    ): NekopoiSeriesDetail {
        val key = "series|$id"
        if (!force) {
            seriesCache[key]?.takeIf { it.isFresh(CacheKind.DETAIL) }?.let { return it.value }
        }
        val obj = getJsonObject("series", listOf("id" to id.toString()))
        val meta =
            obj.obj("info_meta")?.let { mObj ->
                val genres =
                    mObj.objArray("genre").mapNotNull { gObj ->
                        val gId = gObj.intVal("term_id")
                        val gName = gObj.str("name") ?: return@mapNotNull null
                        NekopoiGenre(id = gId, name = cleanHtmlText(gName))
                    }
                NekopoiSeriesMeta(
                    aliases = mObj.str("aliases")?.let(::cleanHtmlText),
                    duration = mObj.str("durasi")?.let(::cleanHtmlText),
                    episodeCount = mObj.str("episode")?.let(::cleanHtmlText),
                    producer = mObj.str("produser")?.let(::cleanHtmlText),
                    score = mObj.str("skor")?.let(::cleanHtmlText),
                    status = mObj.str("status")?.let(::cleanHtmlText),
                    aired = mObj.str("tayang")?.let(::cleanHtmlText),
                    genres = genres,
                )
            }
        val episodes =
            obj.objArray("episode").mapNotNull { epObj ->
                val epId = epObj.intVal("id")
                val epTitle = epObj.str("title") ?: return@mapNotNull null
                if (epId <= 0) return@mapNotNull null
                NekopoiSeriesEpisode(
                    id = epId,
                    title = cleanHtmlText(epTitle),
                    date = epObj.str("date"),
                    image = epObj.str("image"),
                    slug = epObj.str("slug"),
                )
            }
        val detail =
            NekopoiSeriesDetail(
                id = obj.intVal("id", id),
                title = cleanHtmlText(obj.str("title").orEmpty()),
                date = obj.str("date"),
                image = obj.str("image"),
                description = obj.str("description")?.let(::cleanHtmlText),
                meta = meta,
                episodes = episodes,
            )
        seriesCache[key] = CacheEntry(detail, SystemClock.elapsedRealtime())
        return detail
    }

    private suspend fun getJsonObject(
        path: String,
        query: List<Pair<String, String>> = emptyList(),
    ): JsonObject =
        withContext(Dispatchers.IO) {
            val base = baseUrl.trimEnd('/') + "/" + path.trimStart('/')
            val urlBuilder = base.toHttpUrl().newBuilder()
            query.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }
            val httpUrl = urlBuilder.build()

            // Try current auth/UA combo first; on HTTP 403, auto-probe swapped Token<->AppSignature and browser UA
            val attempts =
                buildList {
                    add(useSwappedAuth to useBrowserUa)
                    if (!useSwappedAuth) add(true to useBrowserUa) else add(false to useBrowserUa)
                    add(useSwappedAuth to !useBrowserUa)
                    add(!useSwappedAuth to !useBrowserUa)
                }.distinct()

            var lastCode = 0
            var lastDetail = ""

            for ((swapped, browserUa) in attempts) {
                val request = buildRequest(httpUrl, swappedAuth = swapped, browserUa = browserUa)
                client.newCall(request).execute().use { response ->
                    val body = response.body.string()
                    if (response.isSuccessful) {
                        useSwappedAuth = swapped
                        useBrowserUa = browserUa
                        if (body.isBlank()) {
                            throw IOException("Empty response")
                        }
                        val parsed =
                            runCatching { JsonParser.parseString(body) }.getOrNull()
                                ?: throw IOException("Invalid JSON response")
                        if (!parsed.isJsonObject) {
                            throw IOException("Unexpected JSON structure")
                        }
                        return@withContext parsed.asJsonObject
                    }
                    lastCode = response.code
                    lastDetail = extractErrorSnippet(body)
                    Log.w(
                        "NekopoiApi",
                        "GET $path (swapped=$swapped, ua=$browserUa) -> HTTP $lastCode: $lastDetail",
                    )
                    if (response.code != 403) {
                        throw if (lastDetail.isNotBlank()) {
                            ApiException.Remote("HTTP $lastCode: $lastDetail")
                        } else {
                            ApiException.Http(lastCode)
                        }
                    }
                }
            }

            throw if (lastDetail.isNotBlank()) {
                ApiException.Remote("HTTP $lastCode: $lastDetail")
            } else {
                ApiException.Http(lastCode)
            }
        }

    private fun extractErrorSnippet(body: String): String {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return ""
        val jsonMsg =
            runCatching {
                val obj = JsonParser.parseString(trimmed).asJsonObject
                obj.str("message") ?: obj.str("error") ?: obj.str("status")
            }.getOrNull()
        if (!jsonMsg.isNullOrBlank()) return jsonMsg.take(120)
        if ("cloudflare" in trimmed.lowercase(Locale.ROOT) || "just a moment" in trimmed.lowercase(Locale.ROOT)) {
            return "Cloudflare challenge"
        }
        return cleanHtmlText(trimmed).take(120)
    }

    private fun JsonObject.toRecentItem(category: String?): NekopoiItem? {
        val id = intVal("id")
        val title = str("title") ?: return null
        if (id <= 0) return null
        return NekopoiItem(
            id = id,
            title = cleanHtmlText(title),
            image = str("image"),
            description = str("description")?.let(::cleanHtmlText),
            type = "post",
            category = category,
        )
    }

    private fun JsonObject.str(name: String): String? =
        get(name)
            ?.takeIf { it.isJsonPrimitive }
            ?.asString
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }

    private fun JsonObject.intVal(
        name: String,
        default: Int = 0,
    ): Int =
        get(name)?.takeIf { it.isJsonPrimitive }?.let { prim ->
            runCatching { prim.asInt }.getOrNull() ?: prim.asString.trim().toIntOrNull()
        } ?: default

    private fun JsonObject.boolVal(
        name: String,
        default: Boolean = false,
    ): Boolean {
        val elem = get(name)?.takeIf { it.isJsonPrimitive } ?: return default
        return runCatching { elem.asBoolean }.getOrNull()
            ?: when (elem.asString.trim().lowercase(Locale.ROOT)) {
                "1", "true", "yes" -> true
                "0", "false", "no" -> false
                else -> default
            }
    }

    private fun JsonObject.obj(name: String): JsonObject? =
        get(name)?.takeIf { it.isJsonObject }?.asJsonObject

    private fun JsonObject.objArray(name: String): List<JsonObject> {
        val arr: JsonArray = get(name)?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
        return arr.mapNotNull { elem: JsonElement -> elem.takeIf { it.isJsonObject }?.asJsonObject }
    }

    private fun cleanHtmlText(raw: String): String {
        val spanned = HtmlCompat.fromHtml(raw, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
        return spanned
            .replace("\u00A0", " ")
            .replace(Regex("[ \t]+"), " ")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }
}
