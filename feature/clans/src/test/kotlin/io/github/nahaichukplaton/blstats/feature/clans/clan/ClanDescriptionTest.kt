package io.github.nahaichukplaton.blstats.feature.clans.clan

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ClanDescriptionTest {
    @Test
    fun `plain text stays as is`() {
        assertEquals("We play fast maps", plainDescription("We play fast maps"))
    }

    @Test
    fun `tags are dropped and entities decoded`() {
        assertEquals("We play fast maps & have fun", plainDescription("<p>We play <b>fast</b> maps &amp; have fun</p>"))
    }

    @Test
    fun `line breaks become new lines and blank edges are trimmed`() {
        assertEquals("one\ntwo", plainDescription("  one<br>two<br/>  "))
    }

    @Test
    fun `markdown markers are ignored not removed`() {
        assertEquals("**bold** text", plainDescription("**bold** text"))
    }

    @Test
    fun `blank description is empty`() {
        assertEquals("", plainDescription("  <p> </p> "))
    }

    @Test
    fun `block closers and list items become new lines`() {
        val raw = "<div>one</div><p>two</p>three<ul><li>four<li>five</ul>"
        assertEquals("one\ntwo\nthree\nfour\nfive", plainDescription(raw))
    }

    @Test
    fun `br with attributes and upper case is a line break`() {
        assertEquals("a\nb", plainDescription("a<BR class=\"x\">b"))
    }

    @Test
    fun `script and style are dropped with their content`() {
        assertEquals("hi", plainDescription("<style>p { color: red }</style>hi<SCRIPT type=\"x\">alert(1)\n</script>"))
    }

    @Test
    fun `unclosed script drops the rest`() {
        assertEquals("hi", plainDescription("hi<script>alert(1)"))
    }

    @Test
    fun `named entities are decoded`() {
        assertEquals("it's \"q\" <b> & x", plainDescription("it&apos;s &quot;q&quot; &lt;b&gt; &amp; x"))
    }

    @Test
    fun `numeric entities are decoded`() {
        assertEquals("'\u2019'", plainDescription("&#39;&#8217;&#x27;"))
    }

    @Test
    fun `entities are decoded once only`() {
        assertEquals("&lt;", plainDescription("&amp;lt;"))
        assertEquals("&#39;", plainDescription("&amp;#39;"))
    }

    @Test
    fun `unknown and broken entities stay as they are`() {
        assertEquals("&nope; &#xZZ; &#99999999999; AT&T", plainDescription("&nope; &#xZZ; &#99999999999; AT&T"))
    }

    @Test
    fun `tag made of entities is not stripped`() {
        assertEquals("<b>", plainDescription("&lt;b&gt;"))
    }

    @Test
    fun `extra blank lines are collapsed`() {
        assertEquals("a\n\nb", plainDescription("a<br><br><br><br>b"))
        assertEquals("a\n\nb", plainDescription("a\r\n\r\n\r\n   \r\nb"))
    }

    @Test
    fun `angle brackets that are not a tag keep their text`() {
        assertEquals("We <3 maps and rank > 1000", plainDescription("We <3 maps and rank > 1000"))
        assertEquals("a < b > c", plainDescription("a < b > c"))
        assertEquals("</3 sad > happy", plainDescription("</3 sad > happy"))
    }

    @Test
    fun `opening closing and comment tags are still dropped`() {
        assertEquals("a b c", plainDescription("a <span class=\"x\">b</span><!-- x --> c"))
        assertEquals("hi", plainDescription("<!DOCTYPE html>hi"))
    }

    @Test
    fun `links and emails in angle brackets are not tags`() {
        assertEquals("Join <https://discord.gg/abc>", plainDescription("Join <https://discord.gg/abc>"))
        assertEquals("Mail <user@mail.com>", plainDescription("Mail <user@mail.com>"))
    }

    @Test
    fun `real tags with names digits and attributes are dropped`() {
        assertEquals("a\nb", plainDescription("a<br/>b"))
        assertEquals("abc", plainDescription("<b>a</b><h1>b</h1>c"))
        assertEquals("see link", plainDescription("see <a href=\"https://x.y\">link</a>"))
    }

    @Test
    fun `a long run of tag like openings is processed fast`() {
        val raw = "<a".repeat(100_000)
        val start = System.nanoTime()
        val result = plainDescription(raw)
        val millis = (System.nanoTime() - start) / 1_000_000
        assertEquals(raw, result)
        assertTrue(millis < 2_000, "took $millis ms")
    }

    @Test
    fun `a long run of open angle brackets is processed fast`() {
        val raw = "<".repeat(100_000)
        val start = System.nanoTime()
        val result = plainDescription(raw)
        val millis = (System.nanoTime() - start) / 1_000_000
        assertEquals(raw, result)
        assertTrue(millis < 2_000, "took $millis ms")
    }

    @Test
    fun `many unclosed script tags are processed fast`() {
        val raw = "<script>".repeat(20_000)
        val start = System.nanoTime()
        val result = plainDescription(raw)
        val millis = (System.nanoTime() - start) / 1_000_000
        assertEquals("", result)
        assertTrue(millis < 2_000, "took $millis ms")
    }
}
