package slevo.board

import slevo.BoardBrowsingFixture as Fixture
import slevo.parseBoardMenu
import kotlin.test.Test
import kotlin.test.assertEquals

/** 板メニューのカテゴリから板一覧画面用の項目を作る変換を確認する。 */
class BoardListContractTest {
    @Test
    fun mapsBoardsInMenuOrderWithUrls() {
        val category = parseBoardMenu(Fixture.html).orEmpty().first { it.name == "雑談" }
        assertEquals(
            listOf(
                BoardListItem("https://a.5ch.net/demo/", "質問 & 雑談", "https://a.5ch.net/demo/"),
                BoardListItem("https://menu.example.org/other/", "別の板", "https://menu.example.org/other/"),
            ),
            category.boards.toBoardListItems(),
        )
    }
}
