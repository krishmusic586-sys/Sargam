package com.sargam.player.domain.util

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Parses YouTube Music player or next metadata responses to extract
 * the album browseId (which starts with "MPREb_").
 */
object AlbumBrowseIdParser {

    private const val MPRE_PREFIX = "MPREb_"
    private val MPRE_REGEX = Regex("""\b(MPREb_[A-Za-z0-9_-]+)\b""")

    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    /**
     * Parses the given JSON string and returns the album browseId if present.
     */
    fun parseAlbumBrowseId(jsonString: String?): String? {
        if (jsonString.isNullOrBlank() || !jsonString.contains(MPRE_PREFIX)) {
            return null
        }
        return try {
            val root = jsonParser.parseToJsonElement(jsonString)
            findMpreId(root) ?: fallbackRegex(jsonString)
        } catch (_: Exception) {
            fallbackRegex(jsonString)
        }
    }

    private fun fallbackRegex(text: String): String? {
        val match = MPRE_REGEX.find(text)
        return match?.groupValues?.get(1)
    }

    private fun findMpreId(element: JsonElement): String? {
        when (element) {
            is JsonObject -> {
                // Check browseEndpoint -> browseId
                val browseEndpoint = element["browseEndpoint"]
                if (browseEndpoint is JsonObject) {
                    val browseId = browseEndpoint["browseId"]?.jsonPrimitive?.contentOrNull
                    if (!browseId.isNullOrBlank() && browseId.startsWith(MPRE_PREFIX)) {
                        return browseId
                    }
                }

                // Check direct browseId
                val directId = element["browseId"]?.jsonPrimitive?.contentOrNull
                if (!directId.isNullOrBlank() && directId.startsWith(MPRE_PREFIX)) {
                    return directId
                }

                // Search recursively
                for ((_, child) in element) {
                    val found = findMpreId(child)
                    if (found != null) return found
                }
            }
            is JsonArray -> {
                for (child in element) {
                    val found = findMpreId(child)
                    if (found != null) return found
                }
            }
            else -> {}
        }
        return null
    }

    private val kotlinx.serialization.json.JsonPrimitive.contentOrNull: String?
        get() = try { content } catch (_: Exception) { null }
}
