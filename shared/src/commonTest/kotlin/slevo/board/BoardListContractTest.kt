package slevo.board

import slevo.menu.MenuBoard
import kotlin.test.Test
import kotlin.test.assertEquals

/** 板メニューの板から板一覧画面用の項目を作る変換を確認する。 */
class BoardListContractTest {
    /** 板メニューの掲載順、板名、URL、キーを維持する。 */
    @Test
    fun mapsBoardsInMenuOrderWithUrls() {
        val boards = listOf(
            MenuBoard("質問 & 雑談", "https://a.5ch.net/demo/"),
            MenuBoard("別の板", "https://example.org/other/"),
        )

        assertEquals(
            listOf(
                BoardListItem(
                    key = "https://a.5ch.net/demo/",
                    name = "質問 & 雑談",
                    url = "https://a.5ch.net/demo/",
                ),
                BoardListItem(
                    key = "https://example.org/other/",
                    name = "別の板",
                    url = "https://example.org/other/",
                ),
            ),
            boards.toBoardListItems(),
        )
    }
}
