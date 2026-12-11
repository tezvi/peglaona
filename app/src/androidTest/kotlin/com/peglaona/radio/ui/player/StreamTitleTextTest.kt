package com.peglaona.radio.ui.player

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class StreamTitleTextTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun hidesUnavailableTitle() {
        composeRule.setContent {
            StreamTitleText(title = null)
        }

        composeRule.onAllNodesWithText("", substring = true).assertCountEquals(0)
    }

    @Test
    fun rendersFullTitle() {
        composeRule.setContent {
            StreamTitleText(title = "A very long current song title")
        }

        composeRule.onNodeWithText("A very long current song title").assertExists()
    }

    @Test
    fun longClickReturnsUntruncatedTitle() {
        val title = "A very long current song title copied in full"
        var copied: String? = null
        composeRule.setContent {
            StreamTitleText(
                title = title,
                onLongClick = { copied = title },
                onLongClickLabel = "Copy current song information",
            )
        }

        composeRule.onNodeWithText(title)
            .performTouchInput { longClick() }
        composeRule.runOnIdle {
            assertEquals(title, copied)
        }
    }
}
