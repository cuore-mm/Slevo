package slevo.composeapp.boardlist

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import slevo.board.BoardListItem
import kotlin.test.Test
import kotlin.test.assertEquals

/** 板一覧の画面全体が、カテゴリ内の板と操作を正しく表示・通知することを確認する。 */
@OptIn(ExperimentalTestApi::class)
class BoardListScreenTest {
    private val news = BoardListItem("1", "ニュース速報+", "https://example.org/news/")
    private val local = BoardListItem("2", "地域", "https://example.org/local/")

    @Test
    fun showsBoardsAndReportsSelectionAndBack() = runComposeUiTest {
        var clicked: BoardListItem? = null
        var backClicks = 0
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                BoardListScreen(
                    state = BoardListUiState(title = "5ch.io > ニュース", boards = listOf(news, local)),
                    onEvent = {},
                    onBoardClick = { clicked = it },
                    onBack = { backClicks++ },
                )
            }
        }
        onNodeWithText("5ch.io > ニュース").assertIsDisplayed()
        onNodeWithText("ニュース速報+").assertIsDisplayed()
        onNodeWithText("地域").performClick()
        assertEquals(local, clicked)
        onNodeWithContentDescription("戻る").performClick()
        assertEquals(1, backClicks)
    }

    @Test
    fun showsErrorAndSendsRetryEvent() = runComposeUiTest {
        val events = mutableListOf<BoardListEvent>()
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                BoardListScreen(
                    state = BoardListUiState(title = "5ch.io > ニュース", errorMessage = "板一覧を取得できません"),
                    onEvent = { events += it },
                    onBoardClick = {},
                )
            }
        }
        onNodeWithText("板一覧を取得できません").assertIsDisplayed()
        onNodeWithText("再試行").performClick()
        assertEquals(listOf<BoardListEvent>(BoardListEvent.Retry), events)
    }

    @Test
    fun showsEmptyAndLoadingStates() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                BoardListScreen(
                    state = BoardListUiState(title = "5ch.io > ニュース"),
                    onEvent = {},
                    onBoardClick = {},
                )
            }
        }
        onNodeWithTag("board-empty").assertIsDisplayed()
    }

    @Test
    fun showsLoadingWhileFetching() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                BoardListScreen(
                    state = BoardListUiState(title = "5ch.io > ニュース", isLoading = true),
                    onEvent = {},
                    onBoardClick = {},
                )
            }
        }
        onNodeWithTag("board-loading").assertIsDisplayed()
    }
}
