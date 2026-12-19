package slevo.thread

import com.websarva.wings.android.slevo.data.model.ThreadDate
import com.websarva.wings.android.slevo.data.util.ThreadInfoDerivedCalculator
import com.websarva.wings.android.slevo.ui.board.state.ThreadSortKey
import com.websarva.wings.android.slevo.ui.board.state.sortBoardThreads
import com.websarva.wings.android.slevo.ui.util.toHiragana
import slevo.Subject

/** スレ一覧画面に表示するスレッド1件。プラットフォーム固有のIDやUI型を含めない。 */
data class ThreadListItem(
    val key: String,
    val title: String,
    val resCount: Int,
    val date: ThreadDate = ThreadDate(0, 0, 0, 0, 0, ""),
    val momentum: Double = 0.0,
    val isVisited: Boolean = false,
    val newResCount: Int = 0,
    val isNew: Boolean = false,
)

/** スレ一覧画面が表示データを取得するための契約。取得失敗時は例外を投げる。 */
fun interface ThreadListRepository {
    /** 対象の板のスレ一覧を取得する。 */
    suspend fun loadThreads(): List<ThreadListItem>
}

/**
 * subject.txt 由来のスレッドを、作成日時と勢いを含む画面用の項目へ変換する。
 */
fun Subject.toThreadListItem(
    nowSeconds: Long = ThreadInfoDerivedCalculator.currentEpochSeconds(),
): ThreadListItem {
    val derived = ThreadInfoDerivedCalculator.calculate(key, count, nowSeconds)
    return ThreadListItem(
        key = key,
        title = title,
        resCount = count,
        date = derived.date,
        momentum = derived.momentum,
    )
}

/** スレタイをひらがなへ正規化し、検索語との部分一致で絞り込む。 */
fun <T> filterThreadsByTitle(
    threads: List<T>,
    searchQuery: String,
    title: (T) -> String,
): List<T> {
    val normalizedQuery = searchQuery.toHiragana()
    if (normalizedQuery.isBlank()) return threads
    return threads.filter { thread ->
        title(thread).toHiragana().contains(normalizedQuery, ignoreCase = true)
    }
}

/** スレ一覧に検索と並べ替えを適用し、ひらがな正規化と特殊キー末尾固定を共通化する。 */
fun <T> transformThreadList(
    threads: List<T>,
    searchQuery: String,
    sortKey: ThreadSortKey,
    ascending: Boolean,
    title: (T) -> String,
    key: (T) -> String,
    resCount: (T) -> Int,
    momentum: (T) -> Double,
): List<T> {
    val filtered = filterThreadsByTitle(threads, searchQuery, title)
    return sortBoardThreads(
        threads = filtered,
        sortKey = sortKey,
        ascending = ascending,
        searchQuery = searchQuery,
        key = key,
        resCount = resCount,
        momentum = momentum,
    )
}
