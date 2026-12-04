package com.sargam.player.domain

import com.sargam.player.core.lyrics.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Test

class LrcParserTest {

    @Test
    fun parse_twoDigitMilliseconds() {
        val lrc = """
            [00:12.34]First line
            [01:05.89]Second line
        """.trimIndent()

        val lines = LrcParser.parse(lrc)
        assertEquals(2, lines.size)
        assertEquals(12340L, lines[0].timestampMs)
        assertEquals("First line", lines[0].text)
        assertEquals(65890L, lines[1].timestampMs)
        assertEquals("Second line", lines[1].text)
    }

    @Test
    fun parse_threeDigitMilliseconds() {
        val lrc = """
            [00:15.500]Line with 500ms
            [02:01.075]Line with 75ms
        """.trimIndent()

        val lines = LrcParser.parse(lrc)
        assertEquals(2, lines.size)
        assertEquals(15500L, lines[0].timestampMs)
        assertEquals("Line with 500ms", lines[0].text)
        assertEquals(121075L, lines[1].timestampMs)
        assertEquals("Line with 75ms", lines[1].text)
    }

    @Test
    fun parse_multipleTimestampsPerLine() {
        val lrc = """
            [00:10.00][00:20.00]Chorus repeats here
        """.trimIndent()

        val lines = LrcParser.parse(lrc)
        assertEquals(2, lines.size)
        assertEquals(10000L, lines[0].timestampMs)
        assertEquals("Chorus repeats here", lines[0].text)
        assertEquals(20000L, lines[1].timestampMs)
        assertEquals("Chorus repeats here", lines[1].text)
    }

    @Test
    fun parse_positiveOffsetTag_shiftsTimestampsForward() {
        val lrc = """
            [offset:+500]
            [00:05.00]Shifted line
        """.trimIndent()

        val lines = LrcParser.parse(lrc)
        assertEquals(1, lines.size)
        assertEquals(5500L, lines[0].timestampMs)
        assertEquals("Shifted line", lines[0].text)
    }

    @Test
    fun parse_negativeOffsetTag_shiftsTimestampsBackward_clampedToZero() {
        val lrc = """
            [offset:-1000]
            [00:00.50]Very early line
            [00:03.00]Later line
        """.trimIndent()

        val lines = LrcParser.parse(lrc)
        assertEquals(2, lines.size)
        assertEquals(0L, lines[0].timestampMs) // 500 - 1000 = -500 clamped to 0
        assertEquals(2000L, lines[1].timestampMs) // 3000 - 1000 = 2000
    }

    @Test
    fun parse_emptyAndMetadataLines_ignoredGracefully() {
        val lrc = """
            [ti:Test Title]
            [ar:Test Artist]
            [al:Test Album]
            
            [00:02.00]Real lyric
            
            [by:Contributor]
        """.trimIndent()

        val lines = LrcParser.parse(lrc)
        assertEquals(1, lines.size)
        assertEquals(2000L, lines[0].timestampMs)
        assertEquals("Real lyric", lines[0].text)
    }

    @Test
    fun findActiveLineIndex_correctBinarySearch() {
        val lrc = """
            [00:10.00]Line 1
            [00:20.00]Line 2
            [00:30.00]Line 3
        """.trimIndent()

        val lines = LrcParser.parse(lrc)

        assertEquals(-1, LrcParser.findActiveLineIndex(lines, 5000L))
        assertEquals(0, LrcParser.findActiveLineIndex(lines, 10000L))
        assertEquals(0, LrcParser.findActiveLineIndex(lines, 15000L))
        assertEquals(1, LrcParser.findActiveLineIndex(lines, 20000L))
        assertEquals(1, LrcParser.findActiveLineIndex(lines, 25000L))
        assertEquals(2, LrcParser.findActiveLineIndex(lines, 30000L))
        assertEquals(2, LrcParser.findActiveLineIndex(lines, 50000L))
    }
}
