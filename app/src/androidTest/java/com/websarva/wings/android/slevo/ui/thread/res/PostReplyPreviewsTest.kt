package com.websarva.wings.android.slevo.ui.thread.res

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.websarva.wings.android.slevo.data.model.TextDisplaySettingsConstraints
import com.websarva.wings.android.slevo.ui.thread.state.PostReplyPreviewUiState
import com.websarva.wings.android.slevo.ui.thread.state.ReplyPreviewPostUiModel
import com.websarva.wings.android.slevo.ui.theme.SlevoTheme
import com.websarva.wings.android.slevo.ui.util.ImageLoadFailureType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 返信元プレビューは古い順の三件に制限し、残りは全候補一覧へ委譲する。 */
@OptIn(ExperimentalSharedTransitionApi::class)
@RunWith(AndroidJUnit4::class)
class PostReplyPreviewsTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** 見出しのない引用風表示、区切り線、先頭三レスと省略操作を検証する。 */
    @Test
    fun showsThreeOldestSourcesAndOpensCompleteOverflowList() {
        // --- Fixture ---
        val sourceNumbers = listOf(2, 4, 6, 8, 10)
        val openedPosts = mutableListOf<Int>()
        val openedLists = mutableListOf<List<Int>>()
        var state by mutableStateOf(
            PostReplyPreviewUiState(
                replySourcePreviews = listOf(2, 4, 6).map { number ->
                    ReplyPreviewPostUiModel(number, "name$number", "id$number", "body$number", emptyList())
                },
                replySourceNumbers = sourceNumbers,
            ),
        )

        // --- Compose content ---
        composeRule.setContent {
            SlevoTheme {
                SharedTransitionLayout {
                    val sharedScope = this
                    AnimatedVisibility(visible = true) {
                        ReplySourcePreviews(
                            state = state,
                            hostNamespace = "thread-post-12",
                            headerTextScale = 1f,
                            bodyTextScale = 1f,
                            lineHeightEm = TextDisplaySettingsConstraints.DEFAULT_LINE_HEIGHT,
                            onReplyClick = { openedPosts += it },
                            onReplyNumbersClick = { openedLists += it },
                            onImageClick = { _, _, _, _ -> },
                            onImageLongPress = { _, _ -> },
                            imageLoadFailureByUrl = emptyMap<String, ImageLoadFailureType>(),
                            onImageLoadStart = {},
                            onImageLoadError = { _, _ -> },
                            onImageLoadSuccess = {},
                            onImageRetry = {},
                            enableSharedElement = false,
                            sharedTransitionScope = sharedScope,
                            animatedVisibilityScope = this,
                        )
                    }
                }
            }
        }

        // --- Visible previews and actions ---
        composeRule.onNodeWithText("返信").assertDoesNotExist()
        composeRule.onNodeWithText("返信 3件").assertDoesNotExist()
        composeRule.onNodeWithText("2  name2  ID:id2").assertExists()
        composeRule.onNodeWithText("body2").assertExists()
        composeRule.onNodeWithText("body4").assertExists()
        composeRule.onNodeWithText("body6").assertExists()
        composeRule.onAllNodesWithTag("reply-preview-source-divider").assertCountEquals(2)
        val sourceRail = composeRule.onNodeWithTag("reply-preview-source-rail-2")
        val sourceBounds = sourceRail.fetchSemanticsNode().boundsInRoot
        assertTrue(sourceBounds.height > 0f)
        val lastRail = composeRule.onNodeWithTag("reply-preview-source-rail-6")
            .fetchSemanticsNode().boundsInRoot
        val footerRail = composeRule.onNodeWithTag("reply-preview-source-footer-rail")
            .fetchSemanticsNode().boundsInRoot
        val footerDivider = composeRule.onNodeWithTag("reply-preview-source-footer-divider")
            .fetchSemanticsNode().boundsInRoot
        assertEquals(lastRail.bottom, footerDivider.top, 0.5f)
        assertEquals(footerDivider.bottom, footerRail.top, 0.5f)
        val firstDivider = composeRule.onAllNodesWithTag("reply-preview-source-divider")
            .fetchSemanticsNodes().first().boundsInRoot
        assertEquals(sourceBounds.bottom, firstDivider.top, 0.5f)
        assertEquals(
            firstDivider.bottom,
            composeRule.onNodeWithTag("reply-preview-source-rail-4")
                .fetchSemanticsNode().boundsInRoot.top,
            0.5f,
        )
        // 両端の縦線はタップ領域の端ではなく、4dp内側から描画する。
        val firstPixels = sourceRail.captureToImage().toPixelMap()
        val footerPixels = composeRule.onNodeWithTag("reply-preview-source-footer-rail")
            .captureToImage().toPixelMap()
        val railX = (1f * composeRule.density.density).toInt()
        val railInset = (8f * composeRule.density.density).toInt()
        assertTrue(firstPixels[railX, 0] != firstPixels[railX, railInset])
        assertTrue(
            footerPixels[railX, footerPixels.height - 1] !=
                footerPixels[railX, footerPixels.height - railInset],
        )
        val overflow = composeRule.onNodeWithText("全5件を表示")
        assertTrue(
            overflow.fetchSemanticsNode().boundsInRoot.height >=
                48f * composeRule.density.density,
        )
        overflow.performClick()
        composeRule.onNodeWithText("body2").performClick()
        // 区切り線に接する余白も、それぞれの操作領域に含まれる。
        sourceRail.performTouchInput { click(Offset(center.x, sourceBounds.height - 1f)) }
        composeRule.onNodeWithTag("reply-preview-source-footer-rail")
            .performTouchInput { click(Offset(center.x, 1f)) }

        assertEquals(listOf(sourceNumbers, sourceNumbers), openedLists)
        assertEquals(listOf(2, 2), openedPosts)

        // 全件表示がない場合も、最後のレスの縦線を下端から離す。
        composeRule.runOnIdle { state = state.copy(replySourceNumbers = listOf(2, 4, 6)) }
        val lastPixels = composeRule.onNodeWithTag("reply-preview-source-rail-6")
            .captureToImage().toPixelMap()
        assertTrue(
            lastPixels[railX, lastPixels.height - 1] !=
                lastPixels[railX, lastPixels.height - railInset],
        )
    }
}
