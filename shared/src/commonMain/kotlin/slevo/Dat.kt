package slevo

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.HttpStatusCode

/** DATの行番号と一覧表示に使う投稿情報。 */
internal data class Reply(val number: Int, val name: String, val dateAndId: String, val body: String)

/** DATの先頭行にあるタイトルと投稿順のレス。 */
internal data class DatThread(val title: String, val replies: List<Reply>)

/** 全文取得に成功した場合だけ、文字コード変換前のバイト列を返す。 */
internal suspend fun HttpClient.fetchDat(url: String): ByteArray {
    val response = get(url)
    check(response.status == HttpStatusCode.OK) { "HTTP ${response.status.value}" }
    return response.bodyAsBytes()
}

/** 欠損行は読み飛ばし、参照番号には元の行番号を使う。 */
internal fun parseDat(text: String): DatThread {
    var title = ""
    val replies = text.lineSequence().mapIndexedNotNull { index, line ->
        val fields = line.split("<>", limit = 5)
        // 末尾の空行と不完全なレコードを除く。
        if (fields.size < 5) return@mapIndexedNotNull null
        if (index == 0) title = fields[4].plainText()
        Reply(index + 1, fields[0].plainText(), fields[2].plainText(), fields[3].plainText())
    }.toList()
    require(replies.isNotEmpty()) { "DAT形式のレスがありません" }
    return DatThread(title, replies)
}

private val lineBreak = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
private val tag = Regex("<[^>]*>")

/** 検証画面用に改行と基本的な文字参照をテキストに戻す。 */
private fun String.plainText() = replace(lineBreak, "\n").replace(tag, "")
    .replace("&gt;", ">").replace("&lt;", "<").replace("&quot;", "\"").replace("&amp;", "&").trim()
