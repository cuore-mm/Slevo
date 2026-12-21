package com.websarva.wings.android.slevo.data.datasource.remote.impl

import com.websarva.wings.android.slevo.data.model.BbsMenuContent
import com.websarva.wings.android.slevo.data.model.Board
import com.websarva.wings.android.slevo.data.repository.fake.FakeAppLogger
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test

/** AndroidのOkHttp取得結果が共通パーサー経由でも旧Androidのカテゴリ・板の形を保つことを確認する。 */
class BbsMenuDataSourceImplTest {
    /** Shift_JISのHTMLメニューでカテゴリと板の掲載順、相対URLの解決結果を確認する。 */
    @Test
    fun htmlMenuPreservesOrderAndResolvesBoardUrls() = runTest {
        val html = """
            <head><base href="https://menu.example.org/"></head>
            <font>
            <a href="https://example.org/">案内</a>
            <b>雑談</b><br>
            <a href="https://a.5ch.net/demo/">質問 &amp; 雑談</a><br>
            <a href="/other/">別の板</a>
            <b>空のカテゴリ</b>
            <b>ニュース</b><a href="https://b.5ch.io/news/">速報</a>
            </font>
        """.trimIndent()
        val client = clientReturning(MENU_URL, html.shiftJisBody("text/html"))

        assertEquals(
            listOf(
                BbsMenuContent(
                    "雑談",
                    listOf(
                        Board("質問 & 雑談", "https://a.5ch.net/demo/"),
                        Board("別の板", "https://menu.example.org/other/"),
                    ),
                ),
                BbsMenuContent("空のカテゴリ", emptyList()),
                BbsMenuContent("ニュース", listOf(Board("速報", "https://b.5ch.io/news/"))),
            ),
            BbsMenuDataSourceImpl(client, FakeAppLogger()).fetchBbsMenu(MENU_URL),
        )
    }

    /** JSONメニューでもカテゴリ、板名、URLと掲載順を維持することを確認する。 */
    @Test
    fun jsonMenuPreservesOrderAndBoardUrls() = runTest {
        val json = """
            {"menu_list":[
                {"category_name":"ニュース","category_content":[
                    {"board_name":"速報","url":"https://b.5ch.io/news/"},
                    {"board_name":"地域","url":"https://b.5ch.io/local/"}
                ]},
                {"category_name":"雑談","category_content":[]}
            ]}
        """.trimIndent()
        val client = clientReturning(MENU_URL, json.toResponseBody("application/json".toMediaType()))

        assertEquals(
            listOf(
                BbsMenuContent(
                    "ニュース",
                    listOf(
                        Board("速報", "https://b.5ch.io/news/"),
                        Board("地域", "https://b.5ch.io/local/"),
                    ),
                ),
                BbsMenuContent("雑談", emptyList()),
            ),
            BbsMenuDataSourceImpl(client, FakeAppLogger()).fetchBbsMenu(MENU_URL),
        )
    }

    /** サーバーが失敗応答を返した場合は null を返す。 */
    @Test
    fun unsuccessfulResponseReturnsNull() = runTest {
        val client = clientReturning(
            MENU_URL,
            "error".toResponseBody("text/plain".toMediaType()),
            status = 500,
        )

        assertEquals(null, BbsMenuDataSourceImpl(client, FakeAppLogger()).fetchBbsMenu(MENU_URL))
    }

    /** バイト列としてShift_JISのレスポンスを用意する。 */
    private fun String.shiftJisBody(type: String): ResponseBody =
        toByteArray(charset("Shift_JIS")).toResponseBody("$type; charset=Shift_JIS".toMediaType())

    /** 要求先を照合し、ソケットを開かずに固定レスポンスを返す。 */
    private fun clientReturning(
        url: String,
        body: ResponseBody,
        status: Int = 200,
    ): OkHttpClient = OkHttpClient.Builder().addInterceptor { chain ->
        val request: Request = chain.request()
        assertEquals(url, request.url.toString())
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(status)
            .message(if (status == 200) "OK" else "Error")
            .body(body)
            .build()
    }.build()

    private companion object {
        const val MENU_URL = "https://menu.example.org/bbsmenu.html"
    }
}
