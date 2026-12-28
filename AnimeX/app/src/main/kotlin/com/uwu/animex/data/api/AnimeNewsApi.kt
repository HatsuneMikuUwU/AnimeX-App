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
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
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
    val isIndonesian: Boolean,
) {
    KAORI(
        id = "kaori",
        label = "KAORI Nusantara",
        feedUrl = "https://www.kaorinusantara.or.id/feed/",
        isIndonesian = true,
    ),
    MAL(
        id = "mal",
        label = "MyAnimeList",
        feedUrl = "https://myanimelist.net/rss/news.xml",
        isIndonesian = false,
    ),
    ANN(
        id = "ann",
        label = "Anime News Network",
        feedUrl = "https://www.animenewsnetwork.com/news/rss.xml?ann-edition=us",
        isIndonesian = false,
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
    val isIndonesian: Boolean = false,
)

object AnimeNewsApi {
    private const val CACHE_KEY = "all_news_v1"
    private const val MAX_ITEMS_PER_SOURCE = 20
    private const val MAX_TOTAL_ITEMS = 60
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val imgSrcRegex =
        Regex("""<img[^>]+src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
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

    fun trim() {
        disk.trim(CachePolicy.ttlMs(CacheKind.HOME))
    }

    fun clearCache() {
        ram.clear()
        disk.clear()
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
                        .map { src -> async { fetchSource(src) } }
                        .awaitAll()
                        .flatten()
                }
            merged
                .distinctBy { it.url }
                .sortedByDescending { it.publishedAtMs }
                .take(MAX_TOTAL_ITEMS)
        }

    private fun fetchSource(source: AnimeNewsSource): List<AnimeNewsArticle> =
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
                            val cleanSummary = cleanHtml(rawBody).take(360)
                            val publishedMs = parseDateMs(pubDate)
                            out.add(
                                AnimeNewsArticle(
                                    id = "${source.id}:${cleanUrl.hashCode()}",
                                    title = cleanTitle,
                                    summary = cleanSummary,
                                    url = cleanUrl,
                                    imageUrl = resolvedImg,
                                    sourceId = source.id,
                                    sourceName = source.label,
                                    category = cleanHtml(category).take(32),
                                    publishedAtMs = publishedMs,
                                    isIndonesian = source.isIndonesian,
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
