package slevo.board

import slevo.menu.MenuBoard

/** 板一覧で表示する板。`key` は遷移に使うプラットフォーム固有の識別子。 */
data class BoardListItem(
    val key: String,
    val name: String,
    val url: String,
)

/** 板一覧画面が表示データを取得するための契約。対象のカテゴリやサービスは実装側が決める。 */
fun interface BoardListRepository {
    /** 板一覧を取得する。取得失敗時は例外を投げる。 */
    suspend fun loadBoards(): List<BoardListItem>
}

/** 板メニューの板を、画面用の板項目へ掲載順のまま変換する。 */
fun List<MenuBoard>.toBoardListItems(): List<BoardListItem> =
    map { board -> BoardListItem(key = board.url, name = board.name, url = board.url) }
