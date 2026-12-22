package com.websarva.wings.android.slevo.ui.bbslist.board

import com.websarva.wings.android.slevo.data.datasource.local.entity.bbs.BoardEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import slevo.board.BoardListItem

/** 既存Roomの板を、共有板一覧の表示項目へ変換する処理を確認する。 */
class BoardListAdapterTest {
    /** 板IDを文字列キーにし、板名とURLを保持する。 */
    @Test
    fun convertsBoardEntity() {
        val source = BoardEntity(
            boardId = 15,
            serviceId = 1,
            url = "https://example.org/news/",
            name = "ニュース速報+",
        )

        assertEquals(
            BoardListItem(
                key = "15",
                name = "ニュース速報+",
                url = "https://example.org/news/",
            ),
            source.toBoardListItem(),
        )
    }
}
