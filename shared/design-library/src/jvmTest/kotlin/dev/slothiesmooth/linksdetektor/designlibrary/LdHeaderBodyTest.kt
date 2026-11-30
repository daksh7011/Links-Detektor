package dev.slothiesmooth.linksdetektor.designlibrary

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.slothiesmooth.linksdetektor.designlibrary.molecules.LdHeaderBody
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class LdHeaderBodyTest {
    @Composable
    private fun layout(viewport: Dp, scrolling: Boolean) {
        val outer = if (scrolling) Modifier.height(viewport).verticalScroll(rememberScrollState()) else Modifier
        Box(outer) {
            LdHeaderBody(
                viewportHeight = viewport,
                minBodyHeight = 360.dp,
                gap = 12.dp,
                modifier = Modifier.testTag("root"),
                header = { Box(Modifier.size(100.dp, 300.dp).testTag("h")) },
                body = { Box(Modifier.fillMaxSize().testTag("b")) },
            )
        }
    }

    @Test
    fun `a tall viewport gives the body the rest`() = runComposeUiTest {
        setContent { layout(800.dp, scrolling = false) }
        onNodeWithTag("b").assertHeightIsEqualTo(488.dp)
        onNodeWithTag("root").assertHeightIsEqualTo(800.dp)
    }

    @Test
    fun `a short viewport gives the body its minimum and the page scrolls`() = runComposeUiTest {
        setContent { layout(500.dp, scrolling = true) }
        onNodeWithTag("b").assertHeightIsEqualTo(360.dp)
        onNodeWithTag("root").assertHeightIsEqualTo(672.dp)
    }

    @Test
    fun `a header taller than the viewport still leaves the minimum`() = runComposeUiTest {
        setContent { layout(200.dp, scrolling = true) }
        onNodeWithTag("b").assertHeightIsEqualTo(360.dp)
    }
}
