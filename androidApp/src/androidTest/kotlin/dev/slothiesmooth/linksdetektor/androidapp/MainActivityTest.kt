package dev.slothiesmooth.linksdetektor.androidapp

import android.view.WindowInsets
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.espresso.Espresso
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class MainActivityTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun typeALink() {
        rule.onNodeWithTag("detektor-input").performTextInput("read https://example.com/docs today")
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("result-0").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun theTitleSitsBelowTheStatusBar() {
        rule.waitForIdle()
        val top = rule.activity.window.decorView.rootWindowInsets
            ?.getInsets(WindowInsets.Type.systemBars())?.top ?: 0
        assertTrue("no status bar inset: edge to edge is off, so this test proves nothing", top > 0)
        val density = rule.activity.resources.displayMetrics.density
        val titleTopPx = rule.onNodeWithText("Links Detektor").getBoundsInRoot().top.value * density
        assertTrue("title top $titleTopPx px is under the status bar ($top px)", titleTopPx >= top)
    }

    @Test
    fun typingTextWithALinkListsIt() {
        typeALink()
        rule.onNodeWithText("1 link found").assertExists()
    }

    @Test
    fun aWideScreenShowsTheDetailBesideTheListAndANarrowOneOpensItOnDemand() {
        typeALink()
        val expectWide = rule.activity.resources.configuration.screenWidthDp >= 768
        val wide = rule.onNodeWithTag("detektor-body").getUnclippedBoundsInRoot().width >= 720.dp
        assertEquals("the layout does not match a ${rule.activity.resources.configuration.screenWidthDp} dp wide screen", expectWide, wide)
        if (wide) {
            rule.onNodeWithText("Pick a link").assertIsDisplayed()
        } else {
            rule.onNodeWithText("Pick a link").assertDoesNotExist()
        }
        // The keyboard stays up after typing and covers the row: close it, then bring the row into view.
        Espresso.closeSoftKeyboard()
        rule.waitForIdle()
        rule.onNodeWithTag("result-0").performScrollTo().performClick()
        rule.onNodeWithTag("detektor-detail").assertIsDisplayed()
    }
}
