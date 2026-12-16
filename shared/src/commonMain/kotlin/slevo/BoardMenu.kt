package slevo

import com.fleeksoft.ksoup.Ksoup
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** メニューに掲載された板名とURL。 */
@Serializable
data class MenuBoard(@SerialName("board_name") val name: String, val url: String)

/** 空のカテゴリも含め、メニューの掲載順で板を保持する。 */
@Serializable
data class MenuCategory(
    @SerialName("category_name") val name: String,
    @SerialName("category_content") val boards: List<MenuBoard>,
)

/** JSON形式の板メニューの最上位オブジェクト。 */
@Serializable
private data class MenuResponse(@SerialName("menu_list") val categories: List<MenuCategory>)

/** スレ一覧の表示情報。スレッドキーはURLの生成に使う。 */
data class Subject(val key: String, val title: String, val count: Int) {
    fun datUrl(boardUrl: String): String = "${boardUrl}dat/$key.dat"
}

private val menuJson = Json { ignoreUnknownKeys = true }
private val subjectLine = Regex("""([0-9]+)\.dat<>(.+?)\s+\(([0-9]+)\)""")
private val titleWhitespace = Regex("[ \\t\\r\\n]+")

/** Android版と同じく、先頭文字でHTMLとJSONのメニューを判定する。 */
fun parseBoardMenu(text: String): List<MenuCategory>? {
    // HTML以外はJSONとして読み取る。
    if (!text.trimStart().startsWith("<")) {
        return menuJson.decodeFromString<MenuResponse?>(text)?.categories
    }
    val document = Ksoup.parse(text)
    val container = document.selectFirst("font") ?: document.body()
    var current: MutableList<MenuBoard>? = null
    val categories = buildList {
        for (element in container.children()) {
            when (element.tagName()) {
                "b" -> {
                    val name = element.text().trim()
                    current = null
                    // 空の見出しは前のカテゴリを閉じるが、新しいカテゴリにはしない。
                    if (name.isNotEmpty()) {
                        val boards = mutableListOf<MenuBoard>()
                        add(MenuCategory(name, boards))
                        current = boards
                    }
                }
                "a" -> current?.add(
                    MenuBoard(
                        element.text().trim(),
                        element.absUrl("href").ifEmpty { element.attr("href") },
                    )
                )
            }
        }
    }
    return categories.ifEmpty { null }
}

/** 行末の括弧をレス数として読み、重複するキーも掲載順に保持する。 */
fun parseSubjects(text: String, decodeTitle: (String) -> String = ::decodeSubjectTitle): List<Subject> =
    text.splitToSequence('\n').mapNotNull { line ->
        // Android版と同じく、所定の形式に合わない行だけを除外する。
        val match = subjectLine.matchEntire(line.trim()) ?: return@mapNotNull null
        val (key, title, count) = match.destructured
        Subject(key, decodeTitle(title), count.toIntOrNull() ?: 0)
    }.toList()

/** HTML文字参照をデコードし、続けて記載された空白をまとめる。 */
private fun decodeSubjectTitle(html: String): String =
    Ksoup.parseBodyFragment(html).body().wholeText().replace(titleWhitespace, " ").trim()
