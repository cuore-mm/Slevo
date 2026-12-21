package com.websarva.wings.android.slevo.ui.bbslist.category

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.websarva.wings.android.slevo.data.datasource.local.dao.bbs.CategoryWithBoardCount
import com.websarva.wings.android.slevo.data.repository.BbsServiceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import slevo.category.CategoryListItem
import slevo.composeapp.category.CategoryListController
import slevo.composeapp.category.CategoryListUiState
import javax.inject.Inject

/** カテゴリ一覧画面のViewModel。既存RepositoryのFlowを共通コントローラーへ接続する。 */
@HiltViewModel
class BoardCategoryListViewModel @Inject constructor(
    private val repository: BbsServiceRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    /** 板一覧への遷移に使うサービスID。 */
    val serviceId: Long = savedStateHandle.get<Long>("serviceId")
        ?: error("serviceId is required")

    /** 画面ヘッダーに表示するサービス名。 */
    val serviceName: String = savedStateHandle.get<String>("serviceName")
        ?: ""

    private val controller = CategoryListController(
        scope = viewModelScope,
        title = serviceName,
    )

    /** 画面が描画するカテゴリ一覧の状態。 */
    val state: StateFlow<CategoryListUiState> = controller.state

    init {
        loadCategoryInfo()
    }

    /** カテゴリ一覧と各カテゴリの板数をRoomのFlowで購読し、更新を共通状態へ反映する。 */
    private fun loadCategoryInfo() {
        viewModelScope.launch {
            repository.getCategoriesWithCount(serviceId)
                .flowOn(Dispatchers.IO)
                .map { list -> list.map { it.toCategoryListItem() } }
                .flowOn(Dispatchers.Default)
                .distinctUntilChanged()
                .onStart { controller.onLoadStarted() }
                .catch { e ->
                    // 画面破棄によるキャンセルは失敗表示へ変換しない。
                    if (e is CancellationException) throw e
                    controller.onLoadFailed(e.localizedMessage ?: "不明なエラー")
                }
                .collect { categories ->
                    controller.onCategoriesLoaded(categories)
                }
        }
    }
}

/** Roomのカテゴリと板数を、画面用のカテゴリ項目へ変換する。 */
internal fun CategoryWithBoardCount.toCategoryListItem() = CategoryListItem(
    key = category.categoryId.toString(),
    name = category.name,
    boardCount = boardCount,
)
