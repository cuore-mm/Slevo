package slevo.composeapp.category

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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

/**
 * カテゴリ一覧の読み込みと状態遷移を管理する共通コントローラー。
 *
 * 画面の寿命とコルーチンスコープはプラットフォーム側が所有し、このコントローラーは表示状態だけを保持する。
 */
class CategoryListController(
    private val scope: CoroutineScope,
    title: String = "",
) {
    private val _state = MutableStateFlow(CategoryListUiState(title = title))

    /** 画面が描画するカテゴリ一覧の状態。 */
    val state: StateFlow<CategoryListUiState> = _state.asStateFlow()

    /** 読み込み中は重複して要求せず、Repositoryからカテゴリ一覧を取得して状態へ反映する。 */
    fun load(repository: CategoryListRepository) {
        if (_state.value.isLoading) return
        onLoadStarted()
        scope.launch {
            try {
                onCategoriesLoaded(repository.loadCategories())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                onLoadFailed(failure.message ?: "取得に失敗しました")
            }
        }
    }

    /** プラットフォームのFlow購読で読み込み開始を通知し、読み込み中状態へ切り替える。 */
    fun onLoadStarted() {
        _state.update { it.copy(isLoading = true, errorMessage = null) }
    }

    /** 取得済みのカテゴリ一覧を画面状態へ反映し、読み込み中とエラーを解除する。 */
    fun onCategoriesLoaded(categories: List<CategoryListItem>) {
        _state.update {
            it.copy(
                categories = categories,
                isLoading = false,
                errorMessage = null,
            )
        }
    }

    /** 取得失敗時のメッセージを画面状態へ反映し、読み込み中を終了する。 */
    fun onLoadFailed(message: String) {
        _state.update {
            it.copy(
                isLoading = false,
                errorMessage = message,
            )
        }
    }
}
