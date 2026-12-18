package com.camelo.browser

import android.graphics.BitmapFactory
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CameloStartupRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `launcher drawable decodes within safe bitmap memory limits`() {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(
            composeTestRule.activity.resources,
            R.drawable.img_camelo_launcher,
            options,
        )
        val estimatedBytes = options.outWidth.toLong() * options.outHeight.toLong() * 4L
        assertEquals(384, options.outWidth)
        assertEquals(384, options.outHeight)
        assertTrue(
            "Decoded bitmap must be compact to prevent Canvas/OOM crashes, was $estimatedBytes bytes",
            estimatedBytes <= 4L * 1024L * 1024L,
        )
    }

    @Test
    fun `app launches home screen and navigates core screens without crashing`() {
        composeTestRule.waitForIdle()

        // Home screen renders brand wordmark, search field, and Discover Stories controls
        composeTestRule.onNodeWithTag("camelo_brand_wordmark").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_search_input").assertIsDisplayed()
        composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("smart_news_toggle"))
        composeTestRule.onNodeWithTag("smart_news_toggle").assertIsDisplayed()

        // Navigate to Tab Switcher
        composeTestRule.onNodeWithTag("bottom_nav_tabs").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("new_tab_fab").assertIsDisplayed()

        // Navigate to Bookmarks & History
        composeTestRule.onNodeWithTag("bottom_nav_bookmarks").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_bookmark_fab").assertIsDisplayed()

        // Navigate to Downloads
        composeTestRule.onNodeWithTag("bottom_nav_downloads").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("downloads_search_input").assertIsDisplayed()

        // Navigate to Privacy Center
        composeTestRule.onNodeWithTag("header_privacy_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("privacy_overview_card").assertIsDisplayed()

        // Open Menu -> Settings and verify GitHub Release Monitor + Repo section
        composeTestRule.onNodeWithTag("header_menu_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_search_engine").assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_github_repo_button").performScrollTo().assertIsDisplayed()
    }
}
