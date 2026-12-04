package com.sargam.player.ui.explore

import androidx.compose.ui.graphics.Color

data class ExploreCategory(
    val title: String,
    val gradientStart: Color,
    val gradientEnd: Color,
    val isGenre: Boolean,
    val keywords: List<String>,
    val deezerQuery: String = title,
    val isFullWidth: Boolean = false
)

object ExploreCategoryRegistry {
    val categories = listOf(
        ExploreCategory(
            title = "Chill",
            gradientStart = Color(0xFF00B4D8),
            gradientEnd = Color(0xFF0077B6),
            isGenre = false,
            keywords = listOf("chill", "lofi", "lo-fi", "relax", "calm", "ambient", "acoustic", "soft", "peaceful")
        ),
        ExploreCategory(
            title = "Party",
            gradientStart = Color(0xFFE040FB),
            gradientEnd = Color(0xFF7C4DFF),
            isGenre = false,
            keywords = listOf("party", "dance", "club", "edm", "remix", "bass", "electro", "celebration")
        ),
        ExploreCategory(
            title = "Romance",
            gradientStart = Color(0xFFFF4081),
            gradientEnd = Color(0xFFC2185B),
            isGenre = false,
            keywords = listOf("romance", "romantic", "love", "heart", "ishq", "pyaar", "valentine", "passion")
        ),
        ExploreCategory(
            title = "Sad",
            gradientStart = Color(0xFF3F51B5),
            gradientEnd = Color(0xFF1A237E),
            isGenre = false,
            keywords = listOf("sad", "breakup", "crying", "tears", "lonely", "melancholy", "pain", "sorrow")
        ),
        ExploreCategory(
            title = "Sleep",
            gradientStart = Color(0xFF673AB7),
            gradientEnd = Color(0xFF311B92),
            isGenre = false,
            keywords = listOf("sleep", "night", "dream", "meditation", "lullaby", "rain", "calm")
        ),
        ExploreCategory(
            title = "Workout",
            gradientStart = Color(0xFFFF5722),
            gradientEnd = Color(0xFFBF360C),
            isGenre = false,
            keywords = listOf("workout", "gym", "fitness", "energy", "pump", "power", "cardio", "run", "motivat")
        ),
        ExploreCategory(
            title = "Classical",
            gradientStart = Color(0xFFFFB300),
            gradientEnd = Color(0xFF795548),
            isGenre = true,
            keywords = listOf("classical", "classic", "instrumental", "symphony", "orchestra", "piano", "violin", "mozart", "bach", "beethoven")
        ),
        ExploreCategory(
            title = "Bollywood",
            gradientStart = Color(0xFFFF9800),
            gradientEnd = Color(0xFFE91E63),
            isGenre = false,
            keywords = listOf("bollywood", "hindi", "desi", "filmi", "punjabi", "arijit", "atif", "kumarsanu")
        ),
        ExploreCategory(
            title = "Hip-Hop",
            gradientStart = Color(0xFF00C853),
            gradientEnd = Color(0xFF1B5E20),
            isGenre = true,
            keywords = listOf("hiphop", "hip hop", "hip-hop", "rap", "trap", "r&b", "beats")
        ),
        ExploreCategory(
            title = "Pop",
            gradientStart = Color(0xFFFF007F),
            gradientEnd = Color(0xFFFF6F00),
            isGenre = true,
            keywords = listOf("pop", "dance pop", "synthpop", "indie pop")
        ),
        ExploreCategory(
            title = "Rock",
            gradientStart = Color(0xFFD32F2F),
            gradientEnd = Color(0xFF212121),
            isGenre = true,
            keywords = listOf("rock", "metal", "punk", "guitar", "grunge", "alternative", "hard rock"),
            isFullWidth = true
        )
    )

    fun getCategory(title: String): ExploreCategory {
        return categories.firstOrNull { it.title.equals(title, ignoreCase = true) }
            ?: ExploreCategory(
                title = title,
                gradientStart = Color(0xFF4A148C),
                gradientEnd = Color(0xFF311B92),
                isGenre = false,
                keywords = listOf(title.lowercase())
            )
    }
}
