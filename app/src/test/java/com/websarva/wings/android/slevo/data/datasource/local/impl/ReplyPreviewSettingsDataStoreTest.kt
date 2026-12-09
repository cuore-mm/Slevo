package com.websarva.wings.android.slevo.data.datasource.local.impl

import android.content.Context
import com.websarva.wings.android.slevo.data.model.ReplyPreviewSettings
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** 一時DataStoreで返信プレビュー設定の既定値と独立した保存を検証する。 */
class ReplyPreviewSettingsDataStoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Before
    fun setUp() {
        SlevoPreferenceDataStores.resetForTest()
    }

    @After
    fun tearDown() {
        SlevoPreferenceDataStores.resetForTest()
    }

    /** 未保存時は両方ONで、片方を変更しても他方は変化しない。 */
    @Test
    fun defaultsToEnabledAndPersistsEachSettingIndependently() = runTest {
        val context = mockk<Context>()
        every { context.applicationContext } returns context
        every { context.filesDir } returns temporaryFolder.root
        val local = SettingsLocalDataSourceImpl(context)
        assertEquals(ReplyPreviewSettings(), local.observeReplyPreviewSettings().first())

        local.setReplyTargetPreviewEnabled(false)
        assertEquals(
            ReplyPreviewSettings(showReplyTarget = false, showReplySource = true),
            local.observeReplyPreviewSettings().first(),
        )
        local.setReplySourcePreviewEnabled(false)
        val anotherInstance = SettingsLocalDataSourceImpl(context)
        assertEquals(ReplyPreviewSettings(false, false), anotherInstance.observeReplyPreviewSettings().first())
        local.setReplyTargetPreviewEnabled(true)
        assertEquals(
            ReplyPreviewSettings(showReplyTarget = true, showReplySource = false),
            anotherInstance.observeReplyPreviewSettings().first(),
        )
    }
}
