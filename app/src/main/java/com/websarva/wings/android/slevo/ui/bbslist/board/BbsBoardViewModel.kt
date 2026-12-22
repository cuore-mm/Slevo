package com.websarva.wings.android.slevo.ui.bbslist.board

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.websarva.wings.android.slevo.data.datasource.local.entity.bbs.BoardEntity
import com.websarva.wings.android.slevo.data.repository.BbsServiceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import slevo.board.BoardListItem
import slevo.composeapp.boardlist.BoardListController
import slevo.composeapp.boardlist.BoardListUiState
import javax.inject.Inject

/** 板一覧画面のViewModel。既存Roomの板一覧Flowを共通コントローラーへ接続する。 */
@HiltViewModel
class BbsBoardViewModel @Inject constructor(
    private val repository: BbsServiceRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val serviceId: Long = savedStateHandle.get<Long>("serviceId")
        ?: error("serviceId is required")
    private val serviceName: String = savedStateHandle.get<String>("serviceName")
        ?: ""
    private val categoryId: Long = savedStateHandle.get<Long>("categoryId")
        ?: error("categoryId is required")
    private val categoryName: String = savedStateHandle.get<String>("categoryName")
        ?: ""

    private val controller = BoardListController(
        scope = viewModelScope,
        title = if (categoryName.isNotBlank()) {
            "$serviceName > $categoryName"
        } else {
            serviceName
        },
    )

    /** 画面が描画する板一覧の状態。 */
    val state: StateFlow<BoardListUiState> = controller.state

    init {
        loadBoardInfo()
    }

    /** サービスIDとカテゴリIDから板一覧をRoomのFlowで購読し、更新を共通状態へ反映する。 */
    private fun loadBoardInfo() {
        viewModelScope.launch {
            val flow = if (categoryId == 0L) {
                repository.getBoards(serviceId)
            } else {
                repository.getBoardsForCategory(serviceId, categoryId)
            }
            flow
                .onStart { controller.onLoadStarted() }
                .catch { e ->
                    if (e is CancellationException) throw e
                    controller.onLoadFailed(e.localizedMessage ?: "不明なエラー")
                }
                .collect { list ->
                    controller.onBoardsLoaded(list.map { it.toBoardListItem() })
                }
        }
    }
}

/** 既存Roomの板を、共有板一覧の表示項目へ変換する。 */
internal fun BoardEntity.toBoardListItem() = BoardListItem(
    key = boardId.toString(),
    name = name,
    url = url,
)
