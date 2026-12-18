package com.websarva.wings.android.slevo.ui.util

/** カタカナをひらがなに換え、一覧検索の表記ゆれを揃える。 */
fun String.toHiragana(): String = buildString {
    for (ch in this@toHiragana) {
        append(
            if (ch in 'ァ'..'ヶ') {
                (ch.code - 0x60).toChar()
            } else {
                ch
            }
        )
    }
}

