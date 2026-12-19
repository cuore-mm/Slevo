package com.websarva.wings.android.slevo.ui.bbslist.category

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.websarva.wings.android.slevo.data.datasource.local.dao.bbs.CategoryWithBoardCount
import com.websarva.wings.android.slevo.data.repository.BbsServiceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import slevo.category.CategoryListItem
import slevo.category.CategoryListRepository
import slevo.composeapp.category.CategoryListController
import slevo.composeapp.category.CategoryListEvent
import slevo.composeapp.category.CategoryListUiState
import javax.inject.Inject

/** カテゴリ一覧画面のViewModel。既存Repositoryを共通コントローラーへアダプタで接続する。 */
@HiltViewModel
class BoardCategoryListViewModel @Inject constructor(
    repository: BbsServiceRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    /** 遷移先の板一覧が使うサービスID。 */
    val serviceId: Long = savedStateHandle.get<Long>("serviceId")
        ?: error("serviceId is required")

    /** 画面ヘッダーに表示するサービス名。 */
    val serviceName: String = savedStateHandle.get<String>("serviceName")
        ?: ""

    private val categoryController = CategoryListController(
        repository = object : CategoryListRepository {
            override suspend fun loadCategories(): List<CategoryListItem> =
                withContext(Dispatchers.IO) {
                    repository.getCategoriesWithCount(serviceId).first().map { it.toCategoryListItem() }
                }
        },
        scope = viewModelScope,
        title = serviceName,
    )

    /** 画面が描画するカテゴリ一覧の状態。 */
    val state: StateFlow<CategoryListUiState> = categoryController.state

    /** カテゴリ一覧の操作イベントを共通コントローラーへ渡す。 */
    fun onEvent(event: CategoryListEvent) = categoryController.onEvent(event)
}

/** 既存Roomのカテゴリと板数を、画面用のカテゴリ項目へ変換する。 */
internal fun CategoryWithBoardCount.toCategoryListItem() = CategoryListItem(
    key = category.categoryId.toString(),
    name = category.name,
    boardCount = boardCount,
)
