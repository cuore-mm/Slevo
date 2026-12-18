@file:OptIn(kotlin.time.ExperimentalTime::class)

package com.websarva.wings.android.slevo.data.util

import com.websarva.wings.android.slevo.data.model.THREAD_KEY_THRESHOLD
import com.websarva.wings.android.slevo.data.model.ThreadDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.max
import kotlin.math.round
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * スレッドキーから導出できる表示用派生情報（作成日時・勢い）を計算するユーティリティ。
 *
 * thread key が UNIX 秒由来の epoch 値の場合に、Asia/Tokyo 基準の作成日時と
 * レス数から勢いを導出する。無効な key では安全にデフォルト値を返す。
 */
object ThreadInfoDerivedCalculator {
    private val tokyo = TimeZone.of("Asia/Tokyo")
    private val weekdays = listOf("月", "火", "水", "木", "金", "土", "日")

    /** 勢い計算の基準に使う現在のUNIX秒を取得する。 */
    fun currentEpochSeconds(): Long = Clock.System.now().epochSeconds

    /** 日付表示で年を省略するか判定するため、端末の現在年を取得する。 */
    fun currentDisplayYear(): Int = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).year

    /** 大きな特殊キーでは日時・勢いを表示しない。 */
    fun showsMetadata(threadKey: String): Boolean =
        threadKey.toLongOrNull()?.let { it < THREAD_KEY_THRESHOLD } ?: true

    /** 今年の日時では年を省略し、分を2桁で表示する。 */
    fun formatDate(date: ThreadDate, currentYear: Int = currentDisplayYear()): String {
        val day = "${date.month}/${date.day}"
        val prefix = if (date.year == currentYear) day else "${date.year}/$day"
        return "$prefix ${date.hour}:${date.minute.toString().padStart(2, '0')}"
    }

    /** 勢いは小数第1位まで表示し、中間値は偶数側へ丸める。 */
    fun formatMomentum(momentum: Double, decimalSeparator: Char = '.'): String {
        val tenths = round(momentum * 10).toLong()
        return "${tenths / 10}$decimalSeparator${tenths % 10}"
    }

    /**
     * thread key が有効な epoch thread key か判定する。
     */
    fun isEpochThreadKey(threadKey: String): Boolean {
        val keyLong = threadKey.toLongOrNull() ?: return false
        return keyLong in 1 until THREAD_KEY_THRESHOLD
    }

    /**
     * thread key からスレッド作成日時を導出する。
     * 無効な key の場合はデフォルト日付を返す。
     */
    fun calculateDate(threadKey: String): ThreadDate {
        val keyLong = threadKey.toLongOrNull() ?: return defaultDate()
        if (keyLong !in 1 until THREAD_KEY_THRESHOLD) {
            return defaultDate()
        }
        return calculateDateFromEpoch(keyLong)
    }

    /**
     * thread key とレス数から勢いを導出する。
     *
     * @param nowSeconds 時刻基準となる UNIX 秒。省略時は現在時刻。
     */
    fun calculateMomentum(
        threadKey: String,
        resCount: Int,
        nowSeconds: Long = currentEpochSeconds(),
    ): Double {
        val keyLong = threadKey.toLongOrNull() ?: return 0.0
        if (keyLong !in 1 until THREAD_KEY_THRESHOLD || resCount <= 0) {
            return 0.0
        }
        val elapsedSeconds = max(1L, nowSeconds - keyLong)
        val elapsedDays = elapsedSeconds / 86400.0
        return if (elapsedDays > 0) resCount / elapsedDays else 0.0
    }

    /**
     * thread key とレス数から、作成日時と勢いをまとめて導出する。
     *
     * @param nowSeconds 時刻基準となる UNIX 秒。省略時は現在時刻。
     */
    fun calculate(
        threadKey: String,
        resCount: Int,
        nowSeconds: Long = currentEpochSeconds(),
    ): ThreadDerivedInfo {
        return ThreadDerivedInfo(
            date = calculateDate(threadKey),
            momentum = calculateMomentum(threadKey, resCount, nowSeconds),
        )
    }

    private fun defaultDate(): ThreadDate =
        ThreadDate(0, 0, 0, 0, 0, "")

    /** UNIX秒を日本時間に変換し、既存の曜日表記を保持する。 */
    private fun calculateDateFromEpoch(epochSeconds: Long): ThreadDate {
        val date = Instant.fromEpochSeconds(epochSeconds).toLocalDateTime(tokyo)
        return ThreadDate(
            year = date.year,
            month = date.month.ordinal + 1,
            day = date.day,
            hour = date.hour,
            minute = date.minute,
            dayOfWeek = weekdays[date.dayOfWeek.ordinal],
        )
    }
}

/**
 * スレッドキーから導出した表示用派生情報。
 */
data class ThreadDerivedInfo(
    val date: ThreadDate,
    val momentum: Double,
)
