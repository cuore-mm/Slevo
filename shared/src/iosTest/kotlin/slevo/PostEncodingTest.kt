package slevo

import kotlin.test.Test
import kotlin.test.assertEquals

/** 投稿用の文字変換とOkHttp互換のエスケープを検証する。 */
class PostEncodingTest {
    /** 絵文字の一部に含まれるASCIIも書記素全体と一緒に変換する。 */
    @Test
    fun convertsWholeGraphemeClusters() {
        assertEquals(
            "本文&#128105;&#8205;&#128187;&#49;&#65039;&#8419;",
            encodePostValue("本文👩‍💻1️⃣").decodeDat(),
        )
    }

    /** 全角文字の2バイト目がASCII英字と重なるケースもバイト単位で比較する。 */
    @Test
    fun encodesHiddenFieldsInOrder() {
        val form = PostForm.Confirmation(listOf("v" to "ス +%&~*", "v" to ""))
        assertEquals(
            "v=%83%58%20%2B%25%26%7E*&v=&submit=" +
                "%8F%E3%8B%4C%91%53%82%C4%82%F0%8F%B3%91%F8%82%B5%82%C4%8F%91%82%AB%8D%9E%82%DE",
            form.encode(::encodePostValue).decodeToString(),
        )
    }
}
