package slevo

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.encodedPath
import kotlin.test.Test

/** iOSの画面から板を選択し、スレ一覧から元の板一覧へ戻る。 */
@OptIn(ExperimentalTestApi::class)
class BoardBrowsingUiTest {
    /** 合成メニューとsubject.txtを実際の画面操作で開く。 */
    @Test
    fun opensThreadsAndReturnsToBoards() = runComposeUiTest {
        HttpClient(MockEngine { request ->
            when (request.url.encodedPath) {
                "/bbsmenu.html" -> respond("<font><b>ニュース</b><a href='https://test.5ch.io/demo/'>検証板</a></font>")
                "/demo/subject.txt" -> respond("123.dat<>Test thread (23)")
                else -> error("Unexpected request: ${request.url}")
            }
        }).use { client ->
            val reader = ReaderViewModel("", client)
            setContent { ReaderScreen(reader) }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodes(hasText("板一覧")).fetchSemanticsNodes().size == 1
            }
            onNodeWithText("板一覧").performClick()
            waitUntil(timeoutMillis = 10_000) {
                onAllNodes(hasText("検証板")).fetchSemanticsNodes().size == 1
            }
            onNodeWithText("検証板").performClick()
            waitUntil(timeoutMillis = 10_000) {
                onAllNodes(hasText("Test thread")).fetchSemanticsNodes().size == 1
            }
            onNodeWithText("23", substring = true).assertIsDisplayed()
            onNodeWithText("‹ 戻る").performClick()
            onNodeWithText("検証板").assertIsDisplayed()
        }
    }
}
