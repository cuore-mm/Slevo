package com.websarva.wings.android.slevo.ui.thread.res

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.websarva.wings.android.slevo.ui.theme.SlevoTheme
import com.websarva.wings.android.slevo.ui.thread.state.ReplyPreviewFooterUiState
import com.websarva.wings.android.slevo.ui.thread.state.ReplyTargetUnavailableRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 返信元と返信先のフッターで件数・矢印・未取得範囲の配置を検証する。 */
@RunWith(AndroidJUnit4::class)
class ReplyPreviewFooterTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** 矢印の配置を切り替えても、未取得範囲は件数の下に表示される。 */
    @Test
    fun arrowPositionAndUnavailableRangesFollowFooterState() {
        // --- 表示状態とフッター ---
        var arrowNextToCount by mutableStateOf(true)
        var state: ReplyPreviewFooterUiState by mutableStateOf(
            ReplyPreviewFooterUiState.MoreAndUnavailable(
                count = 5,
                ranges = listOf(ReplyTargetUnavailableRange(101, 103)),
            ),
        )
        composeRule.setContent {
            SlevoTheme {
                ReplyPreviewFooterContent(
                    state = state,
                    modifier = Modifier.testTag("footer"),
                    arrowNextToCount = arrowNextToCount,
                )
            }
        }

        // --- 返信元: 件数と矢印を右寄せし、未取得範囲は下 ---
        val count = composeRule.onNodeWithTag("reply-preview-footer-count", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val inlineArrow = composeRule.onNodeWithTag("reply-preview-footer-inline-arrow", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val range = composeRule.onNodeWithText("レス101〜103は未取得です", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val inlineFooter = composeRule.onNodeWithTag("footer", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertEquals(4f * composeRule.density.density, inlineArrow.left - count.right, 0.5f)
        assertEquals(inlineFooter.right, inlineArrow.right, 0.5f)
        assertTrue(range.top >= inlineArrow.bottom)
        composeRule.onNodeWithTag("reply-preview-footer-end-arrow", useUnmergedTree = true)
            .assertDoesNotExist()

        // --- 返信先: 矢印は従来どおり右端 ---
        composeRule.runOnIdle { arrowNextToCount = false }
        val footer = composeRule.onNodeWithTag("footer", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val endArrow = composeRule.onNodeWithTag("reply-preview-footer-end-arrow", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertEquals(footer.right, endArrow.right, 0.5f)
        composeRule.onNodeWithTag("reply-preview-footer-inline-arrow", useUnmergedTree = true)
            .assertDoesNotExist()
        composeRule.onNodeWithText("レス101〜103は未取得です", useUnmergedTree = true).assertExists()

        // 未取得範囲だけのときは矢印を表示しない。
        composeRule.runOnIdle {
            state = ReplyPreviewFooterUiState.Unavailable(listOf(ReplyTargetUnavailableRange(101, 103)))
        }
        composeRule.onNodeWithTag("reply-preview-footer-count", useUnmergedTree = true)
            .assertDoesNotExist()
        composeRule.onNodeWithTag("reply-preview-footer-end-arrow", useUnmergedTree = true)
            .assertDoesNotExist()
    }
}
