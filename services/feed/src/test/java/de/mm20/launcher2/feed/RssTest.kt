package de.mm20.launcher2.feed

import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList

class RssTest {
    @get:Rule val folder = TemporaryFolder()
    private val url = "https://example.org/news/feed.xml"

    private fun parse(xml: String) = parseFeed(xml.byteInputStream(), url)

    @Test
    fun rssHandlesCdataDatesRelativeLinksAndDuplicates() {
        val feed = parse("""
            <rss><channel><title>Science &amp; Nature</title>
              <item><title>Old copy</title><link>/article</link></item>
              <item><title>New copy</title><link>/article</link>
                <pubDate>Sat, 12 Dec 2026 18:10:00 GMT</pubDate>
                <description><![CDATA[<p>A <b>new</b> story</p><img src="cover.jpg">]]></description>
              </item>
              <item><title>Bad URL</title><link>javascript:alert(1)</link></item>
              <item><title>Bad guid</title><guid isPermaLink="false">https://example.org/id</guid></item>
            </channel></rss>
        """)
        assertEquals("Science & Nature", feed.title)
        val article = feed.articles.single()
        assertEquals("New copy", article.title)
        assertEquals("https://example.org/article", article.link)
        assertEquals("https://example.org/news/cover.jpg", article.image)
        assertEquals("A new story", article.summary)
        assertEquals(Instant.parse("2026-12-12T18:10:00Z").toEpochMilli(), article.published)
    }

    @Test
    fun atomUsesAlternateArticleAndPublishedDate() {
        val article = parse("""
            <feed xmlns="http://www.w3.org/2005/Atom" xml:base="https://blog.example.org/">
              <entry><title>Post</title>
                <link rel="self" href="feed"/><link rel="alternate" href="story"/>
                <updated>2026-12-13T03:30:00Z</updated>
                <published>2026-12-12T23:40:00+05:30</published>
                <summary type="html">&lt;b&gt;Hello&lt;/b&gt;</summary>
              </entry>
            </feed>
        """).articles.single()
        assertEquals("https://blog.example.org/story", article.link)
        assertEquals("Hello", article.summary)
        assertEquals(Instant.parse("2026-12-12T18:10:00Z").toEpochMilli(), article.published)
    }

    @Test
    fun rejectNonFeedsAndUnsupportedUrls() {
        assertThrows(IllegalArgumentException::class.java) { parse("<html><body>error</body></html>") }
        assertThrows(IllegalArgumentException::class.java) { parse("<feed><entry/></feed>") }
        assertNull(normalizeFeedUrl("file:///secret"))
        assertNull(normalizeFeedUrl("http://example.org"))
        assertNull(normalizeFeedUrl("https://user:pass@example.org"))
        assertEquals(url, normalizeFeedUrl(" $url#section "))
    }

    @Test
    fun mergeByDateWithUndatedItemsLast() {
        val older = RssArticle("A", "https://a.org", null, null, null)
        val sources = listOf(
            RssSource(url, RssFeed("A", listOf(older, older.copy(link = "https://b.org", published = 1)))),
            RssSource("https://c.org", RssFeed("C", listOf(older.copy(title = "C", published = 2)))),
        )
        assertEquals(listOf("C", "A"), sources.headlines().map { it.source })
    }

    @Test
    fun manualRefreshTargetsOnlyTheSelectedFeedAndPreservesOtherTabs() = runBlocking {
        val second = "https://example.org/atom"
        val requests = CopyOnWriteArrayList<String>()
        val saved = RssFeed("Saved", emptyList())
        val updated = RssFeed("Updated", emptyList())
        val current = listOf(RssSource(url, saved, failed = true), RssSource(second, saved, failed = true))
        val repository = RssRepository(folder.newFolder()) {
            requests.add(it)
            if (it == url) throw IOException()
            updated
        }

        val result = repository.refresh(current, second)
        assertEquals(listOf(second), requests)
        assertEquals(listOf(current.first(), RssSource(second, updated)), result)

        requests.clear()
        assertEquals(result, repository.refresh(result, null))
        assertEquals(listOf(url, second).sorted(), requests.sorted())
    }

    @Test
    fun refreshReusesFreshCacheAndRetainsFailedSources() = runBlocking {
        val good = RssFeed("News", listOf(RssArticle("A", url, null, null, null)))
        val feeds = listOf(url, "https://example.org/atom")
        val directory = folder.newFolder()
        val repository = RssRepository(directory) { good }
        val first = repository.sources(feeds, false).toList()
        assertTrue(first.first().headlines().isEmpty())
        assertEquals(good, first.last().first().feed)
        val retry = RssRepository(directory) {
            if (it == url) throw IOException()
            good.copy(title = "Updated")
        }
        assertEquals(first.last(), retry.sources(feeds, false).last())
        val refreshed = retry.sources(feeds, true).last()
        assertTrue(refreshed.first().failed)
        assertEquals(good, refreshed.first().feed)
        assertFalse(refreshed.last().failed)
        assertEquals("Updated", refreshed.last().feed?.title)
        retry.remove(url)
        assertNull(retry.sources(listOf(url), false).last().single().feed)
    }
}
