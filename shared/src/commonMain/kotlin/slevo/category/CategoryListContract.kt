package slevo.category

import slevo.menu.MenuCategory

/** カテゴリ一覧で表示するカテゴリと板数。`key` は画面遷移に使うプラットフォーム固有の識別子。 */
data class CategoryListItem(
    val key: String,
    val name: String,
    val boardCount: Int,
)

/** カテゴリ一覧画面が表示データを取得するための契約。取得先のサービスは実装側が決める。 */
fun interface CategoryListRepository {
    /** カテゴリと板数の一覧を取得する。取得失敗時は例外を投げる。 */
    suspend fun loadCategories(): List<CategoryListItem>
}

/**
 * 板メニューの空でないカテゴリを、画面用のカテゴリ項目へ変換する。
 *
 * 並び順は板メニューの掲載順を保つ。`key` は変換後の位置とカテゴリ名から作り、画面内の識別に使う。
 */
fun List<MenuCategory>.toCategoryListItems(): List<CategoryListItem> =
    filter { it.boards.isNotEmpty() }.mapIndexed { index, category ->
        CategoryListItem(
            key = "$index:${category.name}",
            name = category.name,
            boardCount = category.boards.size,
        )
    }
