package slevo.composeapp.category

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

/** カテゴリ一覧の読み込み、失敗、再試行、重複要求の状態遷移を確認する。 */
@OptIn(ExperimentalCoroutinesApi::class)
class CategoryListControllerTest {
    private val news = CategoryListItem("1", "ニュース", 12)
    private val chat = CategoryListItem("2", "雑談", 4)

    @Test
    fun loadsCategoriesAndKeepsTitle() = runTest {
        var calls = 0
        val controller = CategoryListController(
            repository = CategoryListRepository {
                calls++
                listOf(news, chat)
            },
            scope = this,
            title = "5ch.io",
        )
        assertTrue(controller.state.value.isLoading)
        advanceUntilIdle()

        val state = controller.state.value
        assertEquals("5ch.io", state.title)
        assertEquals(listOf(news, chat), state.categories)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals(1, calls)
    }

    @Test
    fun exposesFailureAndRetriesFromErrorState() = runTest {
        var calls = 0
        val controller = CategoryListController(
            repository = CategoryListRepository {
                calls++
                if (calls == 1) error("通信に失敗しました") else listOf(news)
            },
            scope = this,
            title = "5ch.io",
        )
        advanceUntilIdle()
        assertEquals("通信に失敗しました", controller.state.value.errorMessage)
        assertFalse(controller.state.value.isLoading)

        controller.onEvent(CategoryListEvent.Retry)
        advanceUntilIdle()
        assertEquals(listOf(news), controller.state.value.categories)
        assertNull(controller.state.value.errorMessage)
        assertEquals(2, calls)
    }

    @Test
    fun ignoresRetryWhileLoading() = runTest {
        val response = CompletableDeferred<List<CategoryListItem>>()
        var calls = 0
        val controller = CategoryListController(
            repository = CategoryListRepository {
                calls++
                response.await()
            },
            scope = this,
        )
        runCurrent()
        assertEquals(1, calls)
        controller.onEvent(CategoryListEvent.Retry)
        runCurrent()
        assertEquals(1, calls)
        assertTrue(controller.state.value.isLoading)

        response.complete(listOf(chat))
        advanceUntilIdle()
        assertEquals(listOf(chat), controller.state.value.categories)
        assertFalse(controller.state.value.isLoading)
        assertEquals(1, calls)
    }
}
