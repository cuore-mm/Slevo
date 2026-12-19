package slevo.thread

import com.websarva.wings.android.slevo.ui.board.state.ThreadSortKey
import slevo.Subject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** スレ一覧のモデル変換、検索、並べ替えを固定データで確認する。 */
class ThreadListContractTest {
    private val now = 1_760_000_000L

    @Test
    fun convertsSubjectToDisplayItemWithDerivedMetadata() {
        val item = Subject("1700000001", "タイトル", 23).toThreadListItem(nowSeconds = now)

        assertEquals("1700000001", item.key)
        assertEquals("タイトル", item.title)
        assertEquals(23, item.resCount)
        assertEquals(11, item.date.month)
        assertEquals(15, item.date.day)
        assertTrue(item.momentum > 0.0)
        assertFalse(item.isVisited)
        assertEquals(0, item.newResCount)
        assertFalse(item.isNew)
    }

    @Test
    fun filtersTitlesUsingHiraganaNormalization() {
        val items = listOf(
            ThreadListItem("1", "ニュース速報+", 10),
            ThreadListItem("2", "雑談スレ", 20),
        )

        val result = filterThreadsByTitle(items, "にゅーす", ThreadListItem::title)

        assertEquals(listOf("1"), result.map(ThreadListItem::key))
    }

    @Test
    fun appliesSortAndKeepsSpecialThreadsAtEnd() {
        val special = ThreadListItem("5000000000", "特殊", 999)
        val low = ThreadListItem("1", "低", 10, momentum = 1.0)
        val high = ThreadListItem("2", "高", 30, momentum = 5.0)

        val result = transformThreadList(
            threads = listOf(low, special, high),
            searchQuery = "",
            sortKey = ThreadSortKey.MOMENTUM,
            ascending = false,
            title = ThreadListItem::title,
            key = ThreadListItem::key,
            resCount = ThreadListItem::resCount,
            momentum = ThreadListItem::momentum,
        )

        assertEquals(listOf("2", "1", "5000000000"), result.map(ThreadListItem::key))
    }

    @Test
    fun defaultSortKeepsServerOrderWhenSearchIsBlank() {
        val first = ThreadListItem("1700000002", "先に掲載", 1)
        val second = ThreadListItem("1700000001", "後に掲載", 100)

        val result = transformThreadList(
            threads = listOf(first, second),
            searchQuery = "",
            sortKey = ThreadSortKey.DEFAULT,
            ascending = true,
            title = ThreadListItem::title,
            key = ThreadListItem::key,
            resCount = ThreadListItem::resCount,
            momentum = ThreadListItem::momentum,
        )

        assertEquals(listOf("1700000002", "1700000001"), result.map(ThreadListItem::key))
    }
}
