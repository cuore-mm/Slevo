package com.websarva.wings.android.slevo.ui.bbslist.service

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.websarva.wings.android.slevo.core.log.AppLogger
import com.websarva.wings.android.slevo.data.datasource.local.dao.bbs.ServiceWithBoardCount
import com.websarva.wings.android.slevo.data.repository.BbsServiceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import slevo.composeapp.service.ServiceListController
import slevo.composeapp.service.ServiceListUiState
import slevo.service.ServiceListItem
import javax.inject.Inject

/** サービス一覧画面のViewModel。既存RepositoryのFlowと永続化を共通コントローラーへ接続する。 */
@HiltViewModel
class ServiceListViewModel @Inject constructor(
    private val repository: BbsServiceRepository,
    private val logger: AppLogger,
) : ViewModel() {
    private val controller = ServiceListController()

    /** 画面が描画するサービス一覧の状態。 */
    val state: StateFlow<ServiceListUiState> = controller.state

    /** 遷移先の判定に使うサービスIDと板メニューURLを保持する。 */
    private var serviceMetadataById: Map<Long, ServiceWithBoardCount> = emptyMap()

    init {
        loadServiceInfo()
    }

    /** サービス一覧と板数をRoomのFlowで購読し、更新を共通状態へ反映する。 */
    fun loadServiceInfo() {
        viewModelScope.launch {
            repository.getAllServicesWithCount()
                .onStart { controller.onLoadStarted() }
                .catch { e ->
                    if (e is CancellationException) throw e
                    controller.onLoadFailed(e.localizedMessage ?: "不明なエラー")
                }
                .collect { list ->
                    serviceMetadataById = list.associateBy { it.service.serviceId }
                    controller.onServicesLoaded(list.map { it.toServiceListItem() })
                }
        }
    }

    /** メニューURLを受け取り、サービスを追加または更新する。 */
    fun addOrUpdateService(menuUrl: String) {
        viewModelScope.launch {
            controller.onLoadStarted()
            try {
                repository.addOrUpdateService(menuUrl)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                logger.e(message = "サービス追加/更新に失敗: $menuUrl", throwable = e)
                controller.onLoadFailed("サービス追加に失敗しました")
                return@launch
            }
            controller.onLoadFinished()
        }
    }

    /** 選択中サービスをまとめて削除し、選択モードとダイアログを閉じる。 */
    fun removeSelectedServices() {
        val selectedServiceIds = controller.state.value.selected.mapNotNull { it.toLongOrNull() }
        controller.onDeleteConfirmed()
        viewModelScope.launch(Dispatchers.IO) {
            selectedServiceIds.forEach { serviceId -> repository.removeService(serviceId) }
        }
    }

    /** 追加ダイアログの表示状態を切り替える。 */
    fun toggleAddDialog(show: Boolean) = controller.toggleAddDialog(show)

    /** 削除ダイアログの表示状態を切り替える。 */
    fun toggleDeleteDialog(show: Boolean) = controller.toggleDeleteDialog(show)

    /** 追加ダイアログのURL入力欄を更新する。 */
    fun updateEnteredUrl(url: String) = controller.updateEnteredUrl(url)

    /** 選択モードを切り替える。 */
    fun toggleSelectMode(enabled: Boolean) = controller.toggleSelectMode(enabled)

    /** サービス1件の選択状態を反転する。 */
    fun toggleSelect(serviceKey: String) = controller.toggleSelect(serviceKey)

    /** 追加確定後にダイアログを閉じ、入力欄を空にする。 */
    fun onAddConfirmed() = controller.onAddConfirmed()

    /** 共通キーからサービスIDを取得し、未登録キーでは null を返す。 */
    fun serviceIdFor(serviceKey: String): Long? =
        serviceKey.toLongOrNull()?.takeIf { serviceMetadataById.containsKey(it) }

    /** サービスに板メニューURLが登録されている場合だけ返す。 */
    fun menuUrlFor(serviceKey: String): String? =
        serviceIdFor(serviceKey)?.let { serviceMetadataById[it]?.service?.menuUrl }
}

/** 既存Roomのサービスと板数を、共有サービス一覧の表示項目へ変換する。 */
internal fun ServiceWithBoardCount.toServiceListItem() = ServiceListItem(
    key = service.serviceId.toString(),
    name = service.displayName ?: service.domain,
    boardCount = boardCount,
)
