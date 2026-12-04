package com.sargam.player.core.lyrics

data class LyricLine(
    val timestampMs: Long,
    val text: String
)

object LrcParser {

    private val TIMESTAMP_REGEX = Regex("\\[(\\d{1,}):(\\d{2})(?:[.:](\\d{1,3}))?\\]")
    private val OFFSET_REGEX = Regex("\\[offset:\\s*([+-]?\\d+)\\]", RegexOption.IGNORE_CASE)

    /**
     * Parses standard LRC formatted strings into an ordered list of [LyricLine]s.
     * Handles single and multiple timestamps per line, 2-digit and 3-digit millisecond fractions,
     * offset tags ([offset:+/-ms]), and empty/metadata lines.
     */
    fun parse(lrcContent: String?): List<LyricLine> {
        if (lrcContent.isNullOrBlank()) return emptyList()

        var offsetMs = 0L
        val rawParsed = mutableListOf<LyricLine>()

        lrcContent.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isNotBlank()) {
                val offsetMatch = OFFSET_REGEX.find(trimmed)
                if (offsetMatch != null) {
                    offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                    return@forEach
                }

                val matches = TIMESTAMP_REGEX.findAll(trimmed).toList()
                if (matches.isNotEmpty()) {
                    val lyricText = trimmed.replace(TIMESTAMP_REGEX, "").trim()
                    for (match in matches) {
                        val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                        val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                        val fractionStr = match.groupValues.getOrNull(3).orEmpty()
                        val fractionMs = when (fractionStr.length) {
                            1 -> (fractionStr.toLongOrNull() ?: 0L) * 100L
                            2 -> (fractionStr.toLongOrNull() ?: 0L) * 10L
                            3 -> fractionStr.toLongOrNull() ?: 0L
                            else -> 0L
                        }

                        val totalMs = minutes * 60_000L + seconds * 1000L + fractionMs
                        rawParsed.add(LyricLine(timestampMs = totalMs, text = lyricText))
                    }
                }
            }
        }

        return rawParsed.map { line ->
            line.copy(timestampMs = (line.timestampMs + offsetMs).coerceAtLeast(0L))
        }.sortedBy { it.timestampMs }
    }

    /**
     * Returns the index of the currently active lyric line for the given playback position.
     */
    fun findActiveLineIndex(lines: List<LyricLine>, currentPositionMs: Long): Int {
        if (lines.isEmpty() || currentPositionMs < lines.first().timestampMs) return -1

        var low = 0
        var high = lines.size - 1
        var result = -1

        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timestampMs <= currentPositionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }

        return result
    }
}
