package com.sargam.player.domain.util

import com.sargam.player.core.logging.AppLog
import org.json.JSONObject

enum class DropReason(val code: String) {
    NO_BROWSE_ID("no-browseId"),
    LOW_SUBS("low-subs"),
    BLOCKLIST("blocklist"),
    DEVOTIONAL("devotional"),
    BHOJPURI("bhojpuri"),
    COMPILATION("compilation"),
    DUPLICATE("duplicate")
}

data class FilterResult(
    val isAllowed: Boolean,
    val reason: DropReason? = null
)

object MusicQualityFilter {

    private val DEVOTIONAL_KEYWORDS = listOf(
        "aarti", "arti", "chalisa", "bhajan", "mantra", "amritwani", "amritvani",
        "jagran", "stotram", "stuti", "mata", "maiya", "durga", "ganesh", "hanuman",
        "shiv", "sai baba", "bhakti", "devotional", "kirtan", "katha", "ramleela",
        "shri ram", "mahadev", "bholenath", "laxmi", "radha", "vrindavan"
    )

    private val BHOJPURI_KEYWORDS = listOf(
        "bhojpuri", "piyawa", "hamar", "khesari", "pawan singh", "nirahua",
        "shilpi raj", "choliya", "kamariya", "bhatar", "saiyan", "lagelu",
        "chhotu chhalia", "arkestra", "bhojpuri song", "bhojpuri gana",
        "didiya", "bhouji"
    )

    private val COMPILATION_KEYWORDS = listOf(
        "compilation", "jukebox", "slowed", "reverb", "slowed + reverb",
        "slowed and reverb", "lofi remix", "lo-fi remix", "karaoke", "8d",
        "8d audio", "sped up", "speed up", "mega mix", "full album",
        "greatest hits collection", "remix mashup", "non stop", "nonstop"
    )

    private val DEFAULT_BLOCKED_NAMES = listOf(
        "Ranjan Echo", "Echo Music", "Bhakti Sagar", "T-Series Bhakti Sagar",
        "Wave Bhakti", "Amritwani", "Amritvani", "Bhakti Song", "Bhakti Bhajan",
        "AI Music", "AI Song", "AI Cover", "Suno", "Suno AI", "Udio", "Udio AI",
        "Lofi Factory", "Lofi Music Factory", "Slowed Reverb Hub", "8D Music Vibes",
        "Jukebox Music", "Mega Jukebox", "Superhit Bhajan"
    )

    private val DEFAULT_BLOCKED_SUFFIXES = listOf(
        "echo", " echo", " ai", "_ai", "-ai", " suno", " udio", " lofi factory", " factory"
    )

    private val DEFAULT_BLOCKED_PREFIXES = listOf(
        "bhakti sagar", "amritwani", "amritvani", "shree cassette", "bhajan sagar", "divine bhakti"
    )

    private val DEFAULT_BLOCKED_PATTERNS = listOf(
        Regex(".*\\becho\\b.*", RegexOption.IGNORE_CASE),
        Regex(".*\\bsuno(\\s*ai)?\\b.*", RegexOption.IGNORE_CASE),
        Regex(".*\\budio(\\s*ai)?\\b.*", RegexOption.IGNORE_CASE),
        Regex(".*\\blofi\\s*factory\\b.*", RegexOption.IGNORE_CASE),
        Regex(".*\\bbhakti\\s*sagar\\b.*", RegexOption.IGNORE_CASE),
        Regex(".*\\bamritwani\\b.*", RegexOption.IGNORE_CASE),
        Regex(".*\\bamritvani\\b.*", RegexOption.IGNORE_CASE),
        Regex(".*\\b(ai|a\\.i\\.)\\s*(cover|song|music|generated)\\b.*", RegexOption.IGNORE_CASE)
    )

    private val blockedNames = mutableSetOf<String>().apply { addAll(DEFAULT_BLOCKED_NAMES.map { it.lowercase() }) }
    private val blockedSuffixes = mutableListOf<String>().apply { addAll(DEFAULT_BLOCKED_SUFFIXES.map { it.lowercase() }) }
    private val blockedPrefixes = mutableListOf<String>().apply { addAll(DEFAULT_BLOCKED_PREFIXES.map { it.lowercase() }) }
    private val blockedPatterns = mutableListOf<Regex>().apply { addAll(DEFAULT_BLOCKED_PATTERNS) }

    // In-memory verified artist audience registry (subscriber count cache)
    private val verifiedAudienceRegistry = java.util.concurrent.ConcurrentHashMap<String, Long>().apply {
        // Indian / Regional Artists
        put("arijit singh", 42_000_000L)
        put("pritam", 15_000_000L)
        put("shreya ghoshal", 22_000_000L)
        put("atif aslam", 20_000_000L)
        put("diljit dosanjh", 14_000_000L)
        put("anirudh ravichander", 10_000_000L)
        put("karan aujla", 8_000_000L)
        put("ar rahman", 18_000_000L)
        put("a.r. rahman", 18_000_000L)
        put("badshah", 16_000_000L)
        put("sidhu moose wala", 24_000_000L)
        put("yo yo honey singh", 17_000_000L)
        put("sonu nigam", 7_000_000L)
        put("sunidhi chauhan", 5_000_000L)
        put("jubin nautiyal", 12_000_000L)
        put("neha kakkar", 15_000_000L)
        put("vishal mishra", 4_000_000L)
        put("sachin-jigar", 3_000_000L)
        put("amit trivedi", 2_500_000L)
        put("kk", 3_000_000L)
        put("shaan", 2_000_000L)
        put("lucky ali", 1_500_000L)
        put("king", 5_000_000L)
        put("mc stan", 6_000_000L)
        put("divine", 7_000_000L)
        put("raftaar", 4_000_000L)
        put("seedhe maut", 1_200_000L)
        put("kr\$na", 1_500_000L)
        put("armaan malik", 8_000_000L)
        put("darshan raval", 9_000_000L)
        put("santhosh narayanan", 2_000_000L)
        put("sid sriram", 3_500_000L)
        put("shashwat sachdev", 1_000_000L)
        put("jasleen royal", 2_000_000L)
        put("b praak", 6_000_000L)
        put("tanishk bagchi", 4_000_000L)
        put("mithoon", 2_000_000L)
        put("alka yagnik", 10_000_000L)
        put("udit narayan", 5_000_000L)
        put("kumar sanu", 6_000_000L)
        put("lata mangeshkar", 8_000_000L)
        put("kishore kumar", 7_000_000L)
        put("mohammed rafi", 6_000_000L)
        put("jagjit singh", 3_000_000L)
        put("mohit chauhan", 2_000_000L)

        // Global / World Artists
        put("taylor swift", 60_000_000L)
        put("the weeknd", 36_000_000L)
        put("ariana grande", 54_000_000L)
        put("dua lipa", 24_000_000L)
        put("olivia rodrigo", 14_000_000L)
        put("bts", 78_000_000L)
        put("blackpink", 95_000_000L)
        put("billie eilish", 51_000_000L)
        put("ed sheeran", 55_000_000L)
        put("bruno mars", 40_000_000L)
        put("post malone", 27_000_000L)
        put("justin bieber", 74_000_000L)
        put("drake", 30_000_000L)
        put("coldplay", 29_000_000L)
        put("eminem", 62_000_000L)
        put("sabrina carpenter", 15_000_000L)
        put("chappell roan", 4_000_000L)
        put("travis scott", 18_000_000L)
        put("sza", 12_000_000L)
        put("kendrick lamar", 16_000_000L)
        put("maroon 5", 37_000_000L)
        put("imagine dragons", 32_000_000L)
        put("adele", 30_000_000L)
        put("rihanna", 43_000_000L)
        put("katy perry", 45_000_000L)
        put("beyonce", 27_000_000L)
        put("harry styles", 16_000_000L)
        put("sam smith", 16_000_000L)
        put("sia", 23_000_000L)
        put("shawn mendes", 30_000_000L)
        put("alan walker", 46_000_000L)
        put("marshmello", 57_000_000L)
        put("david guetta", 26_000_000L)
        put("calvin harris", 19_000_000L)
        put("avicii", 21_000_000L)
        put("charlie puth", 22_000_000L)
        put("lady gaga", 24_000_000L)
        put("selena gomez", 34_000_000L)
    }

    val latestStats = java.util.concurrent.ConcurrentHashMap<String, SectionFilterStats>()

    fun registerArtistAudience(artistNameOrBrowseId: String, subscriberCount: Long) {
        val clean = artistNameOrBrowseId.trim().lowercase()
        if (clean.isNotBlank() && subscriberCount > 0) {
            verifiedAudienceRegistry[clean] = subscriberCount
        }
    }

    fun getRegisteredAudience(artistNameOrBrowseId: String): Long? {
        val clean = artistNameOrBrowseId.trim().lowercase()
        return verifiedAudienceRegistry[clean]
    }

    fun loadBlockedAssets(jsonString: String) {
        try {
            val root = JSONObject(jsonString)
            val namesArr = root.optJSONArray("blockedNames")
            if (namesArr != null) {
                for (i in 0 until namesArr.length()) {
                    val n = namesArr.optString(i).trim().lowercase()
                    if (n.isNotBlank()) blockedNames.add(n)
                }
            }
            val suffixesArr = root.optJSONArray("blockedSuffixes")
            if (suffixesArr != null) {
                for (i in 0 until suffixesArr.length()) {
                    val s = suffixesArr.optString(i).trim().lowercase()
                    if (s.isNotBlank()) blockedSuffixes.add(s)
                }
            }
            val prefixesArr = root.optJSONArray("blockedPrefixes")
            if (prefixesArr != null) {
                for (i in 0 until prefixesArr.length()) {
                    val p = prefixesArr.optString(i).trim().lowercase()
                    if (p.isNotBlank()) blockedPrefixes.add(p)
                }
            }
            val patternsArr = root.optJSONArray("blockedPatterns")
            if (patternsArr != null) {
                for (i in 0 until patternsArr.length()) {
                    val regexStr = patternsArr.optString(i)
                    if (regexStr.isNotBlank()) {
                        runCatching {
                            blockedPatterns.add(Regex(regexStr, RegexOption.IGNORE_CASE))
                        }
                    }
                }
            }
        } catch (e: Exception) {
            AppLog.w("QUALITY_FILTER", "Error loading blocked assets json: ${e.message}")
        }
    }

    fun isDevotional(title: String, artist: String, channelName: String? = null): Boolean {
        val text = "${title.lowercase()} ${artist.lowercase()} ${channelName?.lowercase().orEmpty()}"
        return DEVOTIONAL_KEYWORDS.any { keyword ->
            if (keyword.length <= 4) {
                // Short keywords must match as whole word to avoid matching "artist", "automation", "shivering", etc.
                Regex("""\b${Regex.escape(keyword)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
            } else {
                text.contains(keyword)
            }
        }
    }

    fun isBhojpuri(title: String, artist: String): Boolean {
        val text = "${title.lowercase()} ${artist.lowercase()}"
        return BHOJPURI_KEYWORDS.any { text.contains(it) }
    }

    fun isCompilationOrLowQuality(title: String, artist: String): Boolean {
        val text = "${title.lowercase()} ${artist.lowercase()}"
        return COMPILATION_KEYWORDS.any { text.contains(it) }
    }

    fun isBlocked(title: String, artist: String, channelName: String? = null, hiddenArtists: Set<String> = emptySet()): Boolean {
        val artistLower = artist.trim().lowercase()
        val channelLower = channelName?.trim()?.lowercase().orEmpty()
        val titleLower = title.trim().lowercase()

        // 1. User hidden artists
        if (hiddenArtists.any { it.equals(artist, ignoreCase = true) || it.equals(channelName, ignoreCase = true) }) {
            return true
        }

        // 2. Blocked exact names
        if (blockedNames.contains(artistLower) || (channelLower.isNotBlank() && blockedNames.contains(channelLower))) {
            return true
        }

        // 3. Blocked suffixes (e.g. "Echo", "AI", "Suno", "Udio", "Lofi Factory")
        if (blockedSuffixes.any { artistLower.endsWith(it) || channelLower.endsWith(it) }) {
            return true
        }

        // 4. Blocked prefixes (e.g. "Bhakti Sagar", "Amritwani")
        if (blockedPrefixes.any { artistLower.startsWith(it) || channelLower.startsWith(it) }) {
            return true
        }

        // 5. Blocked regex patterns
        val combined = "$artistLower $channelLower $titleLower"
        if (blockedPatterns.any { it.matches(artistLower) || it.matches(channelLower) || it.matches(combined) }) {
            return true
        }

        return false
    }

    fun parseSubscriberCount(text: String?): Long? {
        if (text.isNullOrBlank()) return null
        val clean = text.trim().lowercase().replace(",", "")
        val regex = Regex("""([0-9]+(?:\.[0-9]+)?)\s*([km])?""")
        val match = regex.find(clean) ?: return null
        val number = match.groupValues[1].toDoubleOrNull() ?: return null
        val suffix = match.groupValues[2]
        val multiplier = when (suffix) {
            "m" -> 1_000_000.0
            "k" -> 1_000.0
            else -> 1.0
        }
        return (number * multiplier).toLong()
    }

    /**
     * Master multi-layer quality evaluation function used across all Home sections.
     */
    fun checkQuality(
        title: String,
        artist: String,
        artistBrowseId: String?,
        subscriberCount: Long? = null,
        isGlobalSection: Boolean = false,
        selectedLanguages: Set<String> = setOf("Hindi", "English"),
        hiddenArtists: Set<String> = emptySet(),
        channelName: String? = null,
        seenTitlesOrIds: MutableSet<String>? = null
    ): FilterResult {
        if (title.isBlank() || artist.isBlank()) {
            return FilterResult(false, DropReason.NO_BROWSE_ID)
        }

        // 1. Duplicate check
        val dedupeKey = "${title.trim().lowercase()}###${artist.trim().lowercase()}"
        if (seenTitlesOrIds != null) {
            if (seenTitlesOrIds.contains(dedupeKey)) {
                return FilterResult(false, DropReason.DUPLICATE)
            }
            seenTitlesOrIds.add(dedupeKey)
        }

        // 2. Devotional / Bhakti filter
        if (isDevotional(title, artist, channelName)) {
            return FilterResult(false, DropReason.DEVOTIONAL)
        }

        // 3. Blocklist (AI generators, known spam uploaders, user hidden artists)
        if (isBlocked(title, artist, channelName, hiddenArtists)) {
            return FilterResult(false, DropReason.BLOCKLIST)
        }

        // 4. Bhojpuri filter: only allow Bhojpuri if user selected ONLY Bhojpuri
        val isBhojpuriOnly = selectedLanguages.size == 1 && selectedLanguages.first().equals("Bhojpuri", ignoreCase = true)
        if (!isBhojpuriOnly && isBhojpuri(title, artist)) {
            return FilterResult(false, DropReason.BHOJPURI)
        }

        // 5. Compilations, jukebox, slowed, reverb, lofi remix, 8D, karaoke, sped up
        if (isCompilationOrLowQuality(title, artist)) {
            return FilterResult(false, DropReason.COMPILATION)
        }

        // 5b. Non-official topic duplicate or raw channel upload
        if (artist.contains("- Topic", ignoreCase = true) || channelName?.contains("- Topic", ignoreCase = true) == true) {
            val cleanTitle = title.lowercase()
            if (cleanTitle.contains("remix") || cleanTitle.contains("mashup") || cleanTitle.contains("full audio")) {
                return FilterResult(false, DropReason.COMPILATION)
            }
        }

        // 6. Real artist browseId check (e.g. starts with UC, FEmusic, or MPRE)
        val cleanBrowseId = artistBrowseId?.trim().orEmpty()
        val hasRealBrowseId = cleanBrowseId.isNotBlank() && (
            cleanBrowseId.startsWith("UC") ||
            cleanBrowseId.startsWith("FEmusic") ||
            cleanBrowseId.startsWith("MPRE") ||
            cleanBrowseId.length >= 10
        )
        if (!hasRealBrowseId) {
            return FilterResult(false, DropReason.NO_BROWSE_ID)
        }

        // 7. Real audience (subscribers) check:
        // Try direct parameter, fallback to verified audience registry
        val effectiveSubs = subscriberCount ?: getRegisteredAudience(artist) ?: getRegisteredAudience(cleanBrowseId)
        if (effectiveSubs == null) {
            // Drop unknown audience items; do not guess
            return FilterResult(false, DropReason.LOW_SUBS)
        }

        val minSubsRequired = if (isGlobalSection) 100_000L else 50_000L
        if (effectiveSubs < minSubsRequired) {
            return FilterResult(false, DropReason.LOW_SUBS)
        }

        return FilterResult(true, null)
    }

    /**
     * Backward-compatible simple boolean check.
     */
    fun isEligibleTrack(title: String, artist: String): Boolean {
        if (title.isBlank() || artist.isBlank()) return false
        if (isDevotional(title, artist)) return false
        if (isCompilationOrLowQuality(title, artist)) return false
        if (isBlocked(title, artist)) return false
        if (isBhojpuri(title, artist)) return false
        return true
    }

    /**
     * Eligibility check for personalized account Home items: applies devotional, Bhojpuri,
     * blocklist/hidden-artist, and compilation filters without dropping indie artists not in the static registry.
     */
    fun isEligibleAccountTrack(
        title: String,
        artist: String,
        selectedLanguages: Set<String> = setOf("Hindi", "English"),
        hiddenArtists: Set<String> = emptySet()
    ): Boolean {
        if (title.isBlank() || artist.isBlank()) return false
        if (isDevotional(title, artist)) return false
        if (isBlocked(title, artist, hiddenArtists = hiddenArtists)) return false
        val isBhojpuriOnly = selectedLanguages.size == 1 && selectedLanguages.first().equals("Bhojpuri", ignoreCase = true)
        if (!isBhojpuriOnly && isBhojpuri(title, artist)) return false
        if (isCompilationOrLowQuality(title, artist)) return false
        return true
    }

    fun isCleanArtistChannel(name: String, primaryArtistName: String): Boolean {
        val lower = name.trim().lowercase()
        val primaryLower = primaryArtistName.trim().lowercase()
        if (lower.isBlank() || lower == primaryLower) return false
        if (lower.contains("topic") || lower.contains("songs") || lower.contains("song") ||
            lower.contains("records") || lower.contains("music") || lower.contains("official") ||
            lower.contains("channel") || lower.contains("entertainment") || lower.contains("vevo")) {
            return false
        }
        if (lower.contains(primaryLower) && lower.length > primaryLower.length + 2) {
            return false
        }
        if (isBlocked(name, name)) return false
        if (isDevotional(name, name)) return false
        return true
    }

    /**
     * Section-level diagnostic tracker for temporary debug logging & evidence reporting.
     */
    class SectionFilterStats(val sectionName: String) {
        var totalIn = 0
        var totalAllowed = 0
        val droppedReasons = mutableMapOf<DropReason, Int>()
        val droppedSamples = mutableListOf<Pair<String, DropReason>>()
        val allowedSamples = mutableListOf<String>()

        fun record(title: String, result: FilterResult) {
            totalIn++
            if (result.isAllowed) {
                totalAllowed++
                if (allowedSamples.size < 25) allowedSamples.add(title)
            } else {
                val r = result.reason ?: DropReason.COMPILATION
                droppedReasons[r] = (droppedReasons[r] ?: 0) + 1
                if (droppedSamples.size < 20) droppedSamples.add(title to r)
                AppLog.d("QUALITY_FILTER", "[$sectionName] Dropped '$title' reason=${r.code}")
            }
        }

        fun logSummary() {
            latestStats[sectionName] = this
            val dropSummary = droppedReasons.entries.joinToString(", ") { "${it.key.code}=${it.value}" }
            AppLog.i(
                "QUALITY_FILTER",
                "[$sectionName] Total in: $totalIn, Allowed: $totalAllowed, Dropped: ${totalIn - totalAllowed} ($dropSummary)"
            )
        }
    }
}
