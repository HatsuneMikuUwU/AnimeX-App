package com.uwu.animex.data.api

import android.content.Context
import android.text.Html
import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.uwu.animex.core.AppScope
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.JsonDiskCache
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.network.RetryInterceptor
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.news.AnimeNewsHomeFeed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@Keep
@Immutable
enum class AnimeNewsSource(
    val id: String,
    val label: String,
    val feedUrl: String,
) {
    MAL(
        id = "mal",
        label = "MyAnimeList",
        feedUrl = "https://myanimelist.net/rss/news.xml",
    ),
    ANN(
        id = "ann",
        label = "Anime News Network",
        feedUrl = "https://www.animenewsnetwork.com/news/rss.xml?ann-edition=us",
    ),
    CRUNCHYROLL(
        id = "crunchyroll",
        label = "Crunchyroll News",
        feedUrl = "https://cr-news-api-service.prd.crunchyrollsvc.com/v1/en-US/rss",
    ),
    ANIME_CORNER(
        id = "animecorner",
        label = "Anime Corner",
        feedUrl = "https://animecorner.me/feed/",
    ),
}

@Keep
@Immutable
data class AnimeNewsArticle(
    val id: String,
    val title: String,
    val summary: String,
    val url: String,
    val imageUrl: String? = null,
    val sourceId: String,
    val sourceName: String,
    val category: String = "",
    val publishedAtMs: Long = 0L,
)

object AnimeNewsApi {
    private const val CACHE_KEY = "all_news_v1"
    private const val PAGE_SIZE = 30
    private const val MAX_HEAD_CHARS = 48_000
    private const val MAX_ARTICLE_CHARS = 160_000
    private const val SHORT_SUMMARY_THRESHOLD = 180
    private const val SUMMARY_MAX_CHARS = 420
    private const val RSS_TIMEOUT_MS = 6_000L
    private const val ENRICH_TIMEOUT_MS = 4_500L
    private const val STALE_DISK_TTL_MS = 24 * 60 * 60 * 1000L
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val imgSrcRegex =
        Regex("""<img[^>]+src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val metaTagRegex = Regex("""<meta\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val metaKeyRegex =
        Regex("""\b(?:property|name)\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val metaContentRegex =
        Regex("""\bcontent\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val meatContainerRegex =
        Regex("""<div\b[^>]*class\s*=\s*["'][^"']*\bmeat\b[^"']*["'][^>]*>""", RegexOption.IGNORE_CASE)
    private val articleTagRegex = Regex("""<article\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val paragraphRegex = Regex("""<p\b[^>]*>([\s\S]*?)</p>""", RegexOption.IGNORE_CASE)
    private val scriptStyleRegex =
        Regex("""<(script|style|noscript)\b[^>]*>[\s\S]*?</\1>""", RegexOption.IGNORE_CASE)
    private val yoastFooterRegex =
        Regex("""\s*The post\b.+?appeared first on\b.*$""", RegexOption.IGNORE_CASE)
    private val whitespaceRegex = Regex("""\s+""")

    private val dateFormats =
        listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEE, d MMM yyyy HH:mm:ss Z",
            "EEE, d MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
        )

    private val gson = Gson()
    private val listType = object : TypeToken<List<AnimeNewsArticle>>() {}.type
    private val ram =
        TtlCache<String, List<AnimeNewsArticle>>(
            maxEntries = 4,
            ttlMs = { CachePolicy.ttlMs(CacheKind.HOME) },
        )
    private val disk = JsonDiskCache(dirName = "anime_news", maxFiles = 8, gson = gson)
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<List<AnimeNewsArticle>>>()
    private val pageLock = Mutex()

    @Volatile
    private var rawPool: List<AnimeNewsArticle> = emptyList()

    @Volatile
    private var servedCount: Int = 0

    @Volatile
    private var animeCornerPage: Int = 1

    @Volatile
    private var animeCornerExhausted: Boolean = false

    @Volatile
    private var fetchedThisSession: Boolean = false

    @Volatile
    private var cacheGeneration: Int = 0

    private val _articles = MutableStateFlow<List<AnimeNewsArticle>>(emptyList())
    val articles: StateFlow<List<AnimeNewsArticle>> = _articles.asStateFlow()

    private val okHttp by lazy {
        NetworkModule.client
            .newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .apply { interceptors().removeAll { it is RetryInterceptor } }
            .build()
    }

    fun init(context: Context) {
        disk.init(context)
    }

    fun isFresh(): Boolean = ram.get(CACHE_KEY) != null || disk.isFresh(CACHE_KEY, CachePolicy.ttlMs(CacheKind.HOME))

    fun peek(): List<AnimeNewsArticle>? {
        ram.get(CACHE_KEY)?.let {
            if (_articles.value.isEmpty() && it.isNotEmpty()) _articles.value = it
            return it
        }
        val cached = disk.peekAny<List<AnimeNewsArticle>>(CACHE_KEY, listType, STALE_DISK_TTL_MS) ?: return null
        if (disk.isFresh(CACHE_KEY, CachePolicy.ttlMs(CacheKind.HOME))) {
            ram.put(CACHE_KEY, cached)
        }
        if (_articles.value.isEmpty() && cached.isNotEmpty()) _articles.value = cached
        return cached
    }

    fun hasMore(): Boolean = servedCount < rawPool.size || !animeCornerExhausted

    fun trim() {
        disk.trim(STALE_DISK_TTL_MS)
    }

    fun clearCache() {
        cacheGeneration++
        ram.clear()
        disk.clear()
        rawPool = emptyList()
        servedCount = 0
        animeCornerPage = 1
        animeCornerExhausted = false
        fetchedThisSession = false
        _articles.value = emptyList()
        AnimeNewsHomeFeed.clear()
    }

    suspend fun revalidate() {
        if (fetchedThisSession) return
        val _ = runSuspendCatching { load(force = true) }
    }

    suspend fun load(force: Boolean = false): List<AnimeNewsArticle> {
        val ttl = CachePolicy.ttlMs(CacheKind.HOME)
        if (!force) {
            ram.get(CACHE_KEY)?.let {
                if (_articles.value.isEmpty() && it.isNotEmpty()) _articles.value = it
                return it
            }
            if (disk.isFresh(CACHE_KEY, ttl)) {
                disk.readAny<List<AnimeNewsArticle>>(CACHE_KEY, listType, ttl)?.let { cached ->
                    ram.put(CACHE_KEY, cached)
                    if (_articles.value.isEmpty() && cached.isNotEmpty()) _articles.value = cached
                    AnimeNewsHomeFeed.onArticlesUpdated(cached)
                    return cached
                }
            }
        }

        val fresh = CompletableDeferred<List<AnimeNewsArticle>>()
        val existing = inFlight.putIfAbsent(CACHE_KEY, fresh)
        if (existing != null) return existing.await()

        val gen = cacheGeneration
        return try {
            val articles = fetchInitialPage()
            if (articles.isNotEmpty()) {
                fetchedThisSession = true
                ram.put(CACHE_KEY, articles)
                disk.write(CACHE_KEY, articles)
                _articles.value = articles
                AnimeNewsHomeFeed.onArticlesUpdated(articles, replaceList = true)
                scheduleBackgroundEnrich(articles, gen)
            }
            val result = articles.ifEmpty { peek().orEmpty() }
            fresh.complete(result)
            result
        } catch (e: CancellationException) {
            fresh.cancel(e)
            throw e
        } catch (_: Throwable) {
            val fallback = peek().orEmpty()
            fresh.complete(fallback)
            fallback
        } finally {
            val _ = inFlight.remove(CACHE_KEY, fresh)
        }
    }

    suspend fun loadMore(existing: List<AnimeNewsArticle>): Pair<List<AnimeNewsArticle>, Boolean> =
        pageLock.withLock {
            withContext(Dispatchers.IO) {
                val seenUrls = existing.mapTo(HashSet(existing.size)) { it.url }

                if (rawPool.isEmpty()) {
                    val freshPool = fetchAllRssPool()
                    rawPool = freshPool
                    servedCount = 0
                    animeCornerPage = 1
                    animeCornerExhausted = false
                }

                val fromPool = ArrayList<AnimeNewsArticle>(PAGE_SIZE)
                var idx = servedCount
                while (idx < rawPool.size && fromPool.size < PAGE_SIZE) {
                    val candidate = rawPool[idx++]
                    if (seenUrls.add(candidate.url)) {
                        fromPool.add(candidate)
                    }
                }
                servedCount = idx

                val rawBatch =
                    if (fromPool.isNotEmpty()) {
                        fromPool
                    } else if (!animeCornerExhausted) {
                        val nextPage = animeCornerPage + 1
                        val pagedUrl = "${AnimeNewsSource.ANIME_CORNER.feedUrl}?paged=$nextPage"
                        val fetched = fetchRss(AnimeNewsSource.ANIME_CORNER, pagedUrl)
                        val unique = fetched.filter { seenUrls.add(it.url) }
                        if (unique.isEmpty()) {
                            animeCornerExhausted = true
                            emptyList()
                        } else {
                            animeCornerPage = nextPage
                            unique
                        }
                    } else {
                        emptyList()
                    }

                if (rawBatch.isEmpty()) {
                    return@withContext emptyList<AnimeNewsArticle>() to hasMore()
                }

                val enriched = enrichBatch(rawBatch)
                val combined = existing + enriched
                ram.put(CACHE_KEY, combined)
                disk.write(CACHE_KEY, combined)
                _articles.value = combined
                enriched to hasMore()
            }
        }

    private suspend fun fetchInitialPage(): List<AnimeNewsArticle> =
        withContext(Dispatchers.IO) {
            val pool = fetchAllRssPool()
            rawPool = pool
            animeCornerPage = 1
            animeCornerExhausted = false
            val firstSlice = pool.take(PAGE_SIZE)
            servedCount = firstSlice.size
            firstSlice
        }

    private fun scheduleBackgroundEnrich(
        batch: List<AnimeNewsArticle>,
        gen: Int,
    ) {
        if (batch.none { it.imageUrl.isNullOrBlank() || it.summary.length < SHORT_SUMMARY_THRESHOLD }) return
        AppScope.io.launch {
            val enriched = runSuspendCatching { enrichBatch(batch) }.getOrNull() ?: return@launch
            if (gen != cacheGeneration || enriched == batch) return@launch
            val byUrl = enriched.associateBy { it.url }
            val current = ram.get(CACHE_KEY) ?: _articles.value
            val merged =
                if (current.isEmpty()) {
                    enriched
                } else {
                    current.map { byUrl[it.url] ?: it }
                }
            ram.put(CACHE_KEY, merged)
            disk.write(CACHE_KEY, merged)
            _articles.value = merged
            AnimeNewsHomeFeed.onArticlesUpdated(merged)
        }
    }

    private suspend fun fetchAllRssPool(): List<AnimeNewsArticle> =
        coroutineScope {
            AnimeNewsSource.entries
                .map { src ->
                    async {
                        withTimeoutOrNull(RSS_TIMEOUT_MS) { fetchRss(src, src.feedUrl) }.orEmpty()
                    }
                }.awaitAll()
                .flatten()
                .distinctBy { it.url }
                .sortedByDescending { it.publishedAtMs }
        }

    private suspend fun enrichBatch(batch: List<AnimeNewsArticle>): List<AnimeNewsArticle> {
        val sem = Semaphore(6)
        return coroutineScope {
            batch
                .map { article ->
                    async {
                        val needsImage = article.imageUrl.isNullOrBlank()
                        val needsSummary = article.summary.length < SHORT_SUMMARY_THRESHOLD
                        if (!needsImage && !needsSummary) return@async article
                        sem.withPermit {
                            withTimeoutOrNull(ENRICH_TIMEOUT_MS) {
                                enrichArticle(article, needsImage, needsSummary)
                            } ?: article
                        }
                    }
                }.awaitAll()
        }
    }

    private fun enrichArticle(
        article: AnimeNewsArticle,
        needsImage: Boolean,
        needsSummary: Boolean,
    ): AnimeNewsArticle =
        runCatching {
            val req =
                Request
                    .Builder()
                    .url(article.url)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8")
                    .build()
            okHttp.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return article
                val reader = res.body.charStream()
                val maxChars = if (needsSummary) MAX_ARTICLE_CHARS else MAX_HEAD_CHARS
                val buf = CharArray(4096)
                val sb = StringBuilder(if (needsSummary) 16384 else 8192)
                var total = 0
                while (total < maxChars) {
                    val read = reader.read(buf)
                    if (read <= 0) break
                    sb.append(buf, 0, read)
                    total += read
                    if (!needsSummary && sb.indexOf("</head>", ignoreCase = true) >= 0) break
                }
                val html = sb.toString()
                val newImage =
                    if (needsImage) {
                        extractMetaImage(html.take(MAX_HEAD_CHARS), article.url) ?: article.imageUrl
                    } else {
                        article.imageUrl
                    }
                val newSummary =
                    if (needsSummary) {
                        extractArticleLead(html)?.takeIf { it.length > article.summary.length } ?: article.summary
                    } else {
                        article.summary
                    }
                article.copy(imageUrl = newImage, summary = newSummary)
            }
        }.getOrDefault(article)

    private fun extractArticleLead(html: String): String? {
        val cleaned = html.replace(scriptStyleRegex, " ")
        val scope =
            meatContainerRegex.find(cleaned)?.let { cleaned.substring(it.range.last + 1) }
                ?: articleTagRegex.find(cleaned)?.let { cleaned.substring(it.range.last + 1) }
                ?: cleaned
        val parts = ArrayList<String>(4)
        var totalLen = 0
        for (match in paragraphRegex.findAll(scope)) {
            val text = cleanHtml(match.groupValues[1])
            if (text.length < 40) continue
            if (text.startsWith("Source:", ignoreCase = true) ||
                text.startsWith("Sources:", ignoreCase = true) ||
                text.startsWith("Image via", ignoreCase = true) ||
                text.startsWith("Related:", ignoreCase = true) ||
                text.startsWith("©")
            ) {
                continue
            }
            parts.add(text)
            totalLen += text.length
            if (parts.size >= 3 || totalLen >= SUMMARY_MAX_CHARS) break
        }
        if (parts.isEmpty()) return null
        return truncateSummary(parts.joinToString(" "), SUMMARY_MAX_CHARS)
    }

    private fun fetchRss(
        source: AnimeNewsSource,
        url: String,
    ): List<AnimeNewsArticle> =
        runCatching {
            val req =
                Request
                    .Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/rss+xml, application/xml, text/xml;q=0.9, */*;q=0.8")
                    .build()
            okHttp.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return emptyList()
                val xml = res.body.string().trim()
                if (xml.isEmpty()) return emptyList()
                parseRss(xml, source)
            }
        }.getOrDefault(emptyList())

    private fun extractMetaImage(
        htmlHead: String,
        baseUrl: String,
    ): String? {
        var fallback: String? = null
        for (match in metaTagRegex.findAll(htmlHead)) {
            val tag = match.value
            val key = metaKeyRegex
                .find(tag)
                ?.groupValues
                ?.getOrNull(1)
                ?.lowercase(Locale.ROOT) ?: continue
            if (key != "og:image" &&
                key != "og:image:secure_url" &&
                key != "twitter:image" &&
                key != "twitter:image:src"
            ) {
                continue
            }
            val rawContent =
                metaContentRegex
                    .find(tag)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.trim()
                    ?.replace("&amp;", "&")
                    .orEmpty()
            val resolved = resolveUrl(rawContent, baseUrl) ?: continue
            if (resolved.contains("pixel", ignoreCase = true) || resolved.contains("1x1")) continue
            if (key == "og:image" || key == "og:image:secure_url") return resolved
            if (fallback == null) fallback = resolved
        }
        return fallback
    }

    private fun resolveUrl(
        candidate: String,
        baseUrl: String,
    ): String? {
        if (candidate.isBlank()) return null
        if (candidate.startsWith("http://") || candidate.startsWith("https://")) return candidate
        if (candidate.startsWith("//")) return "https:$candidate"
        return runCatching { URI(baseUrl).resolve(candidate).toString() }
            .getOrNull()
            ?.takeIf { it.startsWith("http") }
    }

    private fun parseRss(
        xml: String,
        source: AnimeNewsSource,
    ): List<AnimeNewsArticle> {
        val factory =
            XmlPullParserFactory.newInstance().apply {
                isNamespaceAware = false
            }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        val out = ArrayList<AnimeNewsArticle>()
        var inItem = false
        var title = ""
        var link = ""
        var description = ""
        var contentEncoded = ""
        var pubDate = ""
        var category = ""
        var imageUrl: String? = null

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.orEmpty().lowercase(Locale.ROOT)
                    when {
                        tag == "item" || tag == "entry" -> {
                            inItem = true
                            title = ""
                            link = ""
                            description = ""
                            contentEncoded = ""
                            pubDate = ""
                            category = ""
                            imageUrl = null
                        }
                        inItem -> {
                            when (tag) {
                                "title" -> title = readText(parser)
                                "link" -> {
                                    val href = parser.getAttributeValue(null, "href")?.trim()
                                    val text = readText(parser)
                                    if (link.isEmpty()) link = href?.takeIf { it.isNotEmpty() } ?: text
                                }
                                "description", "summary" -> {
                                    val text = readText(parser)
                                    if (description.isEmpty()) description = text
                                }
                                "content:encoded", "encoded", "content" -> {
                                    val text = readText(parser)
                                    if (contentEncoded.isEmpty()) contentEncoded = text
                                }
                                "pubdate", "published", "updated", "dc:date" -> {
                                    val text = readText(parser)
                                    if (pubDate.isEmpty()) pubDate = text
                                }
                                "category" -> {
                                    val term = parser.getAttributeValue(null, "term")?.trim()
                                    val text = readText(parser)
                                    if (category.isEmpty()) {
                                        category = (term?.takeIf { it.isNotEmpty() } ?: text).trim()
                                    }
                                }
                                "media:thumbnail", "thumbnail" -> {
                                    val attrUrl = parser.getAttributeValue(null, "url")?.trim()
                                    val textUrl = readText(parser).trim()
                                    val candidate = attrUrl?.takeIf { it.startsWith("http") }
                                        ?: textUrl.takeIf { it.startsWith("http") }
                                    if (imageUrl == null && candidate != null) imageUrl = candidate
                                }
                                "media:content", "enclosure" -> {
                                    val url = parser.getAttributeValue(null, "url")?.trim()
                                    val type = parser.getAttributeValue(null, "type").orEmpty().lowercase(Locale.ROOT)
                                    val medium = parser
                                        .getAttributeValue(
                                            null,
                                            "medium",
                                        ).orEmpty()
                                        .lowercase(Locale.ROOT)
                                    val looksImage =
                                        type.startsWith("image/") ||
                                            medium == "image" ||
                                            url.orEmpty().matches(
                                                Regex(""".*\.(jpg|jpeg|png|webp)(\?.*)?$""", RegexOption.IGNORE_CASE),
                                            )
                                    if (imageUrl == null &&
                                        !url.isNullOrBlank() &&
                                        url.startsWith("http") &&
                                        looksImage
                                    ) {
                                        imageUrl = url
                                    }
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.orEmpty().lowercase(Locale.ROOT)
                    if (inItem && (tag == "item" || tag == "entry")) {
                        inItem = false
                        val cleanTitle = cleanHtml(title)
                        val cleanUrl = link.trim()
                        if (cleanTitle.isNotEmpty() && cleanUrl.startsWith("http")) {
                            val resolvedImg =
                                imageUrl
                                    ?: extractFirstImage(contentEncoded)
                                    ?: extractFirstImage(description)
                            val cleanDesc = cleanHtml(description).replace(yoastFooterRegex, "").trim()
                            val cleanContent =
                                if (contentEncoded.isNotBlank()) {
                                    extractArticleLead(contentEncoded)
                                        ?: cleanHtml(contentEncoded.replace(scriptStyleRegex, " "))
                                            .replace(yoastFooterRegex, "")
                                            .trim()
                                } else {
                                    ""
                                }
                            val bestBody = if (cleanContent.length > cleanDesc.length) cleanContent else cleanDesc
                            val summary = truncateSummary(bestBody, SUMMARY_MAX_CHARS)
                            val publishedMs = parseDateMs(pubDate)
                            out.add(
                                AnimeNewsArticle(
                                    id = "${source.id}:${cleanUrl.hashCode()}",
                                    title = cleanTitle,
                                    summary = summary,
                                    url = cleanUrl,
                                    imageUrl = resolvedImg,
                                    sourceId = source.id,
                                    sourceName = source.label,
                                    category = cleanHtml(category).take(32),
                                    publishedAtMs = publishedMs,
                                ),
                            )
                        }
                    }
                }
            }
            event = parser.next()
        }
        return out
    }

    private fun readText(parser: XmlPullParser): String {
        val sb = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> sb.append(parser.text.orEmpty())
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> break
            }
        }
        return sb.toString().trim()
    }

    private fun extractFirstImage(html: String): String? {
        if (html.isBlank()) return null
        val match = imgSrcRegex.find(html) ?: return null
        val candidate = match.groupValues
            .getOrNull(1)
            ?.trim()
            .orEmpty()
        if (!candidate.startsWith("http")) return null
        if (candidate.contains("pixel", ignoreCase = true) || candidate.contains("1x1")) return null
        return candidate
    }

    private fun truncateSummary(
        text: String,
        maxChars: Int,
    ): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.length <= maxChars) {
            val last = trimmed.last()
            val ended = last == '.' || last == '!' || last == '?' || last == '…' || last == '"' || last == '”'
            return if (ended) trimmed else "${trimmed.trimEnd(',', ';', ':', '-', ' ')}..."
        }
        val slice = trimmed.take(maxChars)
        val cut = slice.lastIndexOf(' ').takeIf { it > maxChars / 2 } ?: slice.length
        val head = slice.substring(0, cut).trimEnd('.', ',', ';', ':', '-', ' ')
        return "$head..."
    }

    private fun cleanHtml(raw: String): String {
        if (raw.isBlank()) return ""
        val decoded =
            runCatching {
                Html.fromHtml(raw, Html.FROM_HTML_MODE_COMPACT).toString()
            }.getOrDefault(raw)
        return decoded
            .replace('\uFFFC', ' ')
            .replace(whitespaceRegex, " ")
            .trim()
    }

    private fun parseDateMs(raw: String): Long {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return 0L
        for (pattern in dateFormats) {
            val parsed =
                runCatching {
                    SimpleDateFormat(pattern, Locale.ENGLISH)
                        .apply {
                            isLenient = true
                            timeZone = TimeZone.getTimeZone("UTC")
                        }.parse(trimmed)
                        ?.time
                }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return 0L
    }
}
