package com.websarva.wings.android.slevo.ui.thread.res

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

/** 自分の投稿を示すプレビューのライン色を検証する。 */
class ReplyPreviewOwnPostIndicatorColorTest {
    /** テーマ色の色成分を保ち、プレビューのテキストと同じ透明度にする。 */
    @Test
    fun indicatorUsesPrimaryColorWithPreviewAccentAlpha() {
        val primary = Color(0xFF336699)

        assertEquals(primary.copy(alpha = 0.8f), replyPreviewOwnPostIndicatorColor(primary))
    }
}
