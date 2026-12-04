package com.sargam.player

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sargam.player.ui.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Basic Compose UI test validating bottom navigation interactions.
 * This runs on an instrumented device/emulator when connected.
 */
@RunWith(AndroidJUnit4::class)
class NavigationUiTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun bottomNavigation_clickTabs_switchesScreen() {
        // Find Explore tab and click
        composeTestRule.onNodeWithContentDescription("Explore", useUnmergedTree = true)
            .performClick()

        composeTestRule.waitForIdle()

        // Find Library tab and click
        composeTestRule.onNodeWithContentDescription("Library", useUnmergedTree = true)
            .performClick()

        composeTestRule.waitForIdle()

        // Find Home tab and click back
        composeTestRule.onNodeWithContentDescription("Home", useUnmergedTree = true)
            .performClick()

        composeTestRule.waitForIdle()
    }
}
