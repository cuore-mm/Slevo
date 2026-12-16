package slevo

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess

/** スレ一覧の条件付き取得に使うサーバーの更新情報。 */
internal data class SubjectValidators(val etag: String? = null, val lastModified: String? = null)

/** 304では一覧を置き換えず、取得した更新情報だけを返す。 */
internal sealed interface SubjectResponse {
    val validators: SubjectValidators

    /** 200で取得したスレ一覧。空の一覧も有効な応答。 */
    data class Loaded(val subjects: List<Subject>, override val validators: SubjectValidators) : SubjectResponse

    /** サーバー側で変化がなかったことを示す。 */
    data class NotModified(override val validators: SubjectValidators) : SubjectResponse
}

/** 呼び出し元が所有するHTTPクライアントとOSのShift_JIS変換を使う。 */
internal class BoardCatalog(
    private val client: HttpClient,
    private val decodeShiftJis: (ByteArray) -> String,
) {
    /** メニューの宣言エンコーディングを使い、HTMLとJSONを同じ形式に揃える。 */
    suspend fun menu(url: String): List<MenuCategory> {
        val response = client.get(url)
        check(response.status.isSuccess()) { "HTTP ${response.status.value}" }
        val charset = response.contentType()?.parameter("charset")
        val text = if (charset.equals("Shift_JIS", ignoreCase = true)) {
            decodeShiftJis(response.bodyAsBytes())
        } else {
            response.bodyAsText()
        }
        return parseBoardMenu(text).orEmpty()
    }

    /** 200はShift_JISとして解析し、304はキャッシュを変更しないよう呼び出し元に伝える。 */
    suspend fun subjects(url: String, cached: SubjectValidators = SubjectValidators()): SubjectResponse {
        val response = client.get(url) {
            header(HttpHeaders.CacheControl, "no-cache")
            cached.etag?.let { header(HttpHeaders.IfNoneMatch, it) }
            cached.lastModified?.let { header(HttpHeaders.IfModifiedSince, it) }
        }
        val validators = SubjectValidators(
            response.headers[HttpHeaders.ETag],
            response.headers[HttpHeaders.LastModified],
        )
        return when (response.status) {
            HttpStatusCode.OK -> {
                val bytes = response.bodyAsBytes()
                val text = if (bytes.isEmpty()) "" else decodeShiftJis(bytes)
                SubjectResponse.Loaded(parseSubjects(text), validators)
            }
            HttpStatusCode.NotModified -> SubjectResponse.NotModified(validators)
            else -> error("HTTP ${response.status.value}")
        }
    }
}
