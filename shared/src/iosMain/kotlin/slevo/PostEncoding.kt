@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package slevo

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.Foundation.NSShiftJISStringEncoding
import platform.Foundation.NSString
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Foundation.getBytes
import platform.Foundation.rangeOfComposedCharacterSequenceAtIndex

/** AndroidのPostReplacerと同様、変換できない書記素は全コードポイントを数値文字参照にする。 */
internal fun encodePostValue(value: String): ByteArray {
    val text = NSString.create(string = value)
    val safe = buildString {
        var start = 0
        while (start < value.length) {
            val end = text.rangeOfComposedCharacterSequenceAtIndex(start.toULong()).useContents {
                (location + length).toInt()
            }
            val cluster = value.substring(start, end)
            if (NSString.create(string = cluster).dataUsingEncoding(NSShiftJISStringEncoding) != null) {
                append(cluster)
            } else {
                appendReferences(cluster)
            }
            start = end
        }
    }
    val data = checkNotNull(NSString.create(string = safe).dataUsingEncoding(NSShiftJISStringEncoding))
    val bytes = ByteArray(data.length.toInt())
    // 空欄では先頭ポインタを取得できない。
    if (bytes.isNotEmpty()) bytes.usePinned { data.getBytes(it.addressOf(0), data.length) }
    return bytes
}

/** UTF-16のサロゲートペアを1つの文字参照にまとめる。 */
private fun StringBuilder.appendReferences(cluster: String) {
    var index = 0
    while (index < cluster.length) {
        val first = cluster[index++]
        val code = if (first.isHighSurrogate() && cluster.getOrNull(index)?.isLowSurrogate() == true) {
            0x10000 + ((first.code - 0xd800) shl 10) + (cluster[index++].code - 0xdc00)
        } else {
            first.code
        }
        append("&#").append(code).append(';')
    }
}
