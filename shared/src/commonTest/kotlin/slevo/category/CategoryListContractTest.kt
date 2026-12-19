package slevo.category

import slevo.BoardBrowsingFixture as Fixture
import slevo.parseBoardMenu
import kotlin.test.Test
import kotlin.test.assertEquals

/** 既存の板メニュー解析結果からカテゴリ画面用の項目を作る変換を確認する。 */
class CategoryListContractTest {
    @Test
    fun mapsOnlyNonEmptyCategoriesInMenuOrder() {
        val htmlItems = parseBoardMenu(Fixture.html).orEmpty().toCategoryListItems()
        assertEquals(listOf("雑談" to 2, "ニュース" to 1), htmlItems.map { it.name to it.boardCount })
        assertEquals(listOf("0:雑談", "1:ニュース"), htmlItems.map { it.key })

        val jsonItems = parseBoardMenu(Fixture.json).orEmpty().toCategoryListItems()
        assertEquals(listOf("ニュース" to 2), jsonItems.map { it.name to it.boardCount })
    }
}
