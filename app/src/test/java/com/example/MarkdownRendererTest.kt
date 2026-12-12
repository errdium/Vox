package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import com.example.ui.assistant.MarkdownText
import com.example.ui.theme.VoxTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MarkdownRendererTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `renders CommonMark inline formatting links headings and block quotes`() {
        composeTestRule.setContent {
            VoxTheme {
                MarkdownText(
                    """
                    # Heading

                    **bold**, *italic*, ~~deleted~~, `inline code`, [docs](https://example.com) and https://example.org.

                    Inline <strong>HTML</strong>.

                    > A quoted paragraph.

                    <div><b>Block HTML</b></div>
                    """.trimIndent()
                )
            }
        }

        composeTestRule.onNodeWithText("Heading").assertIsDisplayed()
        composeTestRule.onNodeWithText(
            "bold, italic, deleted,  inline code , docs and https://example.org.",
            substring = true
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText("Inline HTML.").assertIsDisplayed()
        composeTestRule.onNodeWithText("A quoted paragraph.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Block HTML", substring = true).assertIsDisplayed()
    }

    @Test
    fun `renders GFM tables task lists nested lists and fenced code`() {
        composeTestRule.setContent {
            VoxTheme {
                MarkdownText(
                    """
                    | Name | Value |
                    | :--- | ---: |
                    | first | 1 |

                    - [x] completed
                    - [ ] pending
                      - nested item

                    ```kotlin
                    val answer = 42
                    ```
                    """.trimIndent()
                )
            }
        }

        composeTestRule.onNodeWithText("Name").assertIsDisplayed()
        composeTestRule.onNodeWithText("Value").assertIsDisplayed()
        composeTestRule.onNodeWithText("first").assertIsDisplayed()
        composeTestRule.onNodeWithText("completed").assertIsDisplayed()
        composeTestRule.onNodeWithText("pending").assertIsDisplayed()
        composeTestRule.onNodeWithText("nested item").assertIsDisplayed()
        composeTestRule.onNodeWithTag("markdown_task_checked").assertIsDisplayed()
        composeTestRule.onNodeWithTag("markdown_task_unchecked").assertIsDisplayed()
        composeTestRule.onNodeWithText("kotlin").assertIsDisplayed()
        composeTestRule.onNodeWithText("val answer = 42").assertIsDisplayed()
    }

    @Test
    fun `renders markdown images with their alternative text`() {
        composeTestRule.setContent {
            VoxTheme {
                MarkdownText("![A sample image](https://example.com/image.png)")
            }
        }

        composeTestRule.onNodeWithContentDescription("A sample image").assertIsDisplayed()
    }
}
