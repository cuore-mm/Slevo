package slevo.composeapp.category

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import slevo.category.CategoryListItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** カテゴリ一覧画面の2列表示、状態表示、カテゴリ選択、戻る操作を確認する。 */
@OptIn(ExperimentalTestApi::class)
class CategoryListScreenTest {
    private val news = CategoryListItem("0:ニュース", "ニュース", 12)
    private val chat = CategoryListItem("1:雑談", "雑談", 4)

    /** カテゴリ名と板数を表示し、選択と戻る操作を親へ通知する。 */
    @Test
    fun showsCategoriesAndReportsSelectionAndBack() = runComposeUiTest {
        var clicked: CategoryListItem? = null
        var backClicks = 0
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                CategoryListScreen(
                    state = CategoryListUiState(title = "5ch.io", categories = listOf(news, chat)),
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

    /** エラー時はメッセージだけを表示し、再試行ボタンを追加しない。 */
    @Test
    fun showsErrorWithoutRetryButton() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                CategoryListScreen(
                    state = CategoryListUiState(title = "5ch.io", errorMessage = "通信に失敗しました"),
                    onCategoryClick = {},
                )
            }
        }

        onNodeWithText("通信に失敗しました").assertIsDisplayed()
        onNodeWithText("再試行").assertDoesNotExist()
    }

    /** 空の場合は共通の空表示を出す。 */
    @Test
    fun showsEmptyState() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                CategoryListScreen(
                    state = CategoryListUiState(title = "5ch.io"),
                    onCategoryClick = {},
                )
            }
        }

        onNodeWithTag("category-empty").assertIsDisplayed()
    }

    /** 読み込み中はインジケーターを表示する。 */
    @Test
    fun showsLoadingIndicator() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                CategoryListScreen(
                    state = CategoryListUiState(title = "5ch.io", isLoading = true),
                    onCategoryClick = {},
                )
            }
        }

        onNodeWithTag("category-loading").assertIsDisplayed()
    }

    /** 奇数件の最終行は左セルだけに項目を置き、右セルにクリック可能な項目を作らない。 */
    @Test
    fun oddCategoryCountLeavesLastRightCellEmpty() = runComposeUiTest {
        val third = CategoryListItem("2:生活", "生活", 54)
        var clicked: CategoryListItem? = null
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                CategoryGrid(
                    categories = listOf(news, chat, third),
                    onCategoryClick = { clicked = it },
                )
            }
        }

        val enabledItems = onAllNodes(hasClickAction() and isEnabled()).fetchSemanticsNodes()
        assertEquals(3, enabledItems.size)

        val thirdBounds = onNodeWithText("生活").fetchSemanticsNode().boundsInRoot
        val firstBounds = onNodeWithText("ニュース").fetchSemanticsNode().boundsInRoot
        assertTrue(thirdBounds.top > firstBounds.top)
        assertEquals(firstBounds.left, thirdBounds.left, 0.5f)

        onNodeWithText("生活").performClick()
        assertEquals(third, clicked)
    }
}
