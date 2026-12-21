package slevo.composeapp.category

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
import slevo.category.CategoryListItem
import slevo.category.CategoryListRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** カテゴリ一覧の読み込み、失敗、重複要求、キャンセル時の状態遷移を確認する。 */
@OptIn(ExperimentalCoroutinesApi::class)
class CategoryListControllerTest {
    private val news = CategoryListItem("1", "ニュース", 12)
    private val chat = CategoryListItem("2", "雑談", 4)

    /** 初回読み込みの結果をタイトルとともに保持し、読み込み中を解除する。 */
    @Test
    fun loadsCategoriesAndKeepsTitle() = runTest {
        var calls = 0
        val controller = CategoryListController(scope = this, title = "5ch.io")
        controller.load(CategoryListRepository {
            calls++
            listOf(news, chat)
        })
        assertTrue(controller.state.value.isLoading)
        advanceUntilIdle()

        val state = controller.state.value
        assertEquals("5ch.io", state.title)
        assertEquals(listOf(news, chat), state.categories)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals(1, calls)
    }

    /** 読み込み中の再要求を抑止する。 */
    @Test
    fun ignoresDuplicateLoadWhileLoading() = runTest {
        val response = CompletableDeferred<List<CategoryListItem>>()
        var calls = 0
        val controller = CategoryListController(scope = this)
        val repository = CategoryListRepository {
            calls++
            response.await()
        }
        controller.load(repository)
        runCurrent()
        controller.load(repository)
        runCurrent()
        assertEquals(1, calls)
        assertTrue(controller.state.value.isLoading)

        response.complete(listOf(chat))
        advanceUntilIdle()
        assertEquals(listOf(chat), controller.state.value.categories)
        assertFalse(controller.state.value.isLoading)
        assertEquals(1, calls)
    }

    /** 取得失敗時はメッセージを保持して読み込み中を解除する。 */
    @Test
    fun exposesFailureMessage() = runTest {
        val controller = CategoryListController(scope = this, title = "5ch.io")
        controller.load(CategoryListRepository { error("通信に失敗しました") })
        advanceUntilIdle()

        assertEquals("通信に失敗しました", controller.state.value.errorMessage)
        assertFalse(controller.state.value.isLoading)
    }

    /** CancellationExceptionはエラー表示へ変換せず、そのまま再throwする。 */
    @Test
    fun rethrowsCancellationWithoutUpdatingError() = runTest {
        val controllerScope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        try {
            val controller = CategoryListController(scope = controllerScope)
            controller.load(CategoryListRepository { throw CancellationException("cancelled") })
            advanceUntilIdle()

            assertNull(controller.state.value.errorMessage)
            assertTrue(controller.state.value.isLoading)
        } finally {
            controllerScope.cancel()
        }
    }
}
