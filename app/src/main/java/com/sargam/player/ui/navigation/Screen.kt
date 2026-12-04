package com.sargam.player.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Screen destinations for Sargam navigation.
 */
sealed class Screen(val route: String, val title: String = "", val icon: ImageVector? = null) {
    data object Home : Screen("home", "Home", Icons.Rounded.Home)
    data object Explore : Screen("explore", "Explore", Icons.Rounded.Explore)
    data object Library : Screen("library", "Library", Icons.Rounded.LibraryMusic)
    data object Search : Screen("search?chip={chip}", "Search") {
        fun createRoute(chip: String = ""): String =
            if (chip.isNotBlank()) "search?chip=${android.net.Uri.encode(chip)}" else "search"
    }
    data object Settings : Screen("settings", "Settings")
    data object Artist : Screen("artist/{artistName}?artistId={artistId}", "Artist") {
        fun createRoute(artistName: String, artistId: String = ""): String =
            "artist/${android.net.Uri.encode(artistName)}?artistId=${android.net.Uri.encode(artistId)}"
    }
    data object Album : Screen("album/{albumTitle}?artistName={artistName}&id={id}", "Album") {
        fun createRoute(albumTitle: String, artistName: String = "", id: String = ""): String =
            "album/${android.net.Uri.encode(albumTitle)}?artistName=${android.net.Uri.encode(artistName)}&id=${android.net.Uri.encode(id)}"
    }
    data object ExploreDetail : Screen("explore_detail/{category}", "Explore") {
        fun createRoute(category: String): String = "explore_detail/${android.net.Uri.encode(category)}"
    }
    data object Instruments : Screen("instruments", "Instruments")
    data object Playlist : Screen("playlist/{playlistId}", "Playlist") {
        fun createRoute(playlistId: Long): String = "playlist/$playlistId"
    }
    data object YouTubeSignIn : Screen("youtube_signin", "Sign In")

    companion object {
        val bottomNavItems: List<Screen>
            get() = listOf(Home, Explore, Library)
    }
}
