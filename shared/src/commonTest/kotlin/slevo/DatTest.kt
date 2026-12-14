package slevo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** レス一覧での表示と不正な応答の扱いを検証する。 */
class DatTest {
    @Test
    fun handlesBoardFormatting() {
        val thread = parseDat("名 </b> (匿名)<b><><>日<>sssp://example.org/a.gif <br> &#128555;<>題  [1]")
        assertEquals("題 [1]", thread.title)
        assertEquals("名 (匿名)", thread.replies.single().name)
        assertEquals("😫", thread.replies.single().body)
    }

    @Test
    fun keepsReferenceNumbersAcrossMissingRows() {
        val thread = parseDat("名<><>日<>本文<>A&amp;B\r\n欠損\n名<><>日<><a>&gt;&gt;1</a><BR />続き<>\n")
        assertEquals("A&B", thread.title)
        assertEquals(listOf(1, 3), thread.replies.map { it.number })
        assertEquals(">>1\n続き", thread.replies.last().body)
    }

    @Test
    fun rejectsHtmlErrorPage() {
        assertFailsWith<IllegalArgumentException> { parseDat("<html>error</html>") }
    }
}
