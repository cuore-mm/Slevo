package slevo.menu

import com.fleeksoft.ksoup.Ksoup
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 板メニューに掲載された板の名前とURLを表す。 */
@Serializable
data class MenuBoard(
    @SerialName("board_name") val name: String,
    val url: String,
)

/** 板メニューのカテゴリと、そのカテゴリに属する板の一覧を表す。 */
@Serializable
data class MenuCategory(
    @SerialName("category_name") val name: String,
    @SerialName("category_content") val boards: List<MenuBoard>,
)

/** JSON形式の板メニューのルート要素を表す。 */
@Serializable
private data class MenuResponse(
    @SerialName("menu_list") val categories: List<MenuCategory>,
)

private val menuJson = Json { ignoreUnknownKeys = true }

/**
 * 板メニューのHTMLまたはJSONを解析し、カテゴリと板を掲載順で返す。
 * 先頭が `<` の場合はHTML、それ以外はJSONとして読む。空の一覧や解析できない入力では null を返す。
 */
fun parseBbsMenu(text: String): List<MenuCategory>? =
    if (text.trimStart().startsWith("<")) {
        parseMenuHtml(text)
    } else {
        parseMenuJson(text)
    }

/** JSON形式の板メニューを解析し、失敗時は null を返す。 */
private fun parseMenuJson(json: String): List<MenuCategory>? =
    runCatching { menuJson.decodeFromString<MenuResponse>(json).categories }.getOrNull()

/** HTML形式の板メニューを解析し、失敗時は null を返す。 */
private fun parseMenuHtml(html: String): List<MenuCategory>? {
    return try {
        val document = Ksoup.parse(html)
        val container = document.selectFirst("font") ?: document.body()
        val elements = container.children()
        val categories = mutableListOf<MenuCategory>()

        // --- HTML traversal ---
        // カテゴリ見出しの次の見出しまでに並ぶリンクを、そのカテゴリの板としてまとめる。
        var index = 0
        while (index < elements.size) {
            val element = elements[index]
            if (element.tagName().equals("b", ignoreCase = true)) {
                val categoryName = element.text().trim()
                if (categoryName.isNotEmpty()) {
                    val boards = mutableListOf<MenuBoard>()
                    var boardIndex = index + 1
                    while (boardIndex < elements.size) {
                        val sibling = elements[boardIndex]
                        if (sibling.tagName().equals("b", ignoreCase = true)) break
                        if (sibling.tagName().equals("a", ignoreCase = true)) {
                            val href = sibling.absUrl("href").ifEmpty { sibling.attr("href") }
                            boards += MenuBoard(sibling.text().trim(), href)
                        }
                        boardIndex++
                    }
                    categories += MenuCategory(categoryName, boards)
                    index = boardIndex - 1
                }
            }
            index++
        }

        categories.ifEmpty { null }
    } catch (_: Exception) {
        null
    }
}
