package com.websarva.wings.android.slevo.data.datasource.remote.impl

import com.websarva.wings.android.slevo.data.datasource.remote.SubjectFetchResult
import com.websarva.wings.android.slevo.data.model.BbsMenuContent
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
import slevo.BoardBrowsingFixture as Fixture
import slevo.parseBoardMenu
import slevo.parseSubjects

/** 板・スレ一覧の移植時に比較するAndroid版の取得結果を固定する。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BoardBrowsingCompatibilityTest {
    /** Shift_JISのHTMLでカテゴリと板の掲載順、相対URLの解決結果を確認する。 */
    @Test
    fun htmlMenuPreservesOrderAndResolvesBoardUrls() = runTest {
        val client = clientReturning(Fixture.MENU_URL, Fixture.html.shiftJisBody("text/html"))
        val categories = BbsMenuDataSourceImpl(client, FakeAppLogger()).fetchBbsMenu(Fixture.MENU_URL)
        assertEquals(Fixture.htmlCategories, categories?.boardNamesAndUrls())
    }

    /** JSONメニューでもカテゴリ、板名、URLと掲載順を維持することを確認する。 */
    @Test
    fun jsonMenuPreservesOrderAndBoardUrls() = runTest {
        val client = clientReturning(
            Fixture.MENU_URL,
            Fixture.json.toResponseBody("application/json".toMediaType()),
        )
        val categories = BbsMenuDataSourceImpl(client, FakeAppLogger()).fetchBbsMenu(Fixture.MENU_URL)
        assertEquals(Fixture.jsonCategories, categories?.boardNamesAndUrls())
    }

    /** subject.txtを取得し、HTML文字参照、掲載順、レス数、DATの取得先を確認する。 */
    @Test
    fun subjectDecodesShiftJisAndKeepsPublishedOrder() = runTest {
        val client = clientReturning(Fixture.SUBJECT_URL, Fixture.subject.shiftJisBody("text/plain"))
        val result = checkNotNull(
            BoardRemoteDataSourceImpl(client, "Slevo-test", FakeAppLogger())
                .fetchSubjectTxt(Fixture.SUBJECT_URL, etag = null, lastModified = null),
        )
        val threads = ThreadListParser.parseSubjectTxt(checkNotNull(result.body)).map { thread ->
            Triple(thread.title, thread.resCount, keyToDatUrl(Fixture.BOARD_URL, thread.key))
        }

        assertEquals(Fixture.threads, threads)
    }

    /** 304を空のスレ一覧として扱わず、呼び出し元へ未更新として返すことを確認する。 */
    @Test
    fun subjectNotModifiedReturnsNoBodyAndKeepsValidators() = runTest {
        val etag = Fixture.ETAG
        val modified = Fixture.MODIFIED
        val client = clientReturning(
            Fixture.SUBJECT_URL,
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
                .fetchSubjectTxt(Fixture.SUBJECT_URL, etag, modified),
        )
    }

    /** 同じ期待値を、`:app` が参照する共有コードにも適用する。 */
    @Test
    fun sharedParsersMatchAndroidBaseline() {
        assertEquals(Fixture.htmlCategories, parseBoardMenu(Fixture.html)?.map { category ->
            category.name to category.boards.map { it.name to it.url }
        })
        assertEquals(Fixture.jsonCategories, parseBoardMenu(Fixture.json)?.map { category ->
            category.name to category.boards.map { it.name to it.url }
        })
        assertEquals(Fixture.threads, parseSubjects(Fixture.subject).map { thread ->
            Triple(thread.title, thread.count, thread.datUrl(Fixture.BOARD_URL))
        })
    }

    /** Androidの取得結果を比較用のカテゴリ名、板名、URLに写す。 */
    private fun List<BbsMenuContent>.boardNamesAndUrls() =
        map { category -> category.categoryName to category.boards.map { it.name to it.url } }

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
}
