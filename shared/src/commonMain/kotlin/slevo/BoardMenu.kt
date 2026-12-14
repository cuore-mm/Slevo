package slevo

import com.fleeksoft.ksoup.Ksoup

/** カテゴリと板名、subject.txtとDATに共通のベースURL。 */
internal data class Board(val category: String, val name: String, val url: String)

/** スレ一覧の表示情報と取得先。 */
internal data class Subject(val title: String, val count: Int, val datUrl: String)

private val boardUrl = Regex("https://[a-z0-9-]+\\.5ch\\.io/[a-zA-Z0-9_-]+/")
private val subjectLine = Regex("""([0-9]+\.dat)<>(.+?)\s*\(([0-9]+)\)\s*""")

/** 案内リンクを除き、見出し以降の5chの板をメニューの順序で返す。 */
internal fun parseBoards(html: String): List<Board> {
    val document = Ksoup.parse(html)
    val container = document.selectFirst("font") ?: document.body()
    var category = ""
    val boards = buildList {
        for (element in container.children()) {
            when (element.tagName()) {
                "b" -> category = element.text().trim()
                "a" -> {
                    val url = element.attr("href")
                    val name = element.text().trim()
                    if (category.isNotEmpty() && name.isNotEmpty() && boardUrl.matches(url)) {
                        add(Board(category, name, url))
                    }
                }
            }
        }
    }
    require(boards.isNotEmpty()) { "板が見つかりません" }
    return boards.distinctBy { it.url }
}

/** 行末の括弧だけをレス数として扱い、DATファイル名から取得先を組み立てる。 */
internal fun Board.parseSubjects(text: String): List<Subject> {
    val subjects = text.lineSequence().mapNotNull { line ->
        // 不正なファイル名や件数を含む行は一覧から除外する。
        val match = subjectLine.matchEntire(line) ?: return@mapNotNull null
        val (file, title, count) = match.destructured
        Subject(title.plainText(), count.toIntOrNull() ?: return@mapNotNull null, "${url}dat/$file")
    }.distinctBy { it.datUrl }.toList()
    require(subjects.isNotEmpty()) { "スレッドが見つかりません" }
    return subjects
}
