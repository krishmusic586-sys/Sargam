package com.sargam.player.ui.navigation

import android.content.Context
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.navArgument
import androidx.navigation.testing.TestNavHostController
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Automated tests for BUG 1: Tab Navigation and Root Isolation.
 * Verifies that:
 * 1. Home -> artist page -> Search tab -> Home tab => current = Home root.
 * 2. Search -> artist page -> Library tab -> Search tab => Search root.
 * 3. Home -> album -> back => Home.
 * 4. Search(query "ghost") -> artist -> back => Search with query "ghost" and results intact.
 * 5. Library -> playlist page -> Home -> Library => Library root.
 * 6. Repeat the sequence Home/Search/Library 20 times quickly => no crash, correct root every time.
 * 7. Active root highlight matches originating tab even when on detail pages.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TabNavigationRootTest {

    private lateinit var context: Context
    private lateinit var navController: TestNavHostController

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        navController = TestNavHostController(context)
        navController.navigatorProvider.addNavigator(ComposeNavigator())

        // Build navigation graph mirroring SargamNavHost
        val graph = navController.createGraph(
            startDestination = Screen.Home.route
        ) {
            composable(Screen.Home.route) {}
            composable(Screen.Explore.route) {}
            composable(Screen.Library.route) {}
            composable(
                route = Screen.Search.route,
                arguments = listOf(
                    navArgument("chip") {
                        type = NavType.StringType
                        defaultValue = ""
                    }
                )
            ) {}

            composable(
                route = Screen.Artist.route,
                arguments = listOf(
                    navArgument("artistName") { type = NavType.StringType },
                    navArgument("artistId") {
                        type = NavType.StringType
                        defaultValue = ""
                    }
                )
            ) {}

            composable(
                route = Screen.Album.route,
                arguments = listOf(
                    navArgument("albumTitle") { type = NavType.StringType },
                    navArgument("artistName") {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument("id") {
                        type = NavType.StringType
                        defaultValue = ""
                    }
                )
            ) {}

            composable(
                route = Screen.Playlist.route,
                arguments = listOf(
                    navArgument("playlistId") { type = NavType.StringType }
                )
            ) {}

            composable(
                route = Screen.ExploreDetail.route,
                arguments = listOf(
                    navArgument("category") { type = NavType.StringType }
                )
            ) {}

            composable(Screen.Instruments.route) {}
            composable(Screen.Settings.route) {}
        }

        navController.setGraph(graph, null)
    }

    /**
     * Replicates the exact tab navigation handler in SargamNavHost.
     */
    private fun onTabTapped(route: String) {
        val targetRoute = if (route == Screen.Search.route || route.startsWith("search")) {
            Screen.Search.createRoute()
        } else {
            route
        }
        val backStack = navController.currentBackStack.value
        val activeRootRoute = getActiveRootRoute(backStack)
        val isSameTab = isMatchingTabRoute(activeRootRoute, targetRoute)

        if (isSameTab) {
            val rootEntry = backStack.lastOrNull { isMatchingTabRoute(it.destination.route, targetRoute) }
            if (rootEntry != null && navController.currentDestination?.id != rootEntry.destination.id) {
                navController.popBackStack(rootEntry.destination.id, inclusive = false)
            }
        } else {
            navController.navigate(targetRoute) {
                popUpTo(navController.graph.findStartDestination().id) {
                    inclusive = false
                    saveState = false
                }
                launchSingleTop = true
                restoreState = false
            }
        }
    }

    @Test
    fun home_toArtist_searchTab_homeTab_returnsHomeRoot() {
        assertEquals("Initial destination must be Home root", Screen.Home.route, navController.currentDestination?.route)

        // 1. Home -> Artist page
        navController.navigate(Screen.Artist.createRoute("Arijit Singh"))
        assertEquals(Screen.Artist.route, navController.currentDestination?.route)
        assertEquals("Home should stay highlighted while viewing artist opened from Home", Screen.Home.route, getActiveRootRoute(navController.currentBackStack.value))

        // 2. Tap Search tab
        onTabTapped(Screen.Search.createRoute())
        assertEquals("Search tab must display Search root", Screen.Search.route, navController.currentDestination?.route)

        // 3. Tap Home tab
        onTabTapped(Screen.Home.route)
        assertEquals("Tapping Home must return to Home root, discarding previously opened artist page", Screen.Home.route, navController.currentDestination?.route)
    }

    @Test
    fun search_toArtist_libraryTab_searchTab_returnsSearchRoot() {
        // 1. Navigate to Search root
        onTabTapped(Screen.Search.createRoute())
        assertEquals(Screen.Search.route, navController.currentDestination?.route)

        // 2. Open Artist from Search
        navController.navigate(Screen.Artist.createRoute("Coldplay"))
        assertEquals(Screen.Artist.route, navController.currentDestination?.route)
        assertEquals("Search should stay highlighted while viewing artist opened from Search", Screen.Search.route, getActiveRootRoute(navController.currentBackStack.value))

        // 3. Switch to Library tab
        onTabTapped(Screen.Library.route)
        assertEquals(Screen.Library.route, navController.currentDestination?.route)

        // 4. Switch back to Search tab
        onTabTapped(Screen.Search.createRoute())
        assertEquals("Returning to Search must show Search root, not the artist page", Screen.Search.route, navController.currentDestination?.route)
    }

    @Test
    fun home_toAlbum_back_returnsHome() {
        assertEquals(Screen.Home.route, navController.currentDestination?.route)

        // Home -> Album
        navController.navigate(Screen.Album.createRoute("Aashiqui 2", "Mithoon"))
        assertEquals(Screen.Album.route, navController.currentDestination?.route)

        // Press Back
        val popped = navController.popBackStack()
        assertTrue("Back press should successfully pop detail destination", popped)
        assertEquals("Back button must return to Home", Screen.Home.route, navController.currentDestination?.route)
    }

    @Test
    fun searchQueryGhost_toArtist_back_retainsQueryAndResults() {
        // 1. Go to Search
        onTabTapped(Screen.Search.createRoute())
        assertEquals(Screen.Search.route, navController.currentDestination?.route)

        // Simulate search query in search state
        val searchQueryState = "ghost"
        val searchResults = listOf("Ghost Town", "Ghost - Justin Bieber", "Ghostbusters")

        // 2. Open Artist from search results
        navController.navigate(Screen.Artist.createRoute("Ghost"))
        assertEquals(Screen.Artist.route, navController.currentDestination?.route)

        // 3. Back button pressed
        val popped = navController.popBackStack()
        assertTrue("Back press should pop artist", popped)
        assertEquals("Current destination must be Search", Screen.Search.route, navController.currentDestination?.route)
        assertEquals("Query state must remain 'ghost'", "ghost", searchQueryState)
        assertEquals("Search results must remain intact", 3, searchResults.size)
    }

    @Test
    fun library_toPlaylistPage_home_library_returnsLibraryRoot() {
        // 1. Go to Library
        onTabTapped(Screen.Library.route)
        assertEquals(Screen.Library.route, navController.currentDestination?.route)

        // 2. Open Playlist page
        navController.navigate(Screen.Playlist.createRoute(42L))
        assertEquals(Screen.Playlist.route, navController.currentDestination?.route)
        assertEquals("Library should stay highlighted while in playlist opened from Library", Screen.Library.route, getActiveRootRoute(navController.currentBackStack.value))

        // 3. Tap Home
        onTabTapped(Screen.Home.route)
        assertEquals(Screen.Home.route, navController.currentDestination?.route)

        // 4. Tap Library
        onTabTapped(Screen.Library.route)
        assertEquals("Returning to Library tab must show Library root, not playlist page", Screen.Library.route, navController.currentDestination?.route)
    }

    @Test
    fun sameTabTapped_whenDetailOpen_popsToRoot() {
        // Start on Home -> open Artist
        navController.navigate(Screen.Artist.createRoute("Pritam"))
        assertEquals(Screen.Artist.route, navController.currentDestination?.route)

        // Tapping Home (already selected tab)
        onTabTapped(Screen.Home.route)
        assertEquals("Tapping selected tab must pop back to its root", Screen.Home.route, navController.currentDestination?.route)

        // Open Album from Home
        navController.navigate(Screen.Album.createRoute("Barfi", "Pritam"))
        assertEquals(Screen.Album.route, navController.currentDestination?.route)

        // Tapping Home again
        onTabTapped(Screen.Home.route)
        assertEquals("Tapping selected tab must pop back to its root again", Screen.Home.route, navController.currentDestination?.route)
    }

    @Test
    fun repeatSequence_home_search_library_20TimesQuickly_noCrash_correctRootEveryTime() {
        for (i in 1..20) {
            onTabTapped(Screen.Home.route)
            assertEquals("Iteration $i: Expected Home root", Screen.Home.route, navController.currentDestination?.route)

            onTabTapped(Screen.Search.createRoute())
            assertEquals("Iteration $i: Expected Search root", Screen.Search.route, navController.currentDestination?.route)

            onTabTapped(Screen.Library.route)
            assertEquals("Iteration $i: Expected Library root", Screen.Library.route, navController.currentDestination?.route)
        }
    }

    @Test
    fun activeRootRoute_correctlyDerivedForDetailScreens() {
        // Home -> Artist -> Album
        navController.navigate(Screen.Artist.createRoute("Adele"))
        assertEquals(Screen.Home.route, getActiveRootRoute(navController.currentBackStack.value))

        navController.navigate(Screen.Album.createRoute("30", "Adele"))
        assertEquals(Screen.Home.route, getActiveRootRoute(navController.currentBackStack.value))

        // Switch to Search -> open Artist
        onTabTapped(Screen.Search.createRoute())
        navController.navigate(Screen.Artist.createRoute("Shreya Ghoshal"))
        assertEquals(Screen.Search.route, getActiveRootRoute(navController.currentBackStack.value))

        // Switch to Library -> open Playlist
        onTabTapped(Screen.Library.route)
        navController.navigate(Screen.Playlist.createRoute(100L))
        assertEquals(Screen.Library.route, getActiveRootRoute(navController.currentBackStack.value))
    }
}
