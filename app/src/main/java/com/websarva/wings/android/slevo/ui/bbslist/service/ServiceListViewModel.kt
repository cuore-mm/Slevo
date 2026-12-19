package com.websarva.wings.android.slevo.ui.bbslist.service

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.websarva.wings.android.slevo.data.repository.BbsServiceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.websarva.wings.android.slevo.core.log.AppLogger
import slevo.service.ServiceListItem
import javax.inject.Inject

@HiltViewModel
class ServiceListViewModel @Inject constructor(
    private val repository: BbsServiceRepository,
    private val logger: AppLogger
) : ViewModel() {

    companion object {
        private const val TAG = "BbsServiceViewModel"
    }

    private val _uiState = MutableStateFlow(ServiceListUiState())
    val uiState: StateFlow<ServiceListUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadServiceInfo()
    }

    /**
     * サービス一覧と板数を取得し、UI用にマッピング
     */
    fun loadServiceInfo() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            repository.getAllServicesWithCount()
                .map { list ->
                    list.map { swc ->
                        ServiceInfo(
                            serviceId = swc.service.serviceId,
                            domain = swc.service.domain,
                            name = swc.service.displayName ?: swc.service.domain,
                            menuUrl = swc.service.menuUrl,
                            boardCount = swc.boardCount
                        )
                    }
                }
                .onStart {
                    _uiState.update { it.copy(isLoading = true, errorMessage = null) }
                }
                .catch { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "不明なエラー") }
                }
                .collect { infos ->
                    _uiState.update { it.copy(services = infos, isLoading = false, errorMessage = null) }
                }
        }
    }

    /**
     * メニューURLを受け取り、サービス追加または更新
     */
    fun addOrUpdateService(menuUrl: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repository.addOrUpdateService(menuUrl)
            } catch (e: Exception) {
                logger.e(message = "サービス追加/更新に失敗: $menuUrl", throwable = e)
                _uiState.update { it.copy(errorMessage = "サービス追加に失敗しました") }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    /**
     * 選択中サービスをまとめて削除
     */
    fun removeSelectedServices() {
        viewModelScope.launch(Dispatchers.IO) {
            val toRemove = _uiState.value.selected.toList()
            toRemove.forEach { id -> repository.removeService(id) }
            _uiState.update { it.copy(selectMode = false, selected = emptySet()) }
        }
    }

    /**
     * ダイアログ表示／非表示トグル
     */
    fun toggleAddDialog(show: Boolean) {
        _uiState.update { it.copy(showAddDialog = show) }
    }

    fun toggleDeleteDialog(show: Boolean) {
        _uiState.update { it.copy(showDeleteDialog = show) }
    }

    /**
     * 入力URL更新
     */
    fun updateEnteredUrl(url: String) {
        _uiState.update { it.copy(enteredUrl = url) }
    }

    /**
     * 選択モード切替
     */
    fun toggleSelectMode(enabled: Boolean) {
        _uiState.update { state -> state.copy(selectMode = enabled, selected = if (enabled) state.selected else emptySet()) }
    }

    /**
     * サービスID単位で選択／解除
     */
    fun toggleSelect(serviceId: Long) {
        _uiState.update { state ->
            val next = state.selected.toMutableSet().apply { if (!add(serviceId)) remove(serviceId) }
            state.copy(selected = next)
        }
    }
}

/** UIステート */
data class ServiceListUiState(
    val services: List<ServiceInfo> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val selectMode: Boolean = false,
    val selected: Set<Long> = emptySet(),
    val showAddDialog: Boolean = false,
    val enteredUrl: String = "",
    val showDeleteDialog: Boolean = false
)

/** UI用サービス情報 */
data class ServiceInfo(
    val serviceId: Long,
    val domain: String,
    val name: String,
    val menuUrl: String? = null,
    val boardCount: Int
)

/** 既存のサービス表示情報を、共有のサービス一覧画面で使う項目へ変換する。 */
internal fun ServiceInfo.toServiceListItem() = ServiceListItem(
    key = serviceId.toString(),
    name = name,
    boardCount = boardCount,
)
