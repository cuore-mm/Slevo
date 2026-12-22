package slevo.composeapp

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import slevo.menu.MenuBoard
import slevo.menu.MenuCategory
import kotlin.test.Test

/** iOSの固定データでサービス一覧からカテゴリ一覧、板一覧までの遷移と戻る操作を確認する。 */
@OptIn(ExperimentalTestApi::class)
class IosBrowsingAppTest {
    private val menu = listOf(
        MenuCategory(
            name = "ニュース",
            boards = listOf(
                MenuBoard("速報", "https://example.org/news/"),
                MenuBoard("地域", "https://example.org/local/"),
            ),
        ),
        MenuCategory(
            name = "雑談",
            boards = listOf(MenuBoard("無題", "https://example.org/chat/")),
        ),
    )

    /** サービス選択からカテゴリ・板一覧へ進み、戻る操作で元の一覧へ戻る。 */
    @Test
    fun navigatesServiceCategoryBoardAndBack() = runComposeUiTest {
        setContent {
            IosBrowsingApp(loadMenu = { menu })
        }
        waitForIdle()

        onNodeWithText("5ch.io").assertIsDisplayed()
        onNodeWithText("(3)").assertIsDisplayed()
        onNodeWithText("5ch.io").performClick()
        onNodeWithText("ニュース").assertIsDisplayed()
        onNodeWithText("ニュース").performClick()
        onNodeWithText("速報").assertIsDisplayed()
        onNodeWithText("地域").assertIsDisplayed()

        // 板選択は単位3までTODOコールバックで、画面は維持される。
        onNodeWithText("速報").performClick()
        onNodeWithText("速報").assertIsDisplayed()

        onNodeWithContentDescription("戻る").performClick()
        onNodeWithText("ニュース").assertIsDisplayed()
        onNodeWithContentDescription("戻る").performClick()
        onNodeWithText("(3)").assertIsDisplayed()
        onNodeWithText("5ch.io").assertIsDisplayed()
    }

    /** 追加・削除の確定は未実装でもダイアログと選択モードを閉じ、選択解除の戻る操作も動く。 */
    @Test
    fun showsAndClosesAddAndDeleteDialogs() = runComposeUiTest {
        setContent {
            IosBrowsingApp(loadMenu = { menu })
        }
        waitForIdle()

        onNodeWithContentDescription("板を追加").performClick()
        onNodeWithText("BBSMenuのURLを入力してください").assertIsDisplayed()
        onNodeWithText("キャンセル").performClick()
        onNodeWithText("BBSMenuのURLを入力してください").assertDoesNotExist()

        onNodeWithContentDescription("板を追加").performClick()
        onNode(hasSetTextAction()).performTextInput("https://menu.5ch.io/bbsmenu.html")
        onNodeWithText("追加").performClick()
        onNodeWithText("BBSMenuのURLを入力してください").assertDoesNotExist()

        onNodeWithText("5ch.io").performTouchInput { longClick() }
        onNodeWithText("1件の掲示板を削除しますか？").assertIsDisplayed()
        onNodeWithText("1件選択").assertIsDisplayed()
        onNodeWithText("キャンセル").performClick()
        onNodeWithText("1件の掲示板を削除しますか？").assertDoesNotExist()
        onNodeWithText("1件選択").assertIsDisplayed()
        onNodeWithContentDescription("戻る").performClick()
        onNodeWithText("1件選択").assertDoesNotExist()
        onNodeWithContentDescription("板を追加").assertIsDisplayed()

        onNodeWithText("5ch.io").performTouchInput { longClick() }
        onNodeWithText("削除").performClick()
        onNodeWithText("1件の掲示板を削除しますか？").assertDoesNotExist()
        onNodeWithText("1件選択").assertDoesNotExist()
        onNodeWithText("5ch.io").assertIsDisplayed()
    }

    /** カテゴリ一覧のスクロール位置は板一覧から戻ったときも復元される。 */
    @Test
    fun restoresCategoryScrollPositionAfterReturningFromBoards() = runComposeUiTest {
        val longMenu = List(60) { index ->
            MenuCategory(
                name = "カテゴリ$index",
                boards = listOf(MenuBoard("板$index", "https://example.org/board/$index/")),
            )
        }
        setContent {
            IosBrowsingApp(loadMenu = { longMenu })
        }
        waitForIdle()

        onNodeWithText("(60)").assertIsDisplayed()
        onNodeWithText("5ch.io").performClick()
        onNode(hasScrollAction()).performScrollToNode(hasText("カテゴリ59"))
        onNodeWithText("カテゴリ59").assertIsDisplayed()
        onNodeWithText("カテゴリ59").performClick()
        onNodeWithText("5ch.io > カテゴリ59").assertIsDisplayed()
        onNodeWithText("板59").assertIsDisplayed()

        onNodeWithContentDescription("戻る").performClick()
        onNodeWithText("カテゴリ59").assertIsDisplayed()
        onNodeWithText("カテゴリ0").assertDoesNotExist()
    }
}
