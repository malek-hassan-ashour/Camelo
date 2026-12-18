package com.camelo.browser

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.camelo.browser.ui.browser.BrowserViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IncognitoModeRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `opening incognito tab shows dedicated dark incognito page and exit button closes it`() {
        composeTestRule.waitForIdle()

        // Normal Home screen shown initially
        composeTestRule.onNodeWithTag("camelo_brand_wordmark").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_search_input").assertIsDisplayed()

        // Open menu -> New Incognito Tab
        composeTestRule.onNodeWithTag("header_menu_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_new_incognito").performClick()
        composeTestRule.waitForIdle()

        // Dedicated Chrome-style Incognito page and badge are rendered
        composeTestRule.onNodeWithTag("topbar_incognito_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("incognito_page_root").assertIsDisplayed()
        composeTestRule.onNodeWithTag("incognito_page_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("incognito_search_input").assertIsDisplayed()
        composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("incognito_exit_button"))
        composeTestRule.onNodeWithTag("incognito_exit_button").assertIsDisplayed()

        // Tapping Exit Incognito closes all incognito tabs and restores normal Home
        composeTestRule.onNodeWithTag("incognito_exit_button").performClick()
        composeTestRule.waitForIdle()

        val vm = ViewModelProvider(composeTestRule.activity)[BrowserViewModel::class.java]
        assertTrue(vm.uiState.value.tabs.none { it.isIncognito })
        assertFalse(vm.uiState.value.activeTab?.isIncognito == true)
        composeTestRule.onNodeWithTag("home_search_input").assertIsDisplayed()
    }

    @Test
    fun `closeAllIncognitoTabs removes multiple incognito tabs and keeps normal tabs`() {
        composeTestRule.waitForIdle()
        val vm = ViewModelProvider(composeTestRule.activity)[BrowserViewModel::class.java]

        val initialNormalId = vm.uiState.value.activeTabId
        composeTestRule.runOnUiThread {
            vm.openNewTab(switchToNew = true, incognito = true)
            vm.openNewTab(switchToNew = true, incognito = true)
        }
        composeTestRule.waitForIdle()

        assertEquals(2, vm.uiState.value.tabs.count { it.isIncognito })
        assertTrue(vm.uiState.value.activeTab?.isIncognito == true)

        composeTestRule.runOnUiThread {
            vm.closeAllIncognitoTabs(showFeedback = true)
        }
        composeTestRule.waitForIdle()

        assertEquals(1, vm.uiState.value.tabs.size)
        assertEquals(initialNormalId, vm.uiState.value.activeTabId)
        assertTrue(vm.uiState.value.tabs.none { it.isIncognito })
    }

    @Test
    fun `closeAllIncognitoTabs creates fresh normal tab when only incognito tabs existed`() {
        composeTestRule.waitForIdle()
        val vm = ViewModelProvider(composeTestRule.activity)[BrowserViewModel::class.java]

        val initialNormalId = vm.uiState.value.activeTabId
        composeTestRule.runOnUiThread {
            vm.openNewTab(switchToNew = true, incognito = true)
            vm.closeTab(initialNormalId)
        }
        composeTestRule.waitForIdle()

        assertEquals(1, vm.uiState.value.tabs.size)
        assertTrue(vm.uiState.value.activeTab?.isIncognito == true)

        composeTestRule.runOnUiThread {
            vm.closeAllIncognitoTabs()
        }
        composeTestRule.waitForIdle()

        assertEquals(1, vm.uiState.value.tabs.size)
        assertFalse(vm.uiState.value.activeTab?.isIncognito == true)
        assertTrue(vm.uiState.value.activeTab?.isNewTabPage == true)
    }

    @Test
    fun `exiting app to background immediately closes incognito mode`() {
        composeTestRule.waitForIdle()
        val vm = ViewModelProvider(composeTestRule.activity)[BrowserViewModel::class.java]

        composeTestRule.runOnUiThread {
            vm.openNewTab(switchToNew = true, incognito = true)
        }
        composeTestRule.waitForIdle()
        assertTrue(vm.uiState.value.tabs.any { it.isIncognito })

        // Simulate user pressing Home / leaving the app (triggers onStop)
        composeTestRule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        composeTestRule.waitForIdle()

        assertTrue(
            "All incognito tabs must close immediately when leaving the app",
            vm.uiState.value.tabs.none { it.isIncognito },
        )
        assertFalse(vm.uiState.value.activeTab?.isIncognito == true)
    }
}
