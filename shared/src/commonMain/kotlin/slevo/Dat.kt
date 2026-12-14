package slevo

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.HttpStatusCode

/** DATの行番号と一覧表示に使う投稿情報。 */
internal data class Reply(val number: Int, val name: String, val dateAndId: String, val body: String)

/** DATの先頭行にあるタイトルと投稿順のレス。 */
internal data class DatThread(val title: String, val replies: List<Reply>)

/** 同じURLの次回更新に使う変換前のDATと最終更新日時。 */
internal class DatSnapshot(val url: String, val bytes: ByteArray, val modified: String?)

/** 前回末尾の改行を含めて取得し、境界が変わっていれば一度だけ全文を取り直す。 */
internal suspend fun HttpClient.fetchDat(url: String, previous: DatSnapshot?): DatSnapshot {
    val cached = previous?.takeIf { it.url == url && it.bytes.lastOrNull() == '\n'.code.toByte() }
    val response = get(url) {
        header("Accept-Encoding", "identity")
        cached?.let {
            header("Range", "bytes=${it.bytes.lastIndex}-")
            it.modified?.let { date -> header("If-Modified-Since", date) }
        }
    }
    if (cached != null) {
        when (response.status) {
            HttpStatusCode.NotModified -> return cached
            HttpStatusCode.PartialContent -> {
                val merged = response.merge(cached)
                if (merged != null) return merged
                // 削除や範囲の不一致で差分を接続できない場合は全文を取得する。
                return fetchDat(url, null)
            }
            HttpStatusCode.RequestedRangeNotSatisfiable -> return fetchDat(url, null)
            else -> Unit
        }
    }
    check(response.status == HttpStatusCode.OK) { "HTTP ${response.status.value}" }
    return DatSnapshot(url, response.bodyAsBytes(), response.headers["Last-Modified"])
}

/** 応答が要求位置から末尾まで続く場合に限り、重複する改行を除いて連結する。 */
private suspend fun HttpResponse.merge(cached: DatSnapshot): DatSnapshot? {
    val delta = bodyAsBytes()
    val size = cached.bytes.lastIndex.toLong() + delta.size
    val expected = "bytes ${cached.bytes.lastIndex}-${size - 1}/$size"
    // 範囲の欠落や不正な境界をキャッシュに混ぜない。
    if (headers["Content-Range"] != expected || delta.firstOrNull() != cached.bytes.last()) return null
    // 改行だけが返った場合は既存のバイト列を再利用する。
    val bytes = if (delta.size == 1) cached.bytes else cached.bytes + delta.copyOfRange(1, delta.size)
    return DatSnapshot(cached.url, bytes, headers["Last-Modified"] ?: cached.modified)
}

/** 欠損行は読み飛ばし、参照番号には元の行番号を使う。 */
internal fun parseDat(text: String): DatThread {
    var title = ""
    val replies = text.lineSequence().mapIndexedNotNull { index, line ->
        val fields = line.split("<>", limit = 5)
        // 末尾の空行と不完全なレコードを除く。
        if (fields.size < 5) return@mapIndexedNotNull null
        if (index == 0) title = fields[4].plainText()
        Reply(index + 1, fields[0].plainText(), fields[2].plainText(), fields[3].replace(icon, "").plainText())
    }.toList()
    require(replies.isNotEmpty()) { "DAT形式のレスがありません" }
    return DatThread(title, replies)
}

private val icon = Regex("sssp://\\S+", RegexOption.IGNORE_CASE)
private val lineBreak = Regex("\\s?<br\\s*/?>\\s?", RegexOption.IGNORE_CASE)
private val tag = Regex("<[^>]*>")
private val consecutiveSpaces = Regex(" {2,}")
private val numericReference = Regex("&#([0-9]+);")

/** 検証画面用に改行と基本的な文字参照をテキストに戻す。 */
internal fun String.plainText() = replace(lineBreak, "\n").replace(tag, "")
    .replace(consecutiveSpaces, " ")
    .replace(numericReference) { match ->
        val code = match.groupValues[1].toIntOrNull()
        // Unicode範囲外と単独サロゲートは元の表記を保つ。
        when {
            code == null || code !in 1..0x10FFFF || code in 0xD800..0xDFFF -> match.value
            code <= 0xFFFF -> code.toChar().toString()
            else -> {
                val high = 0xD800 + ((code - 0x10000) shr 10)
                val low = 0xDC00 + (code and 0x3FF)
                "${high.toChar()}${low.toChar()}"
            }
        }
    }
    .replace("&gt;", ">").replace("&lt;", "<").replace("&quot;", "\"").replace("&amp;", "&").trim()
