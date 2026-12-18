package slevo

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.encodedPath
import io.ktor.http.HttpStatusCode
import kotlin.test.Test

/** iOSの画面から板を選択し、スレ一覧から元の板一覧へ戻る。 */
@OptIn(ExperimentalTestApi::class)
class BoardBrowsingUiTest {
    /** 合成メニューとsubject.txtを実際の画面操作で開く。 */
    @Test
    fun opensThreadsAndReturnsToBoards() = runComposeUiTest {
        val otherBoards = (1..40).joinToString("") {
            "<a href='https://test.5ch.io/board$it/'>検証板 $it</a>"
        }
        HttpClient(MockEngine { request ->
            when (request.url.encodedPath) {
                "/bbsmenu.html" -> respond("<font><b>ニュース</b>$otherBoards</font>")
                "/board39/subject.txt" -> respond("1700000001.dat<>Test thread (23)")
                else -> error("Unexpected request: ${request.url}")
            }
        }).use { client ->
            val reader = ReaderViewModel("", client)
            setContent { ReaderScreen(reader) }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodes(hasText("板一覧")).fetchSemanticsNodes().size == 1
            }
            onNodeWithText("板一覧").performClick()
            onNodeWithText("5ch.io").performClick()
            waitUntil(timeoutMillis = 10_000) {
                onAllNodes(hasText("ニュース")).fetchSemanticsNodes().size == 1
            }
            onNodeWithText("ニュース").performClick()
            onNodeWithText("板名・URLで検索").performTextInput("検証")
            onNodeWithTag("board-list").performScrollToIndex(19)
            onNodeWithText("検証板 39").performClick()
            waitUntil(timeoutMillis = 10_000) {
                onAllNodes(hasText("Test thread")).fetchSemanticsNodes().size == 1
            }
            onNodeWithText("23", substring = true).assertIsDisplayed()
            onNodeWithText("11/15 7:13", substring = true).assertIsDisplayed()
            onNodeWithText("‹ 戻る").performClick()
            onNodeWithText("検証").assertIsDisplayed()
            onNodeWithText("検証板 39").assertIsDisplayed()
            onNodeWithText("‹ 戻る").performClick()
            onNodeWithText("ニュース").assertIsDisplayed()
            onNodeWithText("‹ 戻る").performClick()
            onNodeWithText("5ch.io").assertIsDisplayed()
        }
    }


    /** 更新エラーで表示中のスレを失わず、再試行で新しい内容へ置き換える。 */
    @Test
    fun refreshFailureKeepsThreadsAndCanRetry() = runComposeUiTest {
        var subjectRequests = 0
        HttpClient(MockEngine { request ->
            when (request.url.encodedPath) {
                "/bbsmenu.html" -> respond("<font><b>ニュース</b><a href='https://test.5ch.io/demo/'>検証板</a></font>")
                "/demo/subject.txt" -> when (++subjectRequests) {
                    1 -> respond("1700000001.dat<>Before refresh (23)")
                    2 -> respond("", HttpStatusCode.ServiceUnavailable)
                    else -> respond("1700000002.dat<>After refresh (50)")
                }
                else -> error("Unexpected request: ${request.url}")
            }
        }).use { client ->
            val reader = ReaderViewModel("", client)
            setContent { ReaderScreen(reader) }
            onNodeWithText("板一覧").performClick()
            onNodeWithText("5ch.io").performClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText("ニュース")).fetchSemanticsNodes().size == 1 }
            onNodeWithText("ニュース").performClick()
            onNodeWithText("検証板").performClick()
            waitUntil(timeoutMillis = 10_000) {
                onAllNodes(hasText("Before refresh")).fetchSemanticsNodes().size == 1
            }
            onNodeWithText("更新").performClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText("再試行")).fetchSemanticsNodes().size == 1 }
            onNodeWithText("Before refresh").assertIsDisplayed()
            onNodeWithText("再試行").performClick()
            waitUntil(timeoutMillis = 10_000) {
                onAllNodes(hasText("After refresh")).fetchSemanticsNodes().size == 1
            }
        }
    }
}
