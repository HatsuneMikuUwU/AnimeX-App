package com.uwu.animex.data.api

import android.content.Context
import android.text.Html
import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.JsonDiskCache
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.network.RetryInterceptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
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
    private const val MAX_ITEMS_PER_SOURCE = 20
    private const val MAX_TOTAL_ITEMS = 40
    private const val MAX_HEAD_CHARS = 48_000
    private const val MAX_ARTICLE_CHARS = 160_000
    private const val DETAIL_SUMMARY_MAX_CHARS = 520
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
    private val imageCache = ConcurrentHashMap<String, String>()
    private val inFlightImages = ConcurrentHashMap<String, CompletableDeferred<String?>>()
    private val summaryCache = ConcurrentHashMap<String, String>()
    private val inFlightSummaries = ConcurrentHashMap<String, CompletableDeferred<String?>>()
    private val imageSemaphore = Semaphore(4)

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

    fun peek(): List<AnimeNewsArticle>? {
        ram.get(CACHE_KEY)?.let { return it }
        val ttl = CachePolicy.ttlMs(CacheKind.HOME)
        val cached = disk.peek<List<AnimeNewsArticle>>(CACHE_KEY, listType, ttl) ?: return null
        ram.put(CACHE_KEY, cached)
        return cached
    }

    fun peekImage(articleUrl: String): String? =
        imageCache[articleUrl]?.takeIf { it.isNotEmpty() }

    fun peekDetailSummary(articleUrl: String): String? =
        summaryCache[articleUrl]?.takeIf { it.isNotEmpty() }

    suspend fun resolveDetailSummary(articleUrl: String): String? {
        if (!articleUrl.startsWith("http")) return null
        summaryCache[articleUrl]?.let { cached -> return cached.takeIf { it.isNotEmpty() } }

        val fresh = CompletableDeferred<String?>()
        val existing = inFlightSummaries.putIfAbsent(articleUrl, fresh)
        if (existing != null) return existing.await()

        return try {
            val resolved =
                withContext(Dispatchers.IO) {
                    imageSemaphore.withPermit { fetchArticleSummary(articleUrl) }
                }
            summaryCache[articleUrl] = resolved.orEmpty()
            fresh.complete(resolved)
            resolved
        } catch (e: CancellationException) {
            fresh.cancel(e)
            throw e
        } catch (_: Throwable) {
            summaryCache[articleUrl] = ""
            fresh.complete(null)
            null
        } finally {
            val _ = inFlightSummaries.remove(articleUrl, fresh)
        }
    }

    suspend fun resolveImage(articleUrl: String): String? {
        if (!articleUrl.startsWith("http")) return null
        imageCache[articleUrl]?.let { cached -> return cached.takeIf { it.isNotEmpty() } }

        val fresh = CompletableDeferred<String?>()
        val existing = inFlightImages.putIfAbsent(articleUrl, fresh)
        if (existing != null) return existing.await()

        return try {
            val resolved =
                withContext(Dispatchers.IO) {
                    imageSemaphore.withPermit { fetchMetaImage(articleUrl) }
                }
            imageCache[articleUrl] = resolved.orEmpty()
            fresh.complete(resolved)
            resolved
        } catch (e: CancellationException) {
            fresh.cancel(e)
            throw e
        } catch (_: Throwable) {
            imageCache[articleUrl] = ""
            fresh.complete(null)
            null
        } finally {
            val _ = inFlightImages.remove(articleUrl, fresh)
        }
    }

    fun trim() {
        disk.trim(CachePolicy.ttlMs(CacheKind.HOME))
    }

    fun clearCache() {
        ram.clear()
        disk.clear()
        imageCache.clear()
        summaryCache.clear()
    }

    suspend fun load(force: Boolean = false): List<AnimeNewsArticle> {
        val ttl = CachePolicy.ttlMs(CacheKind.HOME)
        if (!force) {
            ram.get(CACHE_KEY)?.let { return it }
            disk.read<List<AnimeNewsArticle>>(CACHE_KEY, listType, ttl)?.let { cached ->
                ram.put(CACHE_KEY, cached)
                return cached
            }
        }

        val fresh = CompletableDeferred<List<AnimeNewsArticle>>()
        val existing = inFlight.putIfAbsent(CACHE_KEY, fresh)
        if (existing != null) return existing.await()

        return try {
            val articles = fetchAllSources()
            if (articles.isNotEmpty()) {
                ram.put(CACHE_KEY, articles)
                disk.write(CACHE_KEY, articles)
            }
            fresh.complete(articles)
            articles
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

    private suspend fun fetchAllSources(): List<AnimeNewsArticle> =
        withContext(Dispatchers.IO) {
            val merged =
                coroutineScope {
                    AnimeNewsSource.entries
                        .map { src -> async { fetchRss(src) } }
                        .awaitAll()
                        .flatten()
                }
            merged
                .distinctBy { it.url }
                .sortedByDescending { it.publishedAtMs }
                .take(MAX_TOTAL_ITEMS)
        }

    private fun fetchRss(source: AnimeNewsSource): List<AnimeNewsArticle> =
        runCatching {
            val req =
                Request
                    .Builder()
                    .url(source.feedUrl)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/rss+xml, application/xml, text/xml;q=0.9, */*;q=0.8")
                    .build()
            okHttp.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return emptyList()
                val xml = res.body?.string()?.trim().orEmpty()
                if (xml.isEmpty()) return emptyList()
                parseRss(xml, source)
            }
        }.getOrDefault(emptyList())

    private fun fetchArticleSummary(articleUrl: String): String? =
        runCatching {
            val req =
                Request
                    .Builder()
                    .url(articleUrl)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8")
                    .build()
            okHttp.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val reader = res.body?.charStream() ?: return null
                val buf = CharArray(4096)
                val sb = StringBuilder(16384)
                var total = 0
                while (total < MAX_ARTICLE_CHARS) {
                    val read = reader.read(buf)
                    if (read <= 0) break
                    sb.append(buf, 0, read)
                    total += read
                }
                val html = sb.toString()
                if (!imageCache.containsKey(articleUrl)) {
                    extractMetaImage(html.take(MAX_HEAD_CHARS), articleUrl)?.let { img ->
                        imageCache[articleUrl] = img
                    }
                }
                extractArticleLead(html)
            }
        }.getOrNull()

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
                text.startsWith("©")
            ) {
                continue
            }
            parts.add(text)
            totalLen += text.length
            if (parts.size >= 3 || totalLen >= DETAIL_SUMMARY_MAX_CHARS) break
        }
        if (parts.isEmpty()) return null
        return truncateSummary(parts.joinToString(" "), DETAIL_SUMMARY_MAX_CHARS)
    }

    private fun fetchMetaImage(articleUrl: String): String? =
        runCatching {
            val req =
                Request
                    .Builder()
                    .url(articleUrl)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8")
                    .build()
            okHttp.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val reader = res.body?.charStream() ?: return null
                val buf = CharArray(4096)
                val sb = StringBuilder(8192)
                var total = 0
                while (total < MAX_HEAD_CHARS) {
                    val read = reader.read(buf)
                    if (read <= 0) break
                    sb.append(buf, 0, read)
                    total += read
                    if (sb.indexOf("</head>", ignoreCase = true) >= 0) break
                }
                extractMetaImage(sb.toString(), articleUrl)
            }
        }.getOrNull()

    private fun extractMetaImage(
        htmlHead: String,
        baseUrl: String,
    ): String? {
        var fallback: String? = null
        for (match in metaTagRegex.findAll(htmlHead)) {
            val tag = match.value
            val key = metaKeyRegex.find(tag)?.groupValues?.getOrNull(1)?.lowercase(Locale.ROOT) ?: continue
            if (key != "og:image" && key != "og:image:secure_url" && key != "twitter:image" && key != "twitter:image:src") {
                continue
            }
            val rawContent =
                metaContentRegex.find(tag)?.groupValues?.getOrNull(1)?.trim()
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

        val out = ArrayList<AnimeNewsArticle>(MAX_ITEMS_PER_SOURCE)
        var inItem = false
        var title = ""
        var link = ""
        var description = ""
        var contentEncoded = ""
        var pubDate = ""
        var category = ""
        var imageUrl: String? = null

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && out.size < MAX_ITEMS_PER_SOURCE) {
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
                                    val medium = parser.getAttributeValue(null, "medium").orEmpty().lowercase(Locale.ROOT)
                                    val looksImage =
                                        type.startsWith("image/") ||
                                            medium == "image" ||
                                            url.orEmpty().matches(Regex(""".*\.(jpg|jpeg|png|webp)(\?.*)?$""", RegexOption.IGNORE_CASE))
                                    if (imageUrl == null && !url.isNullOrBlank() && url.startsWith("http") && looksImage) {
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
                            val rawBody = description.ifBlank { contentEncoded }
                            val resolvedImg =
                                imageUrl
                                    ?: extractFirstImage(contentEncoded)
                                    ?: extractFirstImage(description)
                            val summary = truncateSummary(cleanHtml(rawBody), 360)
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
        val candidate = match.groupValues.getOrNull(1)?.trim().orEmpty()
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
                    SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                        isLenient = true
                        timeZone = TimeZone.getTimeZone("UTC")
                    }.parse(trimmed)?.time
                }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return 0L
    }
}
