package slevo.composeapp.category

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import slevo.category.CategoryListItem
import slevo.category.CategoryListRepository

/** カテゴリ一覧画面の表示状態。 */
data class CategoryListUiState(
    val title: String = "",
    val categories: List<CategoryListItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

/** カテゴリ一覧画面からコントローラーへ送る操作。 */
sealed interface CategoryListEvent {
    /** 取得に失敗した一覧を再取得する。 */
    data object Retry : CategoryListEvent
}

/**
 * カテゴリ一覧の読み込みと状態遷移を管理する共通コントローラー。
 *
 * 画面の寿命とコルーチンスコープはプラットフォーム側が所有し、このコントローラーは表示状態だけを保持する。
 */
class CategoryListController(
    private val repository: CategoryListRepository,
    private val scope: CoroutineScope,
    title: String = "",
) {
    private val _state = MutableStateFlow(CategoryListUiState(title = title))
    val state: StateFlow<CategoryListUiState> = _state.asStateFlow()

    init {
        load()
    }

    /** 画面からの操作イベントを受け取る。 */
    fun onEvent(event: CategoryListEvent) {
        when (event) {
            CategoryListEvent.Retry -> load()
        }
    }

    /** 読み込み中は重複して要求せず、失敗時は再試行できる状態を残す。 */
    private fun load() {
        if (_state.value.isLoading) return
        _state.value = _state.value.copy(isLoading = true, errorMessage = null)
        scope.launch {
            try {
                val categories = repository.loadCategories()
                _state.value = _state.value.copy(categories = categories, isLoading = false, errorMessage = null)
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
