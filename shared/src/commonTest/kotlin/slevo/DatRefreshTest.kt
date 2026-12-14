package slevo

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** DATの更新後に全文取得と同じバイト列が得られることを検証する。 */
class DatRefreshTest {
    private val url = "https://example.org/board/dat/1.dat"
    private val modified = "Mon, 14 Dec 2026 12:00:00 GMT"
    private val cached = DatSnapshot(url, byteArrayOf(0x82.toByte(), 0xa0.toByte(), 10), modified)

    /** Shift_JISの文字数ではなくバイト位置で要求し、重複改行を取り除く。 */
    @Test
    fun appendsFromOverlappingNewline() = runTest {
        val engine = MockEngine { request ->
            assertEquals("bytes=2-", request.headers["Range"])
            assertEquals(modified, request.headers["If-Modified-Since"])
            assertEquals("identity", request.headers["Accept-Encoding"])
            respond("\nnext\n", HttpStatusCode.PartialContent, headersOf("Content-Range", "bytes 2-7/8"))
        }
        HttpClient(engine).use {
            assertContentEquals(cached.bytes + "next\n".encodeToByteArray(), it.fetchDat(url, cached).bytes)
        }
    }

    /** 未更新とRangeを無視するサーバーの全文応答を区別する。 */
    @Test
    fun reusesOrReplacesWithoutAppendingFullResponse() = runTest {
        val engine = MockEngine { request ->
            if (request.url.toString() == url) {
                respond("", HttpStatusCode.NotModified)
            } else {
                assertNull(request.headers["Range"])
                respond("other\n")
            }
        }
        HttpClient(engine).use {
            assertContentEquals(cached.bytes, it.fetchDat(url, cached).bytes)
            assertEquals("other\n", it.fetchDat("$url?other", cached).bytes.decodeToString())
        }
    }

    /** 境界の破損、範囲のずれ、ファイル短縮では条件ヘッダーを外して再取得する。 */
    @Test
    fun reloadsChangedDatOnce() = runTest {
        for (kind in listOf("boundary", "offset", "shortened")) {
            var count = 0
            val engine = MockEngine { request ->
                if (++count == 1) {
                    when (kind) {
                        "boundary" -> respond("X", HttpStatusCode.PartialContent, headersOf("Content-Range", "bytes 2-2/3"))
                        "offset" -> respond("\n", HttpStatusCode.PartialContent, headersOf("Content-Range", "bytes 1-1/2"))
                        else -> respond("", HttpStatusCode.RequestedRangeNotSatisfiable)
                    }
                } else {
                    assertNull(request.headers["Range"])
                    assertNull(request.headers["If-Modified-Since"])
                    respond("new\n")
                }
            }
            HttpClient(engine).use {
                assertEquals("new\n", it.fetchDat(url, cached).bytes.decodeToString())
                assertEquals(2, count)
            }
        }
    }
}
