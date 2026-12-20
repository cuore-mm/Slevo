package com.websarva.wings.android.slevo.ui.bbslist.board

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.websarva.wings.android.slevo.data.datasource.local.entity.bbs.BoardEntity
import com.websarva.wings.android.slevo.data.repository.BbsServiceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import slevo.board.BoardListItem
import slevo.board.BoardListRepository
import slevo.composeapp.boardlist.BoardListController
import slevo.composeapp.boardlist.BoardListEvent
import slevo.composeapp.boardlist.BoardListUiState
import javax.inject.Inject

/** 板一覧画面のViewModel。既存Roomの板一覧を共通コントローラーへアダプタで接続する。 */
@HiltViewModel
class BbsBoardViewModel @Inject constructor(
    repository: BbsServiceRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val serviceId: Long = savedStateHandle.get<Long>("serviceId")
        ?: error("serviceId is required")
    private val serviceName: String = savedStateHandle.get<String>("serviceName")
        ?: ""
    private val categoryId: Long = savedStateHandle.get<Long>("categoryId")
        ?: error("categoryId is required")
    private val categoryName: String = savedStateHandle.get<String>("categoryName")
        ?: ""

    private val title = if (categoryName.isNotBlank()) "$serviceName > $categoryName" else serviceName

    private val boardController = BoardListController(
        repository = object : BoardListRepository {
            override suspend fun loadBoards(): List<BoardListItem> =
                withContext(Dispatchers.IO) {
                    val flow = if (categoryId == 0L) {
                        repository.getBoards(serviceId)
                    } else {
                        repository.getBoardsForCategory(serviceId, categoryId)
                    }
                    flow.first().map { it.toBoardListItem() }
                }
        },
        scope = viewModelScope,
        title = title,
    )

    /** 画面が描画する板一覧の状態。 */
    val state: StateFlow<BoardListUiState> = boardController.state

    /** 板一覧の操作イベントを共通コントローラーへ渡す。 */
    fun onEvent(event: BoardListEvent) = boardController.onEvent(event)
}

/** 既存Roomの板を、共有の板一覧画面で使う項目へ変換する。 */
internal fun BoardEntity.toBoardListItem() = BoardListItem(
    key = boardId.toString(),
    name = name,
    url = url,
)
