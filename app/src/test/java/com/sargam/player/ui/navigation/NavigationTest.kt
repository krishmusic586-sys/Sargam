package com.sargam.player.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests validating navigation destinations and routes:
 * 1. Bottom navigation tab structure and definitions
 * 2. Uniqueness of routes to prevent navigation collisions
 * 3. Route parameter patterns for deep destinations
 */
class NavigationTest {

    @Test
    fun bottomNavItems_containsExpectedTabsInCorrectOrder() {
        val tabs = Screen.bottomNavItems

        assertEquals("Bottom navigation should have exactly 3 tabs", 3, tabs.size)
        assertEquals(Screen.Home, tabs[0])
        assertEquals(Screen.Explore, tabs[1])
        assertEquals(Screen.Library, tabs[2])

        // Verify each tab has non-empty titles and icons
        tabs.forEach { tab ->
            assertTrue(tab.title.isNotBlank())
            assertNotNull("Tab ${tab.title} must have an icon", tab.icon)
        }
    }

    @Test
    fun routes_areDistinctAcrossAllDestinations() {
        val allScreens = listOf(
            Screen.Home,
            Screen.Explore,
            Screen.Library,
            Screen.Search,
            Screen.Settings,
            Screen.Artist,
            Screen.Album,
            Screen.ExploreDetail
        )

        val routes = allScreens.map { it.route }
        val distinctRoutes = routes.distinct()

        assertEquals("All destination routes must be unique", routes.size, distinctRoutes.size)
    }

    @Test
    fun parameterizedRoutePatterns_matchExpectedFormats() {
        assertEquals("artist/{artistName}?artistId={artistId}", Screen.Artist.route)
        assertEquals("search?chip={chip}", Screen.Search.route)
        assertEquals("album/{albumTitle}?artistName={artistName}&id={id}", Screen.Album.route)
        assertEquals("explore_detail/{category}", Screen.ExploreDetail.route)
    }
}
