package slevo

import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals

/** Shift_JISの固定バイト列を実際のFoundation経由で読み取る。 */
class ReaderTest {
    @Test
    fun displaysJapaneseDat() {
        val thread = parseDat(Base64.decode(SAMPLE).decodeDat())
        assertEquals("Slevo 動作確認", thread.title)
        assertEquals("こんにちは、iOS！\n日本語の表示テストです。", thread.replies.first().body)
        assertEquals(">>1 改行と記号を確認しました。", thread.replies.last().body)
    }
}
