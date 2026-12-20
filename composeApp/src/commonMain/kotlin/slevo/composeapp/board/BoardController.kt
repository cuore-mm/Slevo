package slevo.composeapp.board

import com.websarva.wings.android.slevo.ui.board.state.ThreadSortKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import slevo.thread.ThreadListItem
import slevo.thread.ThreadListRepository
import slevo.thread.transformThreadList

/** 板画面の表示状態。検索・並べ替えの条件と画面内ダイアログの開閉を含む。 */
data class BoardUiState(
    val title: String = "",
    val threads: List<ThreadListItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val sortKey: ThreadSortKey = ThreadSortKey.DEFAULT,
    val isSortAscending: Boolean = false,
    val showSortSheet: Boolean = false,
)

/** 板画面からコントローラーへ送る操作。 */
sealed interface BoardEvent {
    /** 取得に失敗した一覧を再取得する。 */
    data object Retry : BoardEvent

    /** 表示中の一覧を更新する。 */
    data object Refresh : BoardEvent

    /** 検索バーを開く。 */
    data object OpenSearch : BoardEvent

    /** 検索バーを閉じ、検索語を消す。 */
    data object CloseSearch : BoardEvent

    /** 検索語を変更して一覧を絞り込む。 */
    data class SearchQueryChanged(val query: String) : BoardEvent

    /** 並べ替えボトムシートを開く。 */
    data object OpenSortSheet : BoardEvent

    /** 並べ替えボトムシートを閉じる。 */
    data object CloseSortSheet : BoardEvent

    /** 並べ替え基準を選ぶ。 */
    data class SortKeySelected(val sortKey: ThreadSortKey) : BoardEvent

    /** 既定以外の並べ替えで昇順・降順を切り替える。 */
    data object ToggleSortOrder : BoardEvent
}

/**
 * 板画面の取得、検索、並べ替えの状態遷移を管理する共通コントローラー。
 *
 * 取得失敗時は表示済みの一覧を保持し、エラー表示と再試行を同じ状態で扱う。
 * 画面の寿命とコルーチンスコープはプラットフォーム側が所有する。
 */
class BoardController(
    private val repository: ThreadListRepository,
    private val scope: CoroutineScope,
    title: String = "",
) {
    private val _state = MutableStateFlow(BoardUiState(title = title))
    val state: StateFlow<BoardUiState> = _state.asStateFlow()
    private var allThreads: List<ThreadListItem> = emptyList()

    init {
        refresh()
    }

    /** 画面からの操作イベントを受け取り、検索・並べ替え・取得状態を更新する。 */
    fun onEvent(event: BoardEvent) {
        when (event) {
            BoardEvent.Retry,
            BoardEvent.Refresh,
            -> refresh()

            BoardEvent.OpenSearch -> _state.update { it.copy(isSearchActive = true) }
            BoardEvent.CloseSearch -> _state.update {
                val updated = it.copy(isSearchActive = false, searchQuery = "")
                updated.copy(threads = applySearchAndSort(allThreads, updated))
            }

            is BoardEvent.SearchQueryChanged -> _state.update {
                it.copy(
                    searchQuery = event.query,
                    threads = applySearchAndSort(allThreads, it.copy(searchQuery = event.query)),
                )
            }

            BoardEvent.OpenSortSheet -> _state.update { it.copy(showSortSheet = true) }
            BoardEvent.CloseSortSheet -> _state.update { it.copy(showSortSheet = false) }
            is BoardEvent.SortKeySelected -> _state.update {
                val updated = it.copy(sortKey = event.sortKey)
                updated.copy(threads = applySearchAndSort(allThreads, updated))
            }

            BoardEvent.ToggleSortOrder -> _state.update {
                if (it.sortKey == ThreadSortKey.DEFAULT) return@update it
                val updated = it.copy(isSortAscending = !it.isSortAscending)
                updated.copy(threads = applySearchAndSort(allThreads, updated))
            }
        }
    }

    /** 読み込み中は重複して要求せず、失敗時は表示済みの一覧を残す。 */
    private fun refresh() {
        if (_state.value.isLoading) return
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        scope.launch {
            try {
                val loaded = repository.loadThreads()
                allThreads = loaded
                _state.update { current ->
                    current.copy(
                        threads = applySearchAndSort(loaded, current),
                        isLoading = false,
                        errorMessage = null,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = failure.message ?: "取得に失敗しました",
                    )
                }
            }
        }
    }

    /** 現在の検索語と並べ替え条件を一覧へ適用する。 */
    private fun applySearchAndSort(
        source: List<ThreadListItem>,
        state: BoardUiState,
    ): List<ThreadListItem> {
        return transformThreadList(
            threads = source,
            searchQuery = state.searchQuery,
            sortKey = state.sortKey,
            ascending = state.isSortAscending,
            title = ThreadListItem::title,
            key = ThreadListItem::key,
            resCount = ThreadListItem::resCount,
            momentum = ThreadListItem::momentum,
        )
    }
}
