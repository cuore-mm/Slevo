package slevo.composeapp.boardlist

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import slevo.board.BoardListItem
import slevo.board.BoardListRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 板一覧の読み込み、失敗、再試行、重複要求の状態遷移を確認する。 */
@OptIn(ExperimentalCoroutinesApi::class)
class BoardListControllerTest {
    private val news = BoardListItem("1", "ニュース速報+", "https://example.org/news/")
    private val local = BoardListItem("2", "地域", "https://example.org/local/")

    @Test
    fun loadsBoardsAndKeepsTitle() = runTest {
        var calls = 0
        val controller = BoardListController(
            repository = BoardListRepository {
                calls++
                listOf(news, local)
            },
            scope = this,
            title = "5ch.io > ニュース",
        )
        assertTrue(controller.state.value.isLoading)
        advanceUntilIdle()

        val state = controller.state.value
        assertEquals("5ch.io > ニュース", state.title)
        assertEquals(listOf(news, local), state.boards)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals(1, calls)
    }

    @Test
    fun exposesFailureAndRetriesFromErrorState() = runTest {
        var calls = 0
        val controller = BoardListController(
            repository = BoardListRepository {
                calls++
                if (calls == 1) error("板一覧を取得できません") else listOf(news)
            },
            scope = this,
        )
        advanceUntilIdle()
        assertEquals("板一覧を取得できません", controller.state.value.errorMessage)
        assertFalse(controller.state.value.isLoading)

        controller.onEvent(BoardListEvent.Retry)
        advanceUntilIdle()
        assertEquals(listOf(news), controller.state.value.boards)
        assertNull(controller.state.value.errorMessage)
        assertEquals(2, calls)
    }

    @Test
    fun ignoresRetryWhileLoading() = runTest {
        val response = CompletableDeferred<List<BoardListItem>>()
        var calls = 0
        val controller = BoardListController(
            repository = BoardListRepository {
                calls++
                response.await()
            },
            scope = this,
        )
        runCurrent()
        assertEquals(1, calls)
        controller.onEvent(BoardListEvent.Retry)
        runCurrent()
        assertEquals(1, calls)
        assertTrue(controller.state.value.isLoading)

        response.complete(listOf(local))
        advanceUntilIdle()
        assertEquals(listOf(local), controller.state.value.boards)
        assertFalse(controller.state.value.isLoading)
    }
}
