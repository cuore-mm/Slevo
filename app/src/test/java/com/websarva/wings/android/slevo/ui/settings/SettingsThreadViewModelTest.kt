package com.websarva.wings.android.slevo.ui.settings

import com.websarva.wings.android.slevo.data.repository.SettingsRepository
import com.websarva.wings.android.slevo.data.model.ReplyPreviewSettings
import com.websarva.wings.android.slevo.testutil.MainDispatcherRule
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * [SettingsThreadViewModel] の設定反映と保存呼び出しを検証するテスト。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsThreadViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun collectThreadSettings_updatesUiState() = runTest {
        val treeSortFlow = MutableStateFlow(false)
        val scrollbarFlow = MutableStateFlow(true)
        val previewFlow = MutableStateFlow(ReplyPreviewSettings())
        val repository = mockk<SettingsRepository>(relaxed = true)
        every { repository.observeIsTreeSort() } returns treeSortFlow
        every { repository.observeIsThreadMinimapScrollbarEnabled() } returns scrollbarFlow
        every { repository.observeReplyPreviewSettings() } returns previewFlow
        val viewModel = SettingsThreadViewModel(repository)

        // ViewModel の初期購読コルーチンを先に開始させる。
        advanceUntilIdle()
        treeSortFlow.value = true
        scrollbarFlow.value = false
        previewFlow.value = ReplyPreviewSettings(showReplyTarget = false, showReplySource = true)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isTreeSort)
        assertTrue(!viewModel.uiState.value.showMinimapScrollbar)
        assertTrue(!viewModel.uiState.value.showReplyTargetPreview)
        assertTrue(viewModel.uiState.value.showReplySourcePreview)
        previewFlow.value = ReplyPreviewSettings(showReplyTarget = true, showReplySource = false)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.showReplyTargetPreview)
        assertTrue(!viewModel.uiState.value.showReplySourcePreview)
    }

    @Test
    fun updateApis_callRepository() = runTest {
        val repository = mockk<SettingsRepository>(relaxed = true)
        every { repository.observeIsTreeSort() } returns MutableStateFlow(false)
        every { repository.observeIsThreadMinimapScrollbarEnabled() } returns MutableStateFlow(true)
        every { repository.observeReplyPreviewSettings() } returns MutableStateFlow(ReplyPreviewSettings())
        val viewModel = SettingsThreadViewModel(repository)

        advanceUntilIdle()
        viewModel.updateSort(true)
        viewModel.updateMinimapScrollbar(false)
        viewModel.updateReplyTargetPreview(false)
        viewModel.updateReplySourcePreview(true)
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.setTreeSort(true) }
        coVerify(exactly = 1) { repository.setThreadMinimapScrollbarEnabled(false) }
        coVerify(exactly = 1) { repository.setReplyTargetPreviewEnabled(false) }
        coVerify(exactly = 1) { repository.setReplySourcePreviewEnabled(true) }
    }
}
