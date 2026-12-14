package slevo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** HTMLメニューからDATの取得先までの対応を検証する。 */
class BoardMenuTest {
    @Test
    fun skipsExternalLinksAndRetainsCategoryOrder() {
        val boards = parseBoards(
            """<font><a href="https://a.5ch.io/help/">案内</a><B>雑談</B><br>
                <A HREF=https://a.5ch.io/demo/>板&amp;板</A>
                <a href="https://a.5ch.io.example.org/demo/">外部</a>
                <b>ニュース</b><a href="https://b.5ch.io/b/">速報</a></font>"""
        )
        assertEquals(listOf("雑談", "ニュース"), boards.map { it.category })
        assertEquals("板&板", boards.first().name)
        val list = boards.first().parseSubjects(
            "12.dat<>題名 (1) &amp; 続き (23)\r\n../13.dat<>不正 (1)\n12.dat<>重複 (2)"
        )
        assertEquals(Subject("題名 (1) & 続き", 23, "https://a.5ch.io/demo/dat/12.dat"), list.single())
    }

    @Test
    fun extractsOnlyNamedHiddenFieldsOfConfirmation() {
        val html = """<title>書き込み確認</title><form><input type=hidden name=key value="a&amp;b">
            <input type=hidden><input name=submit><input type=hidden name=key value=2></form>"""
        assertEquals(listOf("key" to "a&b", "key" to "2"), parseConfirmation(html).fields)
        assertFailsWith<IllegalArgumentException> { parseConfirmation(html.replace("書き込み確認", "ＥＲＲＯＲ")) }
    }
}
