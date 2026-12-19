package slevo.composeapp.category

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import slevo.category.CategoryListItem
import kotlin.test.Test
import kotlin.test.assertEquals

/** カテゴリ一覧の画面全体が、状態と操作を両OSで正しく表示・通知することを確認する。 */
@OptIn(ExperimentalTestApi::class)
class CategoryListScreenTest {
    private val news = CategoryListItem("1", "ニュース", 12)
    private val chat = CategoryListItem("2", "雑談", 4)

    @Test
    fun showsCategoriesAndReportsSelectionAndBack() = runComposeUiTest {
        var clicked: CategoryListItem? = null
        var backClicks = 0
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                CategoryListScreen(
                    state = CategoryListUiState(title = "5ch.io", categories = listOf(news, chat)),
                    onEvent = {},
                    onCategoryClick = { clicked = it },
                    onBack = { backClicks++ },
                )
            }
        }

        onNodeWithText("5ch.io").assertIsDisplayed()
        onNodeWithText("ニュース").assertIsDisplayed()
        onNodeWithText("(12)").assertIsDisplayed()
        onNodeWithText("雑談").performClick()
        assertEquals(chat, clicked)

        onNodeWithContentDescription("戻る").performClick()
        assertEquals(1, backClicks)
    }

    @Test
    fun showsErrorAndSendsRetryEvent() = runComposeUiTest {
        val events = mutableListOf<CategoryListEvent>()
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                CategoryListScreen(
                    state = CategoryListUiState(title = "5ch.io", errorMessage = "通信に失敗しました"),
                    onEvent = { events += it },
                    onCategoryClick = {},
                )
            }
        }

        onNodeWithText("通信に失敗しました").assertIsDisplayed()
        onNodeWithText("再試行").performClick()
        assertEquals(listOf<CategoryListEvent>(CategoryListEvent.Retry), events)
    }

    @Test
    fun showsEmptyAndLoadingStates() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                CategoryListScreen(
                    state = CategoryListUiState(title = "5ch.io"),
                    onEvent = {},
                    onCategoryClick = {},
                )
            }
        }
        onNodeWithTag("category-empty").assertIsDisplayed()
    }

    @Test
    fun showsLoadingIndicatorWhileFetching() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                CategoryListScreen(
                    state = CategoryListUiState(title = "5ch.io", isLoading = true),
                    onEvent = {},
                    onCategoryClick = {},
                )
            }
        }
        onNodeWithTag("category-loading").assertIsDisplayed()
    }
}
