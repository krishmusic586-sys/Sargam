package com.sargam.player.domain

import com.sargam.player.domain.util.DropReason
import com.sargam.player.domain.util.MusicQualityFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MusicQualityFilterTest {

    private val defaultLanguages = setOf("Hindi", "English")

    @Before
    fun setup() {
        // Pre-register test artist audiences
        MusicQualityFilter.registerArtistAudience("arijit singh", 42_000_000L)
        MusicQualityFilter.registerArtistAudience("taylor swift", 60_000_000L)
        MusicQualityFilter.registerArtistAudience("the weeknd", 36_000_000L)
        MusicQualityFilter.registerArtistAudience("shreya ghoshal", 22_000_000L)
        MusicQualityFilter.registerArtistAudience("diljit dosanjh", 14_000_000L)
        MusicQualityFilter.registerArtistAudience("pritam", 15_000_000L)
        MusicQualityFilter.registerArtistAudience("small regional artist", 60_000L)
        MusicQualityFilter.registerArtistAudience("tiny artist", 10_000L)
    }

    // 1. Devotional drops
    @Test
    fun devotional_durgaAmritwani_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Durga Amritwani",
            artist = "Anuradha Paudwal",
            artistBrowseId = "UC_anuradha",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.DEVOTIONAL, result.reason)
    }

    @Test
    fun devotional_hanumanChalisa_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Shree Hanuman Chalisa",
            artist = "Hariharan",
            artistBrowseId = "UC_hariharan",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.DEVOTIONAL, result.reason)
    }

    @Test
    fun devotional_shivBhajan_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Shiv Bhajan Mahadev",
            artist = "Lakhbir Singh Lakkha",
            artistBrowseId = "UC_lakkha",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.DEVOTIONAL, result.reason)
    }

    @Test
    fun devotional_ganeshAarti_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Jai Ganesh Jai Ganesh Deva Aarti",
            artist = "Traditional",
            artistBrowseId = "UC_trad",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.DEVOTIONAL, result.reason)
    }

    @Test
    fun devotional_krishnaBhaktiKirtan_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Radhe Radhe Krishna Kirtan",
            artist = "Bhakti Sangeet",
            artistBrowseId = "UC_bhakti",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.DEVOTIONAL, result.reason)
    }

    @Test
    fun devotional_mataJagran_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Maiya Ka Jagran",
            artist = "Narendra Chanchal",
            artistBrowseId = "UC_chanchal",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.DEVOTIONAL, result.reason)
    }

    // 2. AI / Blocklist drops
    @Test
    fun blocklist_ranjanEcho_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Romantic Mashup 2026",
            artist = "Ranjan Echo",
            artistBrowseId = "UC_ranjan_echo",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.BLOCKLIST, result.reason)
    }

    @Test
    fun blocklist_echoSuffix_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Sad Song Reverb",
            artist = "Deepak Echo",
            artistBrowseId = "UC_deepak_echo",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.BLOCKLIST, result.reason)
    }

    @Test
    fun blocklist_sunoAi_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Futuristic Beats",
            artist = "Suno AI Music",
            artistBrowseId = "UC_suno",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.BLOCKLIST, result.reason)
    }

    @Test
    fun blocklist_udioAi_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Pop Synthetic Generation",
            artist = "Udio Creator",
            artistBrowseId = "UC_udio",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.BLOCKLIST, result.reason)
    }

    @Test
    fun blocklist_lofiFactory_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Midnight Rain Lofi",
            artist = "Lofi Factory Records",
            artistBrowseId = "UC_lofi_fac",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.BLOCKLIST, result.reason)
    }

    @Test
    fun blocklist_userHiddenArtist_isDropped() {
        val hidden = setOf("Bad Singer", "Annoying Band")
        val result = MusicQualityFilter.checkQuality(
            title = "Summer Jam",
            artist = "Bad Singer",
            artistBrowseId = "UC_badsinger",
            hiddenArtists = hidden,
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.BLOCKLIST, result.reason)
    }

    // 3. Bhojpuri conditional filter
    @Test
    fun bhojpuri_piyawaHamar_droppedWhenMultiLanguage() {
        val result = MusicQualityFilter.checkQuality(
            title = "Piyawa Hamar Milal Ba",
            artist = "Khesari Lal Yadav",
            artistBrowseId = "UC_khesari",
            selectedLanguages = setOf("Hindi", "English", "Bhojpuri")
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.BHOJPURI, result.reason)
    }

    @Test
    fun bhojpuri_kamariyaSong_droppedWhenHindiOnly() {
        val result = MusicQualityFilter.checkQuality(
            title = "Lollypop Lagelu Kamariya",
            artist = "Pawan Singh",
            artistBrowseId = "UC_pawan",
            selectedLanguages = setOf("Hindi")
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.BHOJPURI, result.reason)
    }

    @Test
    fun bhojpuri_arkestraSong_droppedWhenEnglishOnly() {
        val result = MusicQualityFilter.checkQuality(
            title = "Arkestra Dhamaka 2026",
            artist = "Shilpi Raj",
            artistBrowseId = "UC_shilpi",
            selectedLanguages = setOf("English")
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.BHOJPURI, result.reason)
    }

    @Test
    fun bhojpuri_allowedWhenBhojpuriIsUserOnlyLanguage() {
        // User explicitly tapped Bhojpuri as their ONLY language
        MusicQualityFilter.registerArtistAudience("khesari lal yadav", 8_000_000L)
        val result = MusicQualityFilter.checkQuality(
            title = "Piyawa Hamar",
            artist = "Khesari Lal Yadav",
            artistBrowseId = "UC_khesari_real",
            selectedLanguages = setOf("Bhojpuri")
        )
        assertTrue(result.isAllowed)
    }

    // 4. Compilations / low-quality / remix drops
    @Test
    fun compilation_megaJukebox_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Bollywood Superhit Mega Jukebox 2026",
            artist = "T-Series",
            artistBrowseId = "UC_tseries",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.COMPILATION, result.reason)
    }

    @Test
    fun compilation_slowedReverb_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Kesariya (Slowed + Reverb)",
            artist = "Arijit Singh",
            artistBrowseId = "UC_arijit",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.COMPILATION, result.reason)
    }

    @Test
    fun compilation_lofiRemix_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Channa Mereya (Lo-Fi Remix)",
            artist = "Arijit Singh",
            artistBrowseId = "UC_arijit",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.COMPILATION, result.reason)
    }

    @Test
    fun compilation_karaoke_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Tum Hi Ho (Karaoke Track with Lyrics)",
            artist = "Arijit Singh",
            artistBrowseId = "UC_arijit",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.COMPILATION, result.reason)
    }

    @Test
    fun compilation_8dAudio_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Apna Bana Le (8D Audio)",
            artist = "Arijit Singh",
            artistBrowseId = "UC_arijit",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.COMPILATION, result.reason)
    }

    @Test
    fun compilation_spedUp_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Blinding Lights (Sped Up Nightcore)",
            artist = "The Weeknd",
            artistBrowseId = "UC_weeknd",
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.COMPILATION, result.reason)
    }

    // 5. Duplicates
    @Test
    fun duplicate_secondOccurrence_isDropped() {
        val seen = mutableSetOf<String>()
        val first = MusicQualityFilter.checkQuality(
            title = "Kesariya",
            artist = "Arijit Singh",
            artistBrowseId = "UC_arijit",
            selectedLanguages = defaultLanguages,
            seenTitlesOrIds = seen
        )
        assertTrue(first.isAllowed)

        val second = MusicQualityFilter.checkQuality(
            title = "Kesariya",
            artist = "Arijit Singh",
            artistBrowseId = "UC_arijit",
            selectedLanguages = defaultLanguages,
            seenTitlesOrIds = seen
        )
        assertFalse(second.isAllowed)
        assertEquals(DropReason.DUPLICATE, second.reason)
    }

    // 6. Allow-list rule: browseId and subscribers
    @Test
    fun allowList_missingBrowseId_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Nice Song",
            artist = "Unknown Creator",
            artistBrowseId = null,
            subscriberCount = 200_000L,
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.NO_BROWSE_ID, result.reason)
    }

    @Test
    fun allowList_invalidBrowseId_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Nice Song",
            artist = "Unknown Creator",
            artistBrowseId = "short", // length < 10, not starting with UC
            subscriberCount = 200_000L,
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.NO_BROWSE_ID, result.reason)
    }

    @Test
    fun allowList_unknownSubscribers_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Obscure Track",
            artist = "Unregistered Singer",
            artistBrowseId = "UC_unregistered_channel_123",
            subscriberCount = null, // Unknown subscribers, must not guess
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.LOW_SUBS, result.reason)
    }

    @Test
    fun allowList_lowSubscribersRegional_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Local Indie Track",
            artist = "tiny artist", // 10K subs < 50K regional threshold
            artistBrowseId = "UC_tiny_artist_channel",
            isGlobalSection = false,
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.LOW_SUBS, result.reason)
    }

    @Test
    fun allowList_lowSubscribersGlobal_isDropped() {
        val result = MusicQualityFilter.checkQuality(
            title = "Small English Song",
            artist = "small regional artist", // 60K subs >= 50K regional but < 100K global threshold
            artistBrowseId = "UC_small_regional_artist",
            isGlobalSection = true, // Global requires 100K
            selectedLanguages = defaultLanguages
        )
        assertFalse(result.isAllowed)
        assertEquals(DropReason.LOW_SUBS, result.reason)
    }

    // 7. REAL ARTISTS MUST PASS
    @Test
    fun realArtist_arijitSingh_kesariya_PASSES() {
        val result = MusicQualityFilter.checkQuality(
            title = "Kesariya",
            artist = "Arijit Singh",
            artistBrowseId = "UC_arijit_singh_official",
            isGlobalSection = false,
            selectedLanguages = defaultLanguages
        )
        assertTrue(result.isAllowed)
    }

    @Test
    fun realArtist_taylorSwift_cruelSummer_PASSES() {
        val result = MusicQualityFilter.checkQuality(
            title = "Cruel Summer",
            artist = "Taylor Swift",
            artistBrowseId = "UC_taylor_swift_official",
            isGlobalSection = true,
            selectedLanguages = defaultLanguages
        )
        assertTrue(result.isAllowed)
    }

    @Test
    fun realArtist_theWeeknd_blindingLights_PASSES() {
        val result = MusicQualityFilter.checkQuality(
            title = "Blinding Lights",
            artist = "The Weeknd",
            artistBrowseId = "UC_the_weeknd_official",
            isGlobalSection = true,
            selectedLanguages = defaultLanguages
        )
        assertTrue(result.isAllowed)
    }

    @Test
    fun realArtist_shreyaGhoshal_sunnRahaHai_PASSES() {
        val result = MusicQualityFilter.checkQuality(
            title = "Sunn Raha Hai",
            artist = "Shreya Ghoshal",
            artistBrowseId = "UC_shreya_ghoshal_official",
            isGlobalSection = false,
            selectedLanguages = defaultLanguages
        )
        assertTrue(result.isAllowed)
    }

    @Test
    fun realArtist_diljitDosanjh_lover_PASSES() {
        val result = MusicQualityFilter.checkQuality(
            title = "Lover",
            artist = "Diljit Dosanjh",
            artistBrowseId = "UC_diljit_dosanjh_official",
            isGlobalSection = false,
            selectedLanguages = defaultLanguages
        )
        assertTrue(result.isAllowed)
    }
}
