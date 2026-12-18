package slevo

import com.fleeksoft.ksoup.Ksoup

/** Android版と同じ順序で初回の投稿項目と確認画面のhidden項目を組み立てる。 */
sealed interface PostForm {
    val fields: List<Pair<String, String>>
    val submit: String

    /** 既存スレッドへの返信。 */
    class Reply(board: String, key: String, time: String, author: Author, message: String) : PostForm {
        override val fields = listOf("bbs" to board, "key" to key, "time" to time) + author.fields(message)
        override val submit = "書き込む"
    }

    /** 新規スレッドのタイトルと最初の投稿。 */
    class Thread(board: String, subject: String, time: String, author: Author, message: String) : PostForm {
        override val fields = listOf("bbs" to board, "time" to time, "subject" to subject) + author.fields(message)
        override val submit = "新規スレッド作成"
    }

    /** 確認画面から引き継いだ項目を順序と重複を保って再送する。 */
    class Confirmation(override val fields: List<Pair<String, String>>) : PostForm {
        override val submit = "上記全てを承諾して書き込む"
    }
}

/** 投稿時の名前とメール欄。空の項目も送信する。 */
data class Author(val name: String, val mail: String) {
    /** 投稿フォームのFROM・mail・MESSAGE項目を既存順で返す。 */
    fun fields(message: String) = listOf("FROM" to name, "mail" to mail, "MESSAGE" to message)
}

private const val HEX = "0123456789ABCDEF"

/** 書き込み確認画面のフォームから、名前付きhidden項目だけを順に取得する。 */
fun parseConfirmation(html: String): PostForm.Confirmation {
    val document = Ksoup.parse(html)
    require("書き込み確認" in document.title()) { "書き込み確認画面ではありません" }
    val fields = document.select("form input[type=hidden]").mapNotNull { input ->
        val name = input.attr("name")
        if (name.isEmpty()) null else name to input.attr("value")
    }
    require(fields.isNotEmpty()) { "確認項目がありません" }
    return PostForm.Confirmation(fields)
}

/** OkHttp FormBodyに合わせて、空白を %20、プラス記号を %2B として送る。 */
fun PostForm.encode(shiftJis: (String) -> ByteArray): ByteArray {
    return (fields + ("submit" to submit)).joinToString("&") { (key, value) ->
        "${shiftJis(key).formComponent()}=${shiftJis(value).formComponent()}"
    }.encodeToByteArray()
}

/** 2バイト文字の後続バイトはASCII英字と同じ値でもエスケープする。 */
private fun ByteArray.formComponent() = buildString {
    var trail = false
    for (byte in this@formComponent) {
        val n = byte.toInt() and 0xff
        val c = n.toChar()
        if (!trail && (c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c in "*-._")) {
            append(c)
        } else {
            append('%').append(HEX[n shr 4]).append(HEX[n and 15])
        }
        trail = !trail && (n in 0x81..0x9f || n in 0xe0..0xfc)
    }
}
