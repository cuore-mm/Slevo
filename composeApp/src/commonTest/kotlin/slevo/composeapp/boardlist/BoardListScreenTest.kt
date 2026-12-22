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

/** 板一覧のタイトル、戻る操作、読み込み・空・エラー表示を確認する。 */
@OptIn(ExperimentalTestApi::class)
class BoardListScreenTest {
    private val news = BoardListItem("1", "ニュース速報+", "https://example.org/news/")
    private val local = BoardListItem("2", "地域", "https://example.org/local/")

    /** タイトルと板名を表示し、板選択と戻る操作を親へ通知する。 */
    @Test
    fun showsBoardsAndReportsSelectionAndBack() = runComposeUiTest {
        var clicked: BoardListItem? = null
        var backClicks = 0
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                BoardListScreen(
                    state = BoardListUiState(
                        title = "5ch.io > ニュース",
                        boards = listOf(news, local),
                    ),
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

    /** 読み込み中はインジケーターを表示する。 */
    @Test
    fun showsLoadingIndicator() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                BoardListScreen(
                    state = BoardListUiState(title = "5ch.io > ニュース", isLoading = true),
                    onBoardClick = {},
                )
            }
        }

        onNodeWithTag("board-loading").assertIsDisplayed()
    }

    /** 空の場合は共通の空表示を出す。 */
    @Test
    fun showsEmptyState() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                BoardListScreen(
                    state = BoardListUiState(title = "5ch.io > ニュース"),
                    onBoardClick = {},
                )
            }
        }

        onNodeWithTag("board-empty").assertIsDisplayed()
    }

    /** エラー時は文言だけを表示し、再試行ボタンを追加しない。 */
    @Test
    fun showsErrorWithoutRetryButton() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                BoardListScreen(
                    state = BoardListUiState(
                        title = "5ch.io > ニュース",
                        errorMessage = "板一覧を取得できません",
                    ),
                    onBoardClick = {},
                )
            }
        }

        onNodeWithText("板一覧を取得できません").assertIsDisplayed()
        onNodeWithText("再試行").assertDoesNotExist()
    }
}
