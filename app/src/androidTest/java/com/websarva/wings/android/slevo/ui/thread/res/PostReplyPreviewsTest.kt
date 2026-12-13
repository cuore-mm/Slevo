package com.websarva.wings.android.slevo.ui.thread.res

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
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
import com.websarva.wings.android.slevo.ui.thread.state.ThreadPostUiModel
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

    /** 見出しや区切り線のない引用風表示と省略操作を検証する。 */
    @Test
    fun showsThreeOldestSourcesAndOpensCompleteOverflowList() {
        // --- Fixture ---
        val sourceNumbers = listOf(2, 4, 6, 8, 10)
        val openedPosts = mutableListOf<Int>()
        val openedLists = mutableListOf<List<Int>>()
        var state by mutableStateOf(
            PostReplyPreviewUiState(
                replySourcePreviews = listOf(2, 4, 6).map { number ->
                    ReplyPreviewPostUiModel(
                        number, "name$number", "id$number", "body$number", emptyList(),
                        isMyPost = number == 2,
                    )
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
        composeRule.onNodeWithText("2", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("name2  ID:id2", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("body2").assertExists()
        composeRule.onNodeWithText("body4").assertExists()
        composeRule.onNodeWithText("body6").assertExists()
        composeRule.onAllNodesWithTag("reply-preview-source-divider").assertCountEquals(0)
        composeRule.onAllNodesWithTag("reply-preview-source-footer-divider").assertCountEquals(0)
        val sourceRail = composeRule.onNodeWithTag("reply-preview-source-rail-2")
        val sourceBounds = sourceRail.fetchSemanticsNode().boundsInRoot
        assertTrue(sourceBounds.height > 0f)
        val lastRail = composeRule.onNodeWithTag("reply-preview-source-rail-6")
            .fetchSemanticsNode().boundsInRoot
        val footer = composeRule.onNodeWithTag("reply-preview-source-footer")
            .fetchSemanticsNode().boundsInRoot
        assertEquals(lastRail.bottom, footer.top, 0.5f)
        assertTrue(footer.width < lastRail.width)
        assertEquals(lastRail.right, footer.right, 0.5f)
        assertEquals(
            sourceBounds.bottom,
            composeRule.onNodeWithTag("reply-preview-source-rail-4")
                .fetchSemanticsNode().boundsInRoot.top,
            0.5f,
        )
        // 両端の縦線はタップ領域の端ではなく、4dp内側から描画する。
        val firstPixels = sourceRail.captureToImage().toPixelMap()
        val footerPixels = composeRule.onNodeWithTag("reply-preview-source-footer")
            .captureToImage().toPixelMap()
        val railX = (1f * composeRule.density.density).toInt()
        val railInset = (8f * composeRule.density.density).toInt()
        assertTrue(firstPixels[railX, 0] != firstPixels[railX, railInset])
        val normalPixels = composeRule.onNodeWithTag("reply-preview-source-rail-4")
            .captureToImage().toPixelMap()
        assertTrue(firstPixels[railX, railInset] != normalPixels[railX, railInset])
        // 全件表示の左端にはレスと異なり縦線を描かない。
        val footerMiddle = footerPixels.height / 2
        assertEquals(footerPixels[railX, footerMiddle], footerPixels[railInset, footerMiddle])
        val overflow = composeRule.onNodeWithText("全5件を表示")
        val countBounds = composeRule.onNodeWithTag("reply-preview-footer-count", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val arrowBounds = composeRule.onNodeWithTag("reply-preview-footer-inline-arrow", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertEquals(4f * composeRule.density.density, arrowBounds.left - countBounds.right, 0.5f)
        assertEquals(
            with(composeRule.density) { POST_ITEM_HORIZONTAL_PADDING.toPx() },
            footer.right - arrowBounds.right,
            0.5f,
        )
        assertTrue(
            overflow.fetchSemanticsNode().boundsInRoot.height >=
                32f * composeRule.density.density,
        )

        // 自分の投稿状態が変わると縦線の色も通常色に戻る。
        composeRule.runOnIdle {
            state = state.copy(replySourcePreviews = state.replySourcePreviews.map { it.copy(isMyPost = false) })
        }
        val updatedPixels = sourceRail.captureToImage().toPixelMap()
        val updatedNormalPixels = composeRule.onNodeWithTag("reply-preview-source-rail-4")
            .captureToImage()
            .toPixelMap()
        assertEquals(updatedNormalPixels[railX, railInset], updatedPixels[railX, railInset])

        overflow.performClick()
        composeRule.onNodeWithText("body2").performClick()
        // レスと全件表示の境目も、それぞれの操作領域に含まれる。
        sourceRail.performTouchInput { click(Offset(center.x, sourceBounds.height - 1f)) }
        composeRule.onNodeWithTag("reply-preview-source-footer")
            .performTouchInput { click(Offset(center.x, 1f)) }
        // フッター左側の余白は一覧を開く操作領域に含まれない。
        composeRule.onNodeWithTag("reply-preview-source-footer-container", useUnmergedTree = true)
            .performTouchInput { click(Offset(1f, center.y)) }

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

    /** 返信元レスと幅を絞った全件表示の位置とタップ操作を検証する。 */
    @Test
    fun sourceActionsAndCompactFooterKeepAlignment() {
        // --- 投稿と返信元 ---
        val openedPosts = mutableListOf<Int>()
        val openedLists = mutableListOf<List<Int>>()
        var state by mutableStateOf(
            PostReplyPreviewUiState(
                replySourcePreviews = listOf(
                    ReplyPreviewPostUiModel(2, "name", "id", "source body", emptyList()),
                ),
                replySourceNumbers = listOf(2, 3),
            ),
        )
        composeRule.setContent {
            SlevoTheme {
                SharedTransitionLayout {
                    val sharedScope = this
                    AnimatedVisibility(visible = true) {
                        PostItem(
                            modifier = Modifier.testTag("host-post"),
                            post = ThreadPostUiModel(
                                header = ThreadPostUiModel.Header(
                                    name = "host", email = "", date = "", id = "host-id",
                                ),
                                body = ThreadPostUiModel.Body(content = "host body"),
                            ),
                            postNum = 1,
                            idIndex = 1,
                            idTotal = 1,
                            headerTextScale = 1f,
                            bodyTextScale = 1f,
                            lineHeight = TextDisplaySettingsConstraints.DEFAULT_LINE_HEIGHT,
                            replyPreviewState = state,
                            onReplyFromClick = { openedLists += it },
                            onReplyClick = { openedPosts += it },
                            onIdClick = {},
                            onUrlClick = {},
                            onThreadUrlClick = {},
                            transitionNamespace = "host-post",
                            onImageClick = { _, _, _, _ -> },
                            onImageLongPress = { _, _ -> },
                            onRequestMenu = {},
                            onShowTextMenu = { _, _ -> },
                            enableSharedElement = false,
                            sharedTransitionScope = sharedScope,
                            animatedVisibilityScope = this,
                        )
                    }
                }
            }
        }

        // --- 全件表示とレスの右端・下端 ---
        val host = composeRule.onNodeWithTag("host-post", useUnmergedTree = true)
        val hostBounds = host.fetchSemanticsNode().boundsInRoot
        val source = composeRule.onNodeWithTag("reply-preview-source-rail-2", useUnmergedTree = true)
        val sourceBounds = source.fetchSemanticsNode().boundsInRoot
        val footer = composeRule.onNodeWithTag("reply-preview-source-footer", useUnmergedTree = true)
        val footerBounds = footer.fetchSemanticsNode().boundsInRoot
        assertEquals(hostBounds.right, sourceBounds.right, 0.5f)
        assertEquals(hostBounds.right, footerBounds.right, 0.5f)
        assertTrue(footerBounds.width < sourceBounds.width)
        assertEquals(8f * composeRule.density.density, hostBounds.bottom - footerBounds.bottom, 0.5f)
        assertTrue(footerBounds.height >= 32f * composeRule.density.density)
        source.performTouchInput { click(Offset(sourceBounds.width - 1f, center.y)) }
        footer.performTouchInput { click(Offset(center.x, footerBounds.height - 1f)) }
        assertEquals(listOf(2), openedPosts)
        assertEquals(listOf(listOf(2, 3)), openedLists)

        // 全件表示がない場合もレスは親の右端まで広がる。
        composeRule.runOnIdle { state = state.copy(replySourceNumbers = listOf(2)) }
        val finalHost = host.fetchSemanticsNode().boundsInRoot
        val finalSource = source.fetchSemanticsNode().boundsInRoot
        assertEquals(finalHost.right, finalSource.right, 0.5f)
        assertEquals(8f * composeRule.density.density, finalHost.bottom - finalSource.bottom, 0.5f)
        val bodyBounds = composeRule.onNodeWithTag("reply-preview-body-2", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertEquals(8f * composeRule.density.density, finalSource.bottom - bodyBounds.bottom, 0.5f)
        assertEquals(
            with(composeRule.density) { POST_ITEM_HORIZONTAL_PADDING.toPx() },
            finalHost.right - bodyBounds.right,
            0.5f,
        )
        source.performTouchInput { click(Offset(center.x, finalSource.height - 1f)) }
        assertEquals(listOf(2, 2), openedPosts)
    }
}
