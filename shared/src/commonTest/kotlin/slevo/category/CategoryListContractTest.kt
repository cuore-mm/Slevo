package slevo.category

import slevo.menu.MenuBoard
import slevo.menu.MenuCategory
import kotlin.test.Test
import kotlin.test.assertEquals

/** 板メニューからカテゴリ画面用の項目を作る変換を確認する。 */
class CategoryListContractTest {
    /** 空カテゴリを除き、掲載順と板数と画面内キーを維持する。 */
    @Test
    fun mapsOnlyNonEmptyCategoriesInMenuOrder() {
        val menu = listOf(
            MenuCategory("雑談", listOf(MenuBoard("板A", "https://example.test/a/"), MenuBoard("板B", "https://example.test/b/"))),
            MenuCategory("空のカテゴリ", emptyList()),
            MenuCategory("ニュース", listOf(MenuBoard("速報", "https://example.test/news/"))),
        )

        assertEquals(
            listOf(
                CategoryListItem("0:雑談", "雑談", 2),
                CategoryListItem("1:ニュース", "ニュース", 1),
            ),
            menu.toCategoryListItems(),
        )
    }
}
