package slevo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import slevo.BoardBrowsingFixture as Fixture

/** HTMLメニューからDATの取得先までの対応を検証する。 */
class BoardMenuTest {
    /** Android側の互換性テストと同じ合成メニューを解析する。 */
    @Test
    fun htmlAndJsonMatchAndroidBaseline() {
        assertEquals(Fixture.htmlCategories, parseBoardMenu(Fixture.html)?.boardNamesAndUrls())
        assertEquals(Fixture.jsonCategories, parseBoardMenu(Fixture.json)?.boardNamesAndUrls())
    }

    /** Android側と同じ掲載順、タイトル、レス数、DAT URLを得る。 */
    @Test
    fun subjectsMatchAndroidBaseline() {
        assertEquals(Fixture.threads, parseSubjects(Fixture.subject).map { thread ->
            Triple(thread.title, thread.count, thread.datUrl(Fixture.BOARD_URL))
        })
    }

    /** Androidと同じ形式でカテゴリ名と板名・URLを比較する。 */
    private fun List<MenuCategory>.boardNamesAndUrls() =
        map { category -> category.name to category.boards.map { it.name to it.url } }

    @Test
    fun extractsOnlyNamedHiddenFieldsOfConfirmation() {
        val html = """<title>書き込み確認</title><form><input type=hidden name=key value="a&amp;b">
            <input type=hidden><input name=submit><input type=hidden name=key value=2></form>"""
        assertEquals(listOf("key" to "a&b", "key" to "2"), parseConfirmation(html).fields)
        assertFailsWith<IllegalArgumentException> { parseConfirmation(html.replace("書き込み確認", "ＥＲＲＯＲ")) }
    }
}
