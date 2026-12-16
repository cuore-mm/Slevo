package com.websarva.wings.android.slevo.data.datasource.remote.impl

import com.websarva.wings.android.slevo.data.datasource.remote.SubjectFetchResult
import com.websarva.wings.android.slevo.data.model.BbsMenuContent
import com.websarva.wings.android.slevo.data.model.Board
import com.websarva.wings.android.slevo.data.repository.fake.FakeAppLogger
import com.websarva.wings.android.slevo.data.util.ThreadListParser
import com.websarva.wings.android.slevo.ui.util.keyToDatUrl
import kotlinx.coroutines.test.runTest
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 板・スレ一覧の移植時に比較するAndroid版の取得結果を固定する。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BoardBrowsingCompatibilityTest {
    /** Shift_JISのHTMLでカテゴリと板の掲載順、相対URLの解決結果を確認する。 */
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
                    listOf(Board("速報", "https://b.5ch.io/news/"), Board("地域", "https://b.5ch.io/local/")),
                ),
                BbsMenuContent("雑談", emptyList()),
            ),
            BbsMenuDataSourceImpl(client, FakeAppLogger()).fetchBbsMenu(MENU_URL),
        )
    }

    /** subject.txtを取得し、HTML文字参照、掲載順、レス数、DATの取得先を確認する。 */
    @Test
    fun subjectDecodesShiftJisAndKeepsPublishedOrder() = runTest {
        val subject = listOf(
            "1700000002.dat<>質問 (再掲) &amp; 回答 (23)",
            "invalid.dat<>不正な行 (4)",
            "1700000001.dat<>長音・かな &#128512; (1)",
            "",
        ).joinToString("\r\n")
        val client = clientReturning(SUBJECT_URL, subject.shiftJisBody("text/plain"))
        val result = checkNotNull(
            BoardRemoteDataSourceImpl(client, "Slevo-test", FakeAppLogger())
                .fetchSubjectTxt(SUBJECT_URL, etag = null, lastModified = null),
        )
        val threads = ThreadListParser.parseSubjectTxt(checkNotNull(result.body)).map { thread ->
            Triple(thread.title, thread.resCount, keyToDatUrl(BOARD_URL, thread.key))
        }

        assertEquals(
            listOf(
                Triple("質問 (再掲) & 回答", 23, "https://a.5ch.net/demo/dat/1700000002.dat"),
                Triple("長音・かな 😀", 1, "https://a.5ch.net/demo/dat/1700000001.dat"),
            ),
            threads,
        )
    }

    /** 304を空のスレ一覧として扱わず、呼び出し元へ未更新として返すことを確認する。 */
    @Test
    fun subjectNotModifiedReturnsNoBodyAndKeepsValidators() = runTest {
        val etag = "\"board-v1\""
        val modified = "Tue, 14 Nov 2023 22:13:20 GMT"
        val client = clientReturning(
            SUBJECT_URL,
            ByteArray(0).toResponseBody(),
            status = 304,
            headers = Headers.headersOf("ETag", etag, "Last-Modified", modified),
        ) { request ->
            assertEquals(etag, request.header("If-None-Match"))
            assertEquals(modified, request.header("If-Modified-Since"))
        }

        assertEquals(
            SubjectFetchResult(null, etag, modified, 304),
            BoardRemoteDataSourceImpl(client, "Slevo-test", FakeAppLogger())
                .fetchSubjectTxt(SUBJECT_URL, etag, modified),
        )
    }

    /** バイト列としてShift_JISのレスポンスを用意する。 */
    private fun String.shiftJisBody(type: String): ResponseBody =
        toByteArray(charset("Shift_JIS")).toResponseBody("$type; charset=Shift_JIS".toMediaType())

    /** 要求先を照合し、ソケットを開かずに固定レスポンスを返す。 */
    private fun clientReturning(
        url: String,
        body: ResponseBody,
        status: Int = 200,
        headers: Headers = Headers.headersOf(),
        checkRequest: (Request) -> Unit = {},
    ): OkHttpClient = OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        assertEquals(url, request.url.toString())
        checkRequest(request)
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(status)
            .message(if (status == 304) "Not Modified" else "OK")
            .headers(headers)
            .body(body)
            .build()
    }.build()

    /** 互換性テストの入力に固定する取得先。 */
    private companion object {
        const val MENU_URL = "https://menu.example.org/bbsmenu.html"
        const val BOARD_URL = "https://a.5ch.net/demo/"
        const val SUBJECT_URL = "${BOARD_URL}subject.txt"
    }
}
