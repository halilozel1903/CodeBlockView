package com.halilozel.codeblockview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KotlinSyntaxTest {
    @Test
    fun highlightingDoesNotTreatCommentsOrStringsAsKeywords() {
        val source = "/* outer /* val */ fun */ val msg = \"fun // 123\" // class"
        val tokens = KotlinSyntax.tokens(source)
        assertEquals(listOf(KotlinSyntax.Kind.COMMENT, KotlinSyntax.Kind.KEYWORD,
            KotlinSyntax.Kind.STRING, KotlinSyntax.Kind.COMMENT), tokens.map { it.kind })
        assertEquals("val", source.substring(tokens[1].start, tokens[1].end))
        assertTrue(tokens.zipWithNext().all { (a, b) -> a.end <= b.start })
    }

    @Test
    fun rawStringsEscapesAndUnfinishedCodeHaveSafeRanges() {
        val source = "val raw = \"\"\"fun \"hi\" \"\"\"\nval s = \"escaped \\\" quote\"\n/* unfinished"
        val tokens = KotlinSyntax.tokens(source)
        assertEquals(2, tokens.count { it.kind == KotlinSyntax.Kind.STRING })
        assertEquals(KotlinSyntax.Kind.COMMENT, tokens.last().kind)
        assertEquals(source.length, tokens.last().end)
        assertTrue(tokens.all { it.start >= 0 && it.end <= source.length && it.start < it.end })
    }

    @Test
    fun templatesWithStringsStayOneString() {
        assertEquals(listOf("val", "\"Hi \${names[\"a\"] ?: run { \"?\" }}!\"", "// end"), highlighted("val s = \"Hi \${names[\"a\"] ?: run { \"?\" }}!\" // end"))
    }

    @Test
    fun rawStringsCanEndWithAQuote() {
        assertEquals(listOf("val", "\"\"\"say \"hi\"\"\"\"", "val"), highlighted("val s = \"\"\"say \"hi\"\"\"\"\nval t"))
    }

    @Test
    fun anUnfinishedStringDoesNotColorTheNextLines() {
        assertEquals(listOf("val", "\"open", "val", "'", "fun"), highlighted("val a = \"open\nval b = '\nfun c()"))
    }

    @Test
    fun numbers() {
        assertEquals(listOf("2.5f", "1e-3", "0xFF", "1_000L"), highlighted("2.5f 1e-3 0xFF 1_000L"))
        assertEquals(listOf("1", "9", "5", "0xE", "1"), highlighted("1..9 5.toString() 0xE-1"))
    }

    private fun highlighted(source: String) = KotlinSyntax.tokens(source).map { source.substring(it.start, it.end) }
}
