package slevo.composeapp.boardlist

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import slevo.board.BoardListItem
import slevo.board.BoardListRepository

/** 板一覧画面の表示状態。 */
data class BoardListUiState(
    val title: String = "",
    val boards: List<BoardListItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

/** 板一覧画面からコントローラーへ送る操作。 */
sealed interface BoardListEvent {
    /** 取得に失敗した一覧を再取得する。 */
    data object Retry : BoardListEvent
}

/**
 * 板一覧の読み込みと状態遷移を管理する共通コントローラー。
 *
 * 画面の寿命とコルーチンスコープはプラットフォーム側が所有し、このコントローラーは表示状態だけを保持する。
 */
class BoardListController(
    private val repository: BoardListRepository,
    private val scope: CoroutineScope,
    title: String = "",
) {
    private val _state = MutableStateFlow(BoardListUiState(title = title))
    val state: StateFlow<BoardListUiState> = _state.asStateFlow()

    init {
        load()
    }

    /** 画面からの操作イベントを受け取る。 */
    fun onEvent(event: BoardListEvent) {
        when (event) {
            BoardListEvent.Retry -> load()
        }
    }

    /** 読み込み中は重複して要求せず、失敗時は再試行できる状態を残す。 */
    private fun load() {
        if (_state.value.isLoading) return
        _state.value = _state.value.copy(isLoading = true, errorMessage = null)
        scope.launch {
            try {
                val boards = repository.loadBoards()
                _state.value = _state.value.copy(boards = boards, isLoading = false, errorMessage = null)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = failure.message ?: "取得に失敗しました",
                )
            }
        }
    }
}
