package slevo

import com.websarva.wings.android.slevo.data.model.THREAD_KEY_THRESHOLD
import com.websarva.wings.android.slevo.data.model.ThreadDate
import com.websarva.wings.android.slevo.data.util.ThreadInfoDerivedCalculator
import com.websarva.wings.android.slevo.ui.board.state.ThreadSortKey
import com.websarva.wings.android.slevo.ui.board.state.sortBoardThreads
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Android版で使っていた日時、勢い、特殊キーのルールを両ターゲットで検証する。 */
class ThreadMetadataTest {
    @Test
    fun usesTokyoDateAndFormatsMomentumAtFixedTime() {
        val derived = ThreadInfoDerivedCalculator.calculate("1700000000", 23, 1700086400)
        assertEquals(ThreadDate(2023, 11, 15, 7, 13, "水"), derived.date)
        assertEquals("11/15 7:13", ThreadInfoDerivedCalculator.formatDate(derived.date, 2023))
        assertEquals("2023/11/15 7:13", ThreadInfoDerivedCalculator.formatDate(derived.date, 2024))
        assertEquals("23.0", ThreadInfoDerivedCalculator.formatMomentum(derived.momentum))
        assertFalse(ThreadInfoDerivedCalculator.showsMetadata(THREAD_KEY_THRESHOLD.toString()))
    }

    @Test
    fun sortsByCountButKeepsSpecialThreadsAtTheEnd() {
        val special = Subject(THREAD_KEY_THRESHOLD.toString(), "案内", 999)
        val first = Subject("1700000001", "先", 1)
        val second = Subject("1700000002", "後", 50)
        assertEquals(listOf(second, first, special), sortBoardThreads(
            listOf(first, special, second), ThreadSortKey.RES_COUNT, false, "",
            Subject::key, Subject::count, { 0.0 },
        ))
    }
}
