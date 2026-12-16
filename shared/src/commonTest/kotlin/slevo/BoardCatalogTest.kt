package slevo

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.Headers
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import slevo.BoardBrowsingFixture as Fixture

/** 共通HTTP処理がレスポンスとキャッシュ用ヘッダーを適切に扱うか検証する。 */
class BoardCatalogTest {
    /** UTF-8のJSONメニューにはShift_JIS変換を適用しない。 */
    @Test
    fun loadsUtf8JsonMenu() = runTest {
        HttpClient(MockEngine {
            assertEquals(Fixture.MENU_URL, it.url.toString())
            respond(Fixture.json)
        }).use { client ->
            val categories = BoardCatalog(client) { error("JSONをShift_JISに変換しない") }.menu(Fixture.MENU_URL)
            assertEquals(Fixture.jsonCategories, categories.map { category ->
                category.name to category.boards.map { it.name to it.url }
            })
        }
    }

    /** 304では文字コード変換を呼ばず、レス一覧を返さない。 */
    @Test
    fun notModifiedRetainsValidatorsWithoutDecoding() = runTest {
        val cached = SubjectValidators(Fixture.ETAG, Fixture.MODIFIED)
        val headers = Headers.build {
            append("ETag", Fixture.ETAG)
            append("Last-Modified", Fixture.MODIFIED)
        }
        HttpClient(MockEngine {
            assertEquals(Fixture.SUBJECT_URL, it.url.toString())
            assertEquals(Fixture.ETAG, it.headers["If-None-Match"])
            assertEquals(Fixture.MODIFIED, it.headers["If-Modified-Since"])
            respond("", HttpStatusCode.NotModified, headers)
        }).use { client ->
            val catalog = BoardCatalog(client) { error("304の本文を読み込まない") }
            assertEquals(SubjectResponse.NotModified(cached), catalog.subjects(Fixture.SUBJECT_URL, cached))
        }
    }
}
