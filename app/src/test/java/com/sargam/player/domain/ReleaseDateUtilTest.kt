package com.sargam.player.domain

import com.sargam.player.domain.util.ReleaseDateUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ReleaseDateUtilTest {

    // Fix reference time: 2026-11-13 12:00:00 UTC
    private val referenceNowMs: Long = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        set(2026, Calendar.NOVEMBER, 13, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    // 1. Confirmed Dates (within 45 days)
    @Test
    fun parseReleaseDate_fullDateOct28_within45Days() {
        val parsed = ReleaseDateUtil.parseReleaseDate("October 28, 2026", referenceNowMs)
        assertNotNull(parsed)
        assertEquals("Oct 28, 2026", parsed!!.formattedDate)
        assertEquals(16, parsed.daysAgo)
        assertTrue(parsed.daysAgo in 0..45)
    }

    @Test
    fun parseReleaseDate_abbreviatedNov02_within45Days() {
        val parsed = ReleaseDateUtil.parseReleaseDate("Nov 02, 2026", referenceNowMs)
        assertNotNull(parsed)
        assertEquals("Nov 02, 2026", parsed!!.formattedDate)
        assertEquals(11, parsed.daysAgo)
        assertTrue(parsed.daysAgo in 0..45)
    }

    @Test
    fun parseReleaseDate_relativeDaysAgo_within45Days() {
        val parsed = ReleaseDateUtil.parseReleaseDate("3 days ago", referenceNowMs)
        assertNotNull(parsed)
        assertEquals(3, parsed!!.daysAgo)
        assertTrue(parsed.daysAgo in 0..45)
    }

    @Test
    fun parseReleaseDate_relativeWeeksAgo_within45Days() {
        val parsed = ReleaseDateUtil.parseReleaseDate("2 weeks ago", referenceNowMs)
        assertNotNull(parsed)
        assertEquals(14, parsed!!.daysAgo)
        assertTrue(parsed.daysAgo in 0..45)
    }

    @Test
    fun parseReleaseDate_yesterday_within45Days() {
        val parsed = ReleaseDateUtil.parseReleaseDate("yesterday", referenceNowMs)
        assertNotNull(parsed)
        assertEquals(1, parsed!!.daysAgo)
        assertTrue(parsed.daysAgo in 0..45)
    }

    // 2. Confirmed Dates (between 46 and 90 days - for fallback window)
    @Test
    fun parseReleaseDate_sep20_between46And90Days() {
        val parsed = ReleaseDateUtil.parseReleaseDate("September 20, 2026", referenceNowMs)
        assertNotNull(parsed)
        assertEquals("Sep 20, 2026", parsed!!.formattedDate)
        assertEquals(54, parsed.daysAgo)
        assertTrue(parsed.daysAgo > 45)
        assertTrue(parsed.daysAgo <= 90)
    }

    @Test
    fun parseReleaseDate_twoMonthsAgo_between46And90Days() {
        val parsed = ReleaseDateUtil.parseReleaseDate("2 months ago", referenceNowMs)
        assertNotNull(parsed)
        assertEquals(60, parsed!!.daysAgo)
        assertTrue(parsed.daysAgo > 45)
        assertTrue(parsed.daysAgo <= 90)
    }

    // 3. Old Releases (> 90 days - must be dropped)
    @Test
    fun parseReleaseDate_may2026_exceeds90Days() {
        val parsed = ReleaseDateUtil.parseReleaseDate("May 10, 2026", referenceNowMs)
        assertNotNull(parsed)
        assertTrue(parsed!!.daysAgo > 90)
    }

    @Test
    fun parseReleaseDate_fiveMonthsAgo_exceeds90Days() {
        val parsed = ReleaseDateUtil.parseReleaseDate("5 months ago", referenceNowMs)
        assertNotNull(parsed)
        assertTrue(parsed!!.daysAgo > 90)
    }

    // 4. Bare Years and Unconfirmed Dates MUST return null
    @Test
    fun parseReleaseDate_bareYear2026_returnsNull() {
        val parsed = ReleaseDateUtil.parseReleaseDate("2026", referenceNowMs)
        assertNull(parsed)
    }

    @Test
    fun parseReleaseDate_albumBareYear_returnsNull() {
        val parsed = ReleaseDateUtil.parseReleaseDate("Album • 2026", referenceNowMs)
        assertNull(parsed)
    }

    @Test
    fun parseReleaseDate_singleBareYear_returnsNull() {
        val parsed = ReleaseDateUtil.parseReleaseDate("Single • 2026", referenceNowMs)
        assertNull(parsed)
    }

    @Test
    fun parseReleaseDate_emptyString_returnsNull() {
        val parsed = ReleaseDateUtil.parseReleaseDate("", referenceNowMs)
        assertNull(parsed)
    }

    @Test
    fun parseReleaseDate_randomString_returnsNull() {
        val parsed = ReleaseDateUtil.parseReleaseDate("Unknown Soundtrack Audio", referenceNowMs)
        assertNull(parsed)
    }
}
