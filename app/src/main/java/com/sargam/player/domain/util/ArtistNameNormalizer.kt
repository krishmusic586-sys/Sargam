package com.sargam.player.domain.util

object ArtistNameNormalizer {

    private val FEAT_REGEX = Regex(
        "(?i)\\s*(\\((?:feat|ft|featuring|with)[^)]*\\)|\\[(?:feat|ft|featuring|with)[^\\]]*\\]|\\b(?:feat|ft|featuring|with)\\b.*)",
        RegexOption.IGNORE_CASE
    )

    private val MULTI_ARTIST_SEPARATORS = Regex("[,/;&]|\\bvs\\.?\\b|\\bx\\b", RegexOption.IGNORE_CASE)

    /**
     * Cleans an artist name for user-facing UI display, stripping messy suffixes like
     * "and 2 more", "- Topic", or trailing "• Online".
     */
    fun cleanDisplayName(rawName: String): String {
        if (rawName.isBlank()) return "Unknown Artist"
        val cleaned = rawName
            .replace(Regex("(?i)\\s*\\band\\s+\\d+\\s+(?:more|others?)\\b.*"), "")
            .replace(Regex("(?i)\\s*-\\s*topic\\b"), "")
            .replace(Regex("(?i)\\s*•\\s*online\\b"), "")
            .trim()
            .trim('"', '\'', '(', ')', '[', ']', '-', '_', '•')
            .trim()
        return cleaned.ifBlank { "Unknown Artist" }
    }

    /**
     * Cleans an artist string to obtain the primary canonical name for metadata resolution.
     *
     * Example:
     * - "Justin Bieber feat. Ludacris" -> "Justin Bieber"
     * - "Sabrina Carpenter (feat. Madonna)" -> "Sabrina Carpenter"
     * - "Atif Aslam, Shreya Ghoshal" -> "Atif Aslam"
     * - "T-Series and 2 more" -> "T-Series"
     */
    fun normalize(rawName: String): String {
        if (rawName.isBlank()) return ""

        // 1. Strip junk suffixes like "and 2 more" or "- Topic"
        var cleaned = cleanDisplayName(rawName)

        // 2. Strip featuring clauses
        cleaned = cleaned.replace(FEAT_REGEX, "")

        // 3. Extract first artist if multiple artists are separated by comma/semicolon/slash
        if (cleaned.contains(MULTI_ARTIST_SEPARATORS)) {
            val parts = cleaned.split(MULTI_ARTIST_SEPARATORS)
            if (parts.isNotEmpty() && parts[0].isNotBlank()) {
                cleaned = parts[0]
            }
        }

        // 4. Clean up extra punctuation and whitespace
        return cleaned.trim().trim('"', '\'', '(', ')', '[', ']', '-', '_').trim()
    }

    /**
     * Calculates string similarity between 0.0 and 1.0 (Dice-Sørensen coefficient on bigrams).
     */
    fun calculateSimilarity(s1: String, s2: String): Double {
        val str1 = s1.lowercase().trim()
        val str2 = s2.lowercase().trim()

        if (str1 == str2) return 1.0
        if (str1.length < 2 || str2.length < 2) return if (str1.contains(str2) || str2.contains(str1)) 0.8 else 0.0

        val pairs1 = str1.zipWithNext()
        val pairs2 = str2.zipWithNext()

        val intersection = pairs1.count { it in pairs2 }
        return (2.0 * intersection) / (pairs1.size + pairs2.size)
    }
}
