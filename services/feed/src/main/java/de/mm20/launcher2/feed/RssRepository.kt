package de.mm20.launcher2.feed

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.jsoup.Jsoup
import java.io.File
import java.io.IOException
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class RssSource(val url: String, val feed: RssFeed?, val failed: Boolean = false)

data class Headline(val source: String, val article: RssArticle)

fun List<RssSource>.headlines(): List<Headline> = flatMap { source ->
    val feed = source.feed ?: return@flatMap emptyList()
    feed.articles.map { Headline(feed.title, it) }
}.sortedByDescending { it.article.published }.distinctBy { it.article.link }

class RssRepository(
    private val directory: File,
    private val fetch: (String) -> RssFeed = ::downloadFeed,
) {
    private val requests = Semaphore(4)

    private fun cache(url: String): File {
        val key = MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).toHexString()
        return directory.resolve(key)
    }

    private fun cached(url: String): RssFeed? = runCatching {
        Json.decodeFromString<RssFeed>(cache(url).readText())
    }.getOrNull()

    suspend fun load(url: String): RssFeed = withContext(Dispatchers.IO) {
        require(normalizeFeedUrl(url) == url)
        val feed = requests.withPermit { fetch(url) }
        // A full or evicted cache must not discard the network result.
        runCatching {
            directory.mkdirs()
            val temp = File.createTempFile("rss", ".tmp", directory)
            try {
                temp.writeText(Json.encodeToString(feed))
                temp.renameTo(cache(url))
            } finally {
                temp.delete()
            }
        }
        feed
    }

    suspend fun remove(url: String) = withContext(Dispatchers.IO) {
        cache(url).delete()
    }

    /** A null selection is the combined timeline. Keep other tabs and their errors intact. */
    suspend fun refresh(current: List<RssSource>, selected: String?): List<RssSource> {
        val urls = current.filter { selected == null || it.url == selected }.map { it.url }
        val updated = sources(urls, force = true).last().associateBy { it.url }
        return current.map { previous ->
            val result = updated[previous.url] ?: return@map previous
            result.copy(feed = result.feed ?: previous.feed)
        }
    }

    /** Emit the saved articles immediately, then refresh stale sources independently. */
    fun sources(urls: List<String>, force: Boolean): Flow<List<RssSource>> = flow {
        val initial = urls.distinct().map { RssSource(it, cached(it)) }
        emit(initial)
        val now = System.currentTimeMillis()
        val updated = coroutineScope {
            initial.map { source ->
                async {
                    val age = now - cache(source.url).lastModified()
                    if (!force && source.feed != null && age in 0 until TimeUnit.MINUTES.toMillis(30)) {
                        return@async source
                    }
                    try {
                        source.copy(feed = load(source.url))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        source.copy(failed = true)
                    }
                }
            }.awaitAll()
        }
        emit(updated)
    }.flowOn(Dispatchers.IO)
}

private fun downloadFeed(url: String): RssFeed {
    val limit = 2 * 1024 * 1024
    var target = url
    // The launcher also supports cleartext websites. Keep feed redirects HTTPS-only.
    repeat(5) {
        val response = Jsoup.connect(target)
            .userAgent("Kvaesitso RSS Reader")
            .timeout(12000)
            .followRedirects(false)
            .maxBodySize(limit + 1)
            .ignoreContentType(true)
            .execute()
        if (response.statusCode() in 300..399) {
            response.bodyStream().close()
            val location = requireNotNull(response.header("Location"))
            target = requireNotNull(normalizeFeedUrl(URI(target).resolve(location).toString()))
        } else {
            val body = response.bodyAsBytes()
            require(body.size <= limit)
            return parseFeed(body.inputStream(), target)
        }
    }
    throw IOException("Too many feed redirects")
}
