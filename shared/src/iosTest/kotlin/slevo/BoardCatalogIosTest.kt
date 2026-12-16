package slevo

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.test.runTest
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import slevo.BoardBrowsingFixture as Fixture

/** iOSのShift_JIS変換を通したスレ一覧をAndroidの基準と比較する。 */
class BoardCatalogIosTest {
    /** Shift_JISのHTTP応答からタイトル・レス数・DAT URLを取得する。 */
    @Test
    fun decodesSubjectResponseLikeAndroid() = runTest {
        // Fixture.subjectをShift_JISでエンコードした固定バイト列。
        val bytes = Base64.decode(
            "MTcwMDAwMDAwMi5kYXQ8Po6/luIgKI3EjGYpICZhbXA7IInxk5ogKDIzKQ0KaW52YWxpZC5kYXQ8PpVzkLOCyI1z" +
                "ICg0KQ0KMTcwMDAwMDAwMS5kYXQ8PpK3ibmBRYKpgsggJiMxMjg1MTI7ICgxKQ0K",
        )
        assertEquals(Fixture.subject, bytes.decodeDat())
        HttpClient(MockEngine { respond(bytes) }).use { client ->
            val result = BoardCatalog(client, ByteArray::decodeDat).subjects(Fixture.SUBJECT_URL)
            assertIs<SubjectResponse.Loaded>(result)
            assertEquals(Fixture.threads, result.subjects.map {
                Triple(it.title, it.count, it.datUrl(Fixture.BOARD_URL))
            })
        }
    }
}
