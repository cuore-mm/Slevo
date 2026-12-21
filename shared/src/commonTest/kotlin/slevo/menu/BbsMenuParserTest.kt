package slevo.menu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 板メニューのHTML・JSON解析結果が旧Androidの取得結果と一致することを確認する。 */
class BbsMenuParserTest {
    /** HTMLの掲載順、空カテゴリ、相対URLの解決結果を維持する。 */
    @Test
    fun htmlPreservesOrderAndResolvesRelativeUrls() {
        val html = """
            <head><base href="https://menu.example.org/"></head>
            <font>
            <a href="https://example.org/">案内</a>
            <b>雑談</b><br>
            <a href="https://a.5ch.net/demo/">質問 &amp; 雑談</a><br>
            <a href="/other/">別の板</a>
            <b>空のカテゴリ</b>
            <b>ニュース</b><a href="https://b.5ch.io/news/">速報</a>
            </font>
        """.trimIndent()

        assertEquals(
            listOf(
                MenuCategory(
                    name = "雑談",
                    boards = listOf(
                        MenuBoard("質問 & 雑談", "https://a.5ch.net/demo/"),
                        MenuBoard("別の板", "https://menu.example.org/other/"),
                    ),
                ),
                MenuCategory("空のカテゴリ", emptyList()),
                MenuCategory("ニュース", listOf(MenuBoard("速報", "https://b.5ch.io/news/"))),
            ),
            parseBbsMenu(html),
        )
    }

    /** JSONでもカテゴリ、板名、URLと掲載順を維持する。 */
    @Test
    fun jsonPreservesOrderAndBoardUrls() {
        val json = """
            {"menu_list":[
                {"category_name":"ニュース","category_content":[
                    {"board_name":"速報","url":"https://b.5ch.io/news/"},
                    {"board_name":"地域","url":"https://b.5ch.io/local/"}
                ]},
                {"category_name":"雑談","category_content":[]}
            ]}
        """.trimIndent()

        assertEquals(
            listOf(
                MenuCategory(
                    name = "ニュース",
                    boards = listOf(
                        MenuBoard("速報", "https://b.5ch.io/news/"),
                        MenuBoard("地域", "https://b.5ch.io/local/"),
                    ),
                ),
                MenuCategory("雑談", emptyList()),
            ),
            parseBbsMenu(json),
        )
    }

    /** 空のHTMLでは null、空のJSONでは空一覧、解析不能なJSONでは null を返す。 */
    @Test
    fun emptyOrInvalidMenuMatchesAndroidBehavior() {
        assertNull(parseBbsMenu("<html><body></body></html>"))
        assertEquals(emptyList(), parseBbsMenu("""{"menu_list":[]}"""))
        assertNull(parseBbsMenu("{invalid"))
    }
}
