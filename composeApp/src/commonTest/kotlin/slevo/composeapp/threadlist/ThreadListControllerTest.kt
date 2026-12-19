package slevo.composeapp.threadlist

import com.websarva.wings.android.slevo.ui.board.state.ThreadSortKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import slevo.thread.ThreadListItem
import slevo.thread.ThreadListRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** スレ一覧の取得、失敗、再試行、検索、並べ替えの状態遷移を確認する。 */
@OptIn(ExperimentalCoroutinesApi::class)
class ThreadListControllerTest {
    private val news = ThreadListItem("1700000001", "ニュース速報のスレ", 23, momentum = 1.5)
    private val chat = ThreadListItem("1700000002", "雑談スレ", 12, momentum = 3.5)
    private val special = ThreadListItem("5000000000", "案内スレ", 999, momentum = 9.9)

    @Test
    fun loadsThreadsAndKeepsTitle() = runTest {
        var calls = 0
        val controller = ThreadListController(
            repository = ThreadListRepository {
                calls++
                listOf(news, chat)
            },
            scope = this,
            title = "ニュース速報+",
        )
        assertTrue(controller.state.value.isLoading)
        advanceUntilIdle()

        val state = controller.state.value
        assertEquals("ニュース速報+", state.title)
        assertEquals(listOf(news, chat), state.threads)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals(1, calls)
    }

    @Test
    fun exposesFailureAndRetriesFromErrorState() = runTest {
        var calls = 0
        val controller = ThreadListController(
            repository = ThreadListRepository {
                calls++
                if (calls == 1) error("subject.txtを取得できません") else listOf(news)
            },
            scope = this,
        )
        advanceUntilIdle()
        assertEquals("subject.txtを取得できません", controller.state.value.errorMessage)
        assertFalse(controller.state.value.isLoading)

        controller.onEvent(ThreadListEvent.Retry)
        advanceUntilIdle()
        assertEquals(listOf(news), controller.state.value.threads)
        assertNull(controller.state.value.errorMessage)
        assertEquals(2, calls)
    }

    @Test
    fun keepsExistingThreadsWhenRefreshFails() = runTest {
        var calls = 0
        val controller = ThreadListController(
            repository = ThreadListRepository {
                calls++
                if (calls == 2) error("更新に失敗しました") else listOf(news)
            },
            scope = this,
        )
        advanceUntilIdle()

        controller.onEvent(ThreadListEvent.Refresh)
        advanceUntilIdle()

        val failed = controller.state.value
        assertEquals(listOf(news), failed.threads)
        assertEquals("更新に失敗しました", failed.errorMessage)
        assertFalse(failed.isLoading)

        controller.onEvent(ThreadListEvent.Retry)
        advanceUntilIdle()
        assertEquals(listOf(news), controller.state.value.threads)
        assertNull(controller.state.value.errorMessage)
        assertEquals(3, calls)
    }

    @Test
    fun ignoresRefreshWhileLoading() = runTest {
        val response = CompletableDeferred<List<ThreadListItem>>()
        var calls = 0
        val controller = ThreadListController(
            repository = ThreadListRepository {
                calls++
                response.await()
            },
            scope = this,
        )
        runCurrent()
        assertEquals(1, calls)

        controller.onEvent(ThreadListEvent.Refresh)
        runCurrent()
        assertEquals(1, calls)
        assertTrue(controller.state.value.isLoading)

        response.complete(listOf(news))
        advanceUntilIdle()
        assertEquals(listOf(news), controller.state.value.threads)
        assertFalse(controller.state.value.isLoading)
    }

    @Test
    fun opensAndClosesSearchAndFiltersByTitle() = runTest {
        val controller = ThreadListController(
            repository = ThreadListRepository { listOf(news, chat) },
            scope = this,
        )
        advanceUntilIdle()

        controller.onEvent(ThreadListEvent.OpenSearch)
        assertTrue(controller.state.value.isSearchActive)

        controller.onEvent(ThreadListEvent.SearchQueryChanged("にゅーす"))
        assertEquals(listOf(news), controller.state.value.threads)

        controller.onEvent(ThreadListEvent.CloseSearch)
        val closed = controller.state.value
        assertFalse(closed.isSearchActive)
        assertEquals("", closed.searchQuery)
        assertEquals(listOf(news, chat), closed.threads)
    }

    @Test
    fun sortsBySelectedKeyAndTogglesOrderForNonDefaultSort() = runTest {
        val controller = ThreadListController(
            repository = ThreadListRepository { listOf(news, special, chat) },
            scope = this,
        )
        advanceUntilIdle()

        controller.onEvent(ThreadListEvent.OpenSortSheet)
        assertTrue(controller.state.value.showSortSheet)

        controller.onEvent(ThreadListEvent.SortKeySelected(ThreadSortKey.MOMENTUM))
        assertEquals(listOf(chat, news, special), controller.state.value.threads)

        controller.onEvent(ThreadListEvent.ToggleSortOrder)
        assertTrue(controller.state.value.isSortAscending)
        assertEquals(listOf(news, chat, special), controller.state.value.threads)

        controller.onEvent(ThreadListEvent.CloseSortSheet)
        assertFalse(controller.state.value.showSortSheet)
    }

    @Test
    fun ignoresSortOrderToggleForDefaultSort() = runTest {
        val controller = ThreadListController(
            repository = ThreadListRepository { listOf(news, chat) },
            scope = this,
        )
        advanceUntilIdle()

        controller.onEvent(ThreadListEvent.ToggleSortOrder)

        assertFalse(controller.state.value.isSortAscending)
        assertEquals(listOf(news, chat), controller.state.value.threads)
    }
}
