package slevo.composeapp

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import slevo.MenuBoard
import slevo.MenuCategory
import slevo.thread.ThreadListItem
import kotlin.test.Test
import kotlin.test.assertEquals

/** iOSの画面履歴が、サービス一覧、カテゴリ一覧、板一覧、スレ一覧と戻る操作を共有画面で扱うことを確認する。 */
@OptIn(ExperimentalTestApi::class)
class IosBrowsingAppTest {
    private val categories = (0 until 26).map { index ->
        MenuCategory(
            name = "カテゴリ$index",
            boards = listOf(
                MenuBoard("板${index}A", "https://example.org/$index/a/"),
                MenuBoard("板${index}B", "https://example.org/$index/b/"),
            ),
        )
    }
    private val threads = listOf(
        ThreadListItem("1700000001", "ニュース速報のスレ", 23, momentum = 3.5),
        ThreadListItem("1700000002", "雑談スレ", 12, momentum = 1.2),
    )

    @Test
    fun navigatesFromServiceToThreadListAndRestoresCategoryScroll() = runComposeUiTest {
        setContent {
            IosBrowsingApp(
                fetchMenu = { categories },
                fetchThreads = { threads },
            )
        }
        waitUntil(timeoutMillis = 10_000) {
            onAllNodes(hasText("5ch.io")).fetchSemanticsNodes().size == 1
        }
        onNodeWithText("(52)").assertIsDisplayed()
        onNodeWithText("5ch.io").performClick()

        waitUntil(timeoutMillis = 10_000) {
            onAllNodes(hasText("カテゴリ0")).fetchSemanticsNodes().size == 1
        }
        onNodeWithTag("category-list").performScrollToIndex(10)
        onNodeWithText("カテゴリ20").performClick()

        waitUntil(timeoutMillis = 10_000) {
            onAllNodes(hasText("板20A")).fetchSemanticsNodes().size == 1
        }
        onNodeWithText("5ch.io > カテゴリ20").assertIsDisplayed()
        onNodeWithText("板20A").assertIsDisplayed()
        onNodeWithText("板20B").assertIsDisplayed()

        onNodeWithText("板20A").performClick()
        waitUntil(timeoutMillis = 10_000) {
            onAllNodes(hasText("ニュース速報のスレ")).fetchSemanticsNodes().size == 1
        }
        onNodeWithText("板20A").assertIsDisplayed()
        onNodeWithText("雑談スレ").assertIsDisplayed()

        onNodeWithContentDescription("戻る").performClick()
        waitUntil(timeoutMillis = 10_000) {
            onAllNodes(hasText("板20A")).fetchSemanticsNodes().size == 1
        }
        onNodeWithText("5ch.io > カテゴリ20").assertIsDisplayed()
        onNodeWithContentDescription("戻る").performClick()
        onNodeWithText("カテゴリ20").assertIsDisplayed()
        onNodeWithContentDescription("戻る").performClick()
        onNodeWithText("5ch.io").assertIsDisplayed()
    }

    @Test
    fun retriesMenuFetchFromServiceList() = runComposeUiTest {
        var calls = 0
        setContent {
            IosBrowsingApp(
                fetchMenu = {
                    calls++
                    if (calls == 1) error("板メニューを取得できません") else categories.take(1)
                },
                fetchThreads = { emptyList() },
            )
        }
        waitUntil(timeoutMillis = 10_000) {
            onAllNodes(hasText("板メニューを取得できません")).fetchSemanticsNodes().size == 1
        }
        onNodeWithText("再試行").performClick()
        waitUntil(timeoutMillis = 10_000) {
            onAllNodes(hasText("5ch.io")).fetchSemanticsNodes().size == 1
        }
        onNodeWithText("(2)").assertIsDisplayed()
    }

    @Test
    fun retriesThreadFetchAndFiltersThreadsBySearch() = runComposeUiTest {
        var threadCalls = 0
        setContent {
            IosBrowsingApp(
                fetchMenu = { categories.take(1) },
                fetchThreads = {
                    threadCalls++
                    if (threadCalls == 1) error("subject.txtを取得できません") else threads
                },
            )
        }
        waitUntil(timeoutMillis = 10_000) {
            onAllNodes(hasText("5ch.io")).fetchSemanticsNodes().size == 1
        }
        onNodeWithText("5ch.io").performClick()
        waitUntil(timeoutMillis = 10_000) {
            onAllNodes(hasText("カテゴリ0")).fetchSemanticsNodes().size == 1
        }
        onNodeWithText("カテゴリ0").performClick()
        waitUntil(timeoutMillis = 10_000) {
            onAllNodes(hasText("板0A")).fetchSemanticsNodes().size == 1
        }
        onNodeWithText("板0A").performClick()

        waitUntil(timeoutMillis = 10_000) {
            onAllNodes(hasText("subject.txtを取得できません")).fetchSemanticsNodes().size == 1
        }
        onNodeWithText("再試行").performClick()
        waitUntil(timeoutMillis = 10_000) {
            onAllNodes(hasText("ニュース速報のスレ")).fetchSemanticsNodes().size == 1
        }
        onNodeWithText("雑談スレ").assertIsDisplayed()

        onNodeWithContentDescription("検索").performClick()
        onNodeWithTag("bbs-search-field").performTextInput("速報")
        waitUntil(timeoutMillis = 10_000) {
            onAllNodes(hasText("雑談スレ")).fetchSemanticsNodes().isEmpty()
        }
        onNodeWithText("ニュース速報のスレ").assertIsDisplayed()

        onNodeWithContentDescription("検索を閉じる").performClick()
        waitUntil(timeoutMillis = 10_000) {
            onAllNodes(hasText("雑談スレ")).fetchSemanticsNodes().size == 1
        }
        assertEquals(2, threadCalls)
    }
}
