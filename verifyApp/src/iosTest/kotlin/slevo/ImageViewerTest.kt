package slevo

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Skiaで小さなGIFの色、表示時間、展開上限を確認する。 */
class ImageViewerTest {
    // 1×1、赤100msと青200msの無限ループ。
    private val bytes = Base64.decode(
        "R0lGODlhAQABAIAAAP8AAAAA/yH/C05FVFNDQVBFMi4wAwEAAAAh+QQACgAAACwAAAAAAQABAAACAkQB" +
            "ACH5BAAUAAAALAAAAAABAAEAAAICTAEAOw=="
    )

    @Test
    fun keepsFrameColorsAndTiming() {
        val gif = decodeGif(bytes)
        assertEquals(listOf(Color.Red, Color.Blue), gif.frames.map { it.bitmap.toPixelMap()[0, 0] })
        assertEquals(listOf(100L, 200L), gif.frames.map { it.duration })
        assertTrue(gif.repeats < 0)
    }

    @Test
    fun rejectsLargeCanvasBeforeAllocatingFrames() {
        // 論理画面の幅と高さを4097ピクセルに変更する。
        val large = bytes.copyOf()
        large[7] = 16
        large[9] = 16
        assertFailsWith<IllegalArgumentException> { decodeGif(large) }
    }
}
