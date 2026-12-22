package slevo.composeapp.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import slevo.service.ServiceListItem

/** サービス一覧画面の表示状態。 */
data class ServiceListUiState(
    val services: List<ServiceListItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val selectMode: Boolean = false,
    val selected: Set<String> = emptySet(),
    val showAddDialog: Boolean = false,
    val enteredUrl: String = "",
    val showDeleteDialog: Boolean = false,
)

/**
 * サービス一覧の表示状態と画面内の操作状態を管理する共通コントローラー。
 *
 * サービスの取得・追加・削除は呼び出し元が担当し、このコントローラーは読み込み状態と
 * ダイアログ・URL入力・選択モードの状態遷移だけを扱う。
 */
class ServiceListController(
    initialState: ServiceListUiState = ServiceListUiState(),
) {
    private val _state = MutableStateFlow(initialState)

    /** 画面が描画するサービス一覧の状態。 */
    val state: StateFlow<ServiceListUiState> = _state.asStateFlow()

    /** 取得開始を読み込み中状態へ反映し、以前のエラーを消す。 */
    fun onLoadStarted() {
        _state.update { it.copy(isLoading = true, errorMessage = null) }
    }

    /** 取得済みのサービス一覧を反映し、読み込み中とエラーを解除する。 */
    fun onServicesLoaded(services: List<ServiceListItem>) {
        _state.update {
            it.copy(
                services = services,
                isLoading = false,
                errorMessage = null,
            )
        }
    }

    /** 取得失敗のメッセージを保持し、読み込み中を終了する。 */
    fun onLoadFailed(message: String) {
        _state.update {
            it.copy(
                isLoading = false,
                errorMessage = message,
            )
        }
    }

    /** 追加・更新の完了後に読み込み中だけを解除する。 */
    fun onLoadFinished() {
        _state.update { it.copy(isLoading = false) }
    }

    /** 追加ダイアログの表示状態を切り替える。 */
    fun toggleAddDialog(show: Boolean) {
        _state.update { it.copy(showAddDialog = show) }
    }

    /** 削除ダイアログの表示状態を切り替える。 */
    fun toggleDeleteDialog(show: Boolean) {
        _state.update { it.copy(showDeleteDialog = show) }
    }

    /** 追加ダイアログのURL入力欄を更新する。 */
    fun updateEnteredUrl(url: String) {
        _state.update { it.copy(enteredUrl = url) }
    }

    /** 選択モードを切り替え、終了時は選択項目を空にする。 */
    fun toggleSelectMode(enabled: Boolean) {
        _state.update { state ->
            state.copy(
                selectMode = enabled,
                selected = if (enabled) state.selected else emptySet(),
            )
        }
    }

    /** サービス1件の選択状態を反転する。 */
    fun toggleSelect(serviceKey: String) {
        _state.update { state ->
            val next = state.selected.toMutableSet().apply {
                if (!add(serviceKey)) remove(serviceKey)
            }
            state.copy(selected = next)
        }
    }

    /** 追加確定後にダイアログを閉じ、入力欄を空にする。 */
    fun onAddConfirmed() {
        _state.update {
            it.copy(
                showAddDialog = false,
                enteredUrl = "",
            )
        }
    }

    /** 削除確定後にダイアログを閉じ、選択モードと選択項目を解除する。 */
    fun onDeleteConfirmed() {
        _state.update {
            it.copy(
                showDeleteDialog = false,
                selectMode = false,
                selected = emptySet(),
            )
        }
    }
}
