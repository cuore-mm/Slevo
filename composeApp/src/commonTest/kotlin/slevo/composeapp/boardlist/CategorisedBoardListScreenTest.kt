package slevo.composeapp.boardlist

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import slevo.board.BoardListItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 板一覧の2列表示、奇数件の空セル、区切り線、板選択を確認する。 */
@OptIn(ExperimentalTestApi::class)
class CategorisedBoardListScreenTest {
    private val news = BoardListItem("1", "ニュース速報+", "https://example.org/news/")
    private val local = BoardListItem("2", "地域", "https://example.org/local/")
    private val third = BoardListItem("3", "生活", "https://example.org/life/")

    /** 板名を2列で表示し、板選択を通知する。 */
    @Test
    fun showsBoardsInTwoColumnsAndReportsSelection() = runComposeUiTest {
        var clicked: BoardListItem? = null
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                CategorisedBoardListScreen(
                    boards = listOf(news, local),
                    onBoardClick = { clicked = it },
                )
            }
        }

        onNodeWithText("ニュース速報+").assertIsDisplayed()
        onNodeWithText("地域").assertIsDisplayed()
        onNodeWithText("地域").performClick()
        assertEquals(local, clicked)
    }

    /** 奇数件の最終行は左セルだけを置き、右セルをクリック可能にしない。 */
    @Test
    fun oddBoardCountLeavesLastRightCellEmpty() = runComposeUiTest {
        var clicked: BoardListItem? = null
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                CategorisedBoardListScreen(
                    boards = listOf(news, local, third),
                    onBoardClick = { clicked = it },
                )
            }
        }

        val enabledItems = onAllNodes(hasClickAction() and isEnabled()).fetchSemanticsNodes()
        assertEquals(3, enabledItems.size)

        val thirdBounds = onNodeWithText("生活").fetchSemanticsNode().boundsInRoot
        val firstBounds = onNodeWithText("ニュース速報+").fetchSemanticsNode().boundsInRoot
        assertTrue(thirdBounds.top > firstBounds.top)
        assertEquals(firstBounds.left, thirdBounds.left, 0.5f)

        onNodeWithText("生活").performClick()
        assertEquals(third, clicked)
    }

    /** 2行のときは最終行の下に区切り線を出さず、1本だけにする。 */
    @Test
    fun lastRowHasNoBottomDivider() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                CategorisedBoardListScreen(
                    boards = listOf(news, local, third),
                    onBoardClick = {},
                )
            }
        }

        val dividers = onAllNodesWithTag("board-divider").fetchSemanticsNodes()
        assertEquals(1, dividers.size)
    }

    /** 渡したcontentPaddingは既定余白に加えて一覧本体の内側余白に使う。 */
    @Test
    fun appliesContentPaddingToList() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                CategorisedBoardListScreen(
                    boards = listOf(news, local),
                    onBoardClick = {},
                    contentPadding = PaddingValues(top = 60.dp),
                )
            }
        }

        val top = onNodeWithText("ニュース速報+").fetchSemanticsNode().boundsInRoot.top
        assertTrue(top >= 50f, "expected top content padding, but top was $top")
    }
}
