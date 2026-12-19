package de.mm20.launcher2.feed

import kotlinx.serialization.Serializable
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.io.InputStream
import java.net.URI
import java.net.URISyntaxException
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

@Serializable
data class RssArticle(
    val title: String,
    val link: String,
    val published: Long?,
    val summary: String?,
    val image: String?,
)

@Serializable
data class RssFeed(
    val title: String,
    val articles: List<RssArticle>,
)

fun normalizeFeedUrl(value: String): String? = try {
    val url = URI(value.trim()).normalize()
    url.toASCIIString().substringBefore('#').takeIf {
        url.scheme.equals("https", true) && url.host != null && url.userInfo == null
    }
} catch (_: URISyntaxException) {
    null
}

private fun URI.webLink(value: String?): String? {
    if (value.isNullOrBlank()) return null
    return try {
        val url = resolve(value.trim())
        url.toASCIIString().takeIf {
            url.host != null && url.userInfo == null &&
                (url.scheme.equals("https", true) || url.scheme.equals("http", true))
        }
    } catch (_: IllegalArgumentException) {
        null
    }
}

private fun Element.childNamed(vararg names: String): Element? =
    children().firstOrNull { child -> names.any { child.tagName().equals(it, true) } }

private fun Element.base(parent: URI) = parent.webLink(attr("xml:base"))?.let(::URI) ?: parent

private fun publicationTime(value: String?): Long? {
    if (value.isNullOrBlank()) return null
    return runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()
        ?: runCatching {
            OffsetDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
        }.getOrNull()
}

internal fun parseFeed(input: InputStream, url: String): RssFeed {
    val root = Jsoup.parse(input, null, url, Parser.xmlParser()).children().firstOrNull()
        ?: throw IllegalArgumentException("Empty feed")
    val atom = root.tagName().equals("feed", true)
    require(atom || root.tagName().equals("rss", true) || root.tagName().equals("rdf:RDF", true))
    val channel = if (atom) root else requireNotNull(root.childNamed("channel"))
    val container = if (root.tagName().equals("rdf:RDF", true)) root else channel
    val rootBase = root.base(URI(url))
    val base = if (container === root) rootBase else container.base(rootBase)
    val source = channel.childNamed("title")?.text()?.takeIf { it.isNotBlank() } ?: base.host
    val entries = container.children().filter { it.tagName().equals(if (atom) "entry" else "item", true) }
    val articles = entries.asSequence().take(150).mapNotNull { entry ->
        val title = entry.childNamed("title")?.text()?.takeIf { it.isNotBlank() }
            ?: return@mapNotNull null
        val entryBase = entry.base(base)
        val link = if (atom) {
            entry.children().firstNotNullOfOrNull {
                if (it.tagName() == "link" && it.attr("rel") in listOf("", "alternate")) {
                    it.base(entryBase).webLink(it.attr("href"))
                } else null
            }
        } else {
            entryBase.webLink(entry.childNamed("link")?.text())
                ?: entry.childNamed("guid")?.takeUnless { it.attr("isPermaLink") == "false" }
                    ?.text()?.takeIf { it.startsWith("http") }?.let { entryBase.webLink(it) }
        } ?: return@mapNotNull null
        val content = entry.childNamed("description", "summary") ?: entry.childNamed("content:encoded", "content")
        val html = content?.let { Jsoup.parseBodyFragment(it.text().take(8192)) }
        val image = entry.children().firstNotNullOfOrNull { media ->
            when (media.tagName()) {
                "media:thumbnail" -> media.attr("url")
                "media:content", "enclosure" -> media.attr("url").takeIf {
                    media.attr("type").startsWith("image/") || media.attr("medium") == "image"
                }
                else -> null
            }?.let { src -> entryBase.webLink(src) }
        } ?: entryBase.webLink(html?.selectFirst("img[src]")?.attr("src"))
        val date = entry.childNamed("pubDate", "published", "dc:date") ?: entry.childNamed("updated")
        RssArticle(
            title = title.take(300),
            link = link.takeIf { it.length <= 4096 } ?: return@mapNotNull null,
            published = publicationTime(date?.text()),
            summary = html?.text()?.take(360)?.takeIf { it.isNotBlank() && it != title },
            image = image?.takeIf { it.length <= 2048 && it.startsWith("https://") },
        )
    }.sortedByDescending { it.published }.distinctBy { it.link }.take(50).toList()
    require(entries.isEmpty() || articles.isNotEmpty()) { "No readable articles" }
    return RssFeed(source.take(100), articles)
}
