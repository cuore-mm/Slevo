package slevo

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSShiftJISStringEncoding
import platform.Foundation.NSString
import platform.Foundation.create

/** FoundationでShift_JISのバイト列を文字列に変換し、空の応答や変換できない入力を区別する。 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
fun ByteArray.decodeDat(): String {
    require(isNotEmpty()) { "応答が空です" }
    return usePinned {
        NSString.create(bytes = it.addressOf(0), length = size.toULong(), encoding = NSShiftJISStringEncoding)
            ?.toString() ?: error("Shift_JISに変換できません")
    }
}
