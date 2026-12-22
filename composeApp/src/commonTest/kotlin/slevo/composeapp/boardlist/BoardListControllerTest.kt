package slevo.composeapp.boardlist

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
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

/** 板一覧の読み込み、失敗、重複要求、キャンセル時の状態遷移を確認する。 */
@OptIn(ExperimentalCoroutinesApi::class)
class BoardListControllerTest {
    private val news = BoardListItem("1", "ニュース速報+", "https://example.org/news/")
    private val local = BoardListItem("2", "地域", "https://example.org/local/")

    /** 初回読み込みの結果をタイトルとともに保持し、読み込み中を解除する。 */
    @Test
    fun loadsBoardsAndKeepsTitle() = runTest {
        var calls = 0
        val controller = BoardListController(scope = this, title = "5ch.io > ニュース")
        controller.load(BoardListRepository {
            calls++
            listOf(news, local)
        })
        assertTrue(controller.state.value.isLoading)
        advanceUntilIdle()

        val state = controller.state.value
        assertEquals("5ch.io > ニュース", state.title)
        assertEquals(listOf(news, local), state.boards)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals(1, calls)
    }

    /** 読み込み中の再要求を抑止する。 */
    @Test
    fun ignoresDuplicateLoadWhileLoading() = runTest {
        val response = CompletableDeferred<List<BoardListItem>>()
        var calls = 0
        val controller = BoardListController(scope = this)
        val repository = BoardListRepository {
            calls++
            response.await()
        }
        controller.load(repository)
        runCurrent()
        controller.load(repository)
        runCurrent()
        assertEquals(1, calls)
        assertTrue(controller.state.value.isLoading)

        response.complete(listOf(local))
        advanceUntilIdle()
        assertEquals(listOf(local), controller.state.value.boards)
        assertFalse(controller.state.value.isLoading)
        assertEquals(1, calls)
    }

    /** 取得失敗時はメッセージを保持して読み込み中を解除する。 */
    @Test
    fun exposesFailureMessage() = runTest {
        val controller = BoardListController(scope = this, title = "5ch.io > ニュース")
        controller.load(BoardListRepository { error("板一覧を取得できません") })
        advanceUntilIdle()

        assertEquals("板一覧を取得できません", controller.state.value.errorMessage)
        assertFalse(controller.state.value.isLoading)
    }

    /** CancellationExceptionはエラー表示へ変換せず、そのまま再throwする。 */
    @Test
    fun rethrowsCancellationWithoutUpdatingError() = runTest {
        val controllerScope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        try {
            val controller = BoardListController(scope = controllerScope)
            controller.load(BoardListRepository { throw CancellationException("cancelled") })
            advanceUntilIdle()

            assertNull(controller.state.value.errorMessage)
            assertTrue(controller.state.value.isLoading)
        } finally {
            controllerScope.cancel()
        }
    }
}
