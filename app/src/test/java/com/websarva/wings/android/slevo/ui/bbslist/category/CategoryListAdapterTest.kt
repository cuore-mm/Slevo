package com.websarva.wings.android.slevo.ui.bbslist.category

import com.websarva.wings.android.slevo.data.datasource.local.dao.bbs.CategoryWithBoardCount
import com.websarva.wings.android.slevo.data.datasource.local.entity.bbs.CategoryEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import slevo.category.CategoryListItem

/** 既存Roomのカテゴリと板数を、共有画面の表示項目へ変換する処理を確認する。 */
class CategoryListAdapterTest {
    @Test
    fun convertsCategoryEntityAndBoardCount() {
        val source = CategoryWithBoardCount(
            category = CategoryEntity(categoryId = 42, serviceId = 7, name = "ニュース"),
            boardCount = 4,
        )

        assertEquals(CategoryListItem(key = "42", name = "ニュース", boardCount = 4), source.toCategoryListItem())
    }
}
