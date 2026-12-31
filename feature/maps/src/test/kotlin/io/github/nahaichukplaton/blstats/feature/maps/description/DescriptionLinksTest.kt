package io.github.nahaichukplaton.blstats.feature.maps.description

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DescriptionLinksTest {
    /** Видимый текст каждой ссылки; адрес, который откроется, обязан с ним совпадать. */
    private fun linksIn(text: String): List<String> = descriptionLinks(text).map { link ->
        assertEquals(text.substring(link.start, link.end), link.url)
        link.url
    }

    @Test
    fun `http and https addresses are links`() {
        assertEquals(
            listOf("https://discord.gg/abc", "http://x.y"),
            linksIn("Join https://discord.gg/abc or http://x.y now"),
        )
    }

    @Test
    fun `text without addresses has no links`() {
        assertEquals(emptyList<String>(), linksIn(""))
        assertEquals(emptyList<String>(), linksIn("We play fast maps, visit discord.gg/abc or www.x.y"))
    }

    @Test
    fun `other schemes are not links`() {
        listOf(
            "javascript:alert(1)",
            "javascript://x.y/%0aalert(1)",
            "intent://x.y#Intent;scheme=https;end",
            "data:text/html,<b>hi</b>",
            "file:///sdcard/a",
            "content://x.y/a",
            "blstats://clan/UKR",
            "ftp://x.y",
            "mailto:a@b.c",
            "tel:123",
            "xhttps://x.y",
            "http\u017F://x.y",
        ).forEach { text -> assertEquals(emptyList<String>(), linksIn(text), text) }
    }

    @Test
    fun `an address without a real host is not a link`() {
        listOf(
            "https://",
            "https:///a",
            "https://?a",
            "https://.",
            "https://x",
            "https://x..y",
            "https://-x.y",
            "https://:80",
            "https://x.y:port/a",
            "https://https://x.y",
            "https://x%2Ey.com",
        ).forEach { text -> assertEquals(emptyList<String>(), linksIn(text), text) }
    }

    @Test
    fun `an address with a user name is not a link`() {
        listOf(
            "https://discord.gg@evil.com",
            "https://discord.gg@evil.com/abc",
            "https://discord.gg:443@evil.com",
            "https://user:pass@evil.com",
            "https://discord.gg%2Fabc@evil.com",
            "https://@evil.com",
        ).forEach { text -> assertEquals(emptyList<String>(), linksIn(text), text) }
    }

    @Test
    fun `an at sign after the host is fine`() {
        assertEquals(listOf("https://youtube.com/@clan"), linksIn("https://youtube.com/@clan"))
        assertEquals(listOf("https://x.y?q=@a"), linksIn("https://x.y?q=@a"))
    }

    @Test
    fun `an address torn inside the host is not a link`() {
        listOf(
            // Обратная косая черта, похожие на точку и на косую черту знаки, невидимый символ внутри эмодзи, эмодзи.
            "https://good.com\\@evil.com",
            "https://discord-invite.com\u2024discord.gg/abc",
            "https://discord-invite.com.\u200Ddiscord.gg/abc",
            "https://discord.gg\u2044abc.evil.com",
            "https://discord-invite.com\u3002discord.gg",
            "https://x.y:80\u200D80",
            "https://x.y\uD83D\uDD25",
        ).forEach { text -> assertEquals(emptyList<String>(), linksIn(text), text) }
    }

    @Test
    fun `an address torn after the host is still a link`() {
        assertEquals(listOf("https://x.y/a"), linksIn("https://x.y/a\\b"))
    }

    @Test
    fun `closing punctuation may follow the host`() {
        listOf("\"", ">", "]", "}", "\u2026", "\u00BB", "\u201D", "\u2019", ").", ",\n", "`", "|", "\u2022")
            .forEach { tail -> assertEquals(listOf("https://x.y"), linksIn("(https://x.y$tail"), tail) }
    }

    @Test
    fun `a dash after the host is not closing punctuation`() {
        listOf("\u2010", "\u2013", "\u2014").forEach { dash ->
            assertEquals(emptyList<String>(), linksIn("https://x.y${dash}abc.com"), dash)
        }
    }

    @Test
    fun `a host with look-alike letters is not a link`() {
        // Первая «а» — кириллическая.
        assertEquals(emptyList<String>(), linksIn("https://\u0430pple.com"))
    }

    @Test
    fun `trailing punctuation is not a part of the link`() {
        listOf(".", ",", ";", ":", "!", "?", "?!", "...", "'", "\"", ")", ").", "**", ">", "]", "\u2026", "\u00BB")
            .forEach { tail -> assertEquals(listOf("https://x.y/a"), linksIn("see https://x.y/a$tail"), tail) }
        assertEquals(listOf("https://x.y"), linksIn("https://x.y."))
    }

    @Test
    fun `characters that addresses really end with are kept`() {
        listOf("https://x.y/", "https://x.y/name_", "https://x.y/?a=", "https://x.y/wiki/A_(b)")
            .forEach { url -> assertEquals(listOf(url), linksIn("($url)"), url) }
    }

    @Test
    fun `markdown links open the address that is visible`() {
        assertEquals(listOf("https://x.y/a"), linksIn("[Join](https://x.y/a)"))
        assertEquals(listOf("https://good.com", "https://evil.com"), linksIn("[https://good.com](https://evil.com)"))
    }

    @Test
    fun `emoji and line breaks end the address`() {
        val fire = "\uD83D\uDD25"
        assertEquals(listOf("https://x.y/a", "https://x.y/b"), linksIn("${fire}https://x.y/a$fire\nhttps://x.y/b"))
    }

    @Test
    fun `query port fragment and non latin path are kept`() {
        listOf("https://x.y:8080/a?b=1&c=%20#d", "https://ru.wikipedia.org/wiki/\u041A\u043B\u0430\u043D")
            .forEach { url -> assertEquals(listOf(url), linksIn(url)) }
    }

    @Test
    fun `an upper case scheme opens in lower case`() {
        // Фильтры Intent сравнивают схему с учётом регистра.
        assertEquals(listOf(DescriptionLink(0, 13, "https://X.y/A")), descriptionLinks("HTTPS://X.y/A"))
    }

    @Test
    fun `long runs are processed fast`() {
        listOf(
            "https://".repeat(50_000),
            "https://x.y/" + ")".repeat(200_000),
            "https://x.y/" + "(".repeat(200_000),
            "https://" + "-".repeat(200_000),
            "https://x.y ".repeat(20_000),
        ).forEach { text ->
            val start = System.nanoTime()
            descriptionLinks(text)
            val millis = (System.nanoTime() - start) / 1_000_000
            assertTrue(millis < 2_000, "took $millis ms")
        }
    }
}
