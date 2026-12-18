package com.websarva.wings.android.slevo.ui.board.state

import com.websarva.wings.android.slevo.data.util.ThreadInfoDerivedCalculator

/** スレ一覧の並べ替え基準。既定ではサーバーの掲載順を使う。 */
enum class ThreadSortKey(val displayName: String) {
    DEFAULT("デフォルト"),
    MOMENTUM("勢い"),
    RES_COUNT("レス数"),
    DATE_CREATED("作成日時"),
}

/** 特殊キーのスレッドを末尾に残し、通常スレッドを指定順に並べる。 */
fun <T> sortBoardThreads(
    threads: List<T>,
    sortKey: ThreadSortKey,
    ascending: Boolean,
    searchQuery: String,
    key: (T) -> String,
    resCount: (T) -> Int,
    momentum: (T) -> Double,
): List<T> {
    val (normal, special) = threads.partition { ThreadInfoDerivedCalculator.showsMetadata(key(it)) }
    // 検索していない既定表示では、昇順設定に関わらず掲載順を維持する。
    if (sortKey == ThreadSortKey.DEFAULT && searchQuery.isBlank()) return normal + special
    val sorted = when (sortKey) {
        ThreadSortKey.DEFAULT -> normal
        ThreadSortKey.MOMENTUM -> normal.sortedBy(momentum)
        ThreadSortKey.RES_COUNT -> normal.sortedBy(resCount)
        ThreadSortKey.DATE_CREATED -> normal.sortedBy { key(it).toLongOrNull() ?: 0L }
    }
    return (if (ascending) sorted else sorted.asReversed()) + special
}
