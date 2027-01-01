package com.websarva.wings.android.slevo.ui.common.reorderable

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [LongPressReorderController] および並び替えドラフト操作のユニットテスト。
 */
class ReorderableLongPressStateTest {

    private data class TestItem(
        val id: String,
        val label: String,
    )

    private val sampleItems = listOf(
        TestItem("a", "板A"),
        TestItem("b", "板B"),
        TestItem("c", "板C"),
    )

    @Test
    fun onLongPress_withReorderEnabled_entersPreviewAndOpensOnRelease() {
        val controller = LongPressReorderController<TestItem>()
        val bounds = IntRect(10, 20, 300, 100)

        controller.onLongPress(sampleItems[0], bounds, reorderEnabled = true)
        assertEquals(sampleItems[0], controller.state.selectedItem)
        assertEquals(bounds, controller.state.selectedItemBounds)
        assertEquals(LongPressMenuMode.Preview, controller.state.menuMode)
        assertTrue(controller.state.isInLongPressMenu)
        assertFalse(controller.state.isMenuInteractive)
        assertTrue(controller.state.isGestureLocked)

        controller.onLongPressMoved(Offset(4f, 12f))
        assertEquals(Offset(4f, 12f), controller.state.previewOffset)

        controller.onLongPressReleased()
        assertEquals(LongPressMenuMode.Open, controller.state.menuMode)
        assertTrue(controller.state.isMenuInteractive)
        assertEquals(Offset.Zero, controller.state.previewOffset)
    }

    @Test
    fun onLongPress_withReorderDisabled_opensMenuImmediately() {
        val controller = LongPressReorderController<TestItem>()
        val bounds = IntRect(0, 0, 200, 80)

        controller.onLongPress(sampleItems[1], bounds, reorderEnabled = false)

        assertEquals(LongPressMenuMode.Open, controller.state.menuMode)
        assertTrue(controller.state.isMenuInteractive)
        controller.onLongPressMoved(Offset(10f, 10f))
        assertEquals(Offset.Zero, controller.state.previewOffset)
    }

    @Test
    fun reorderFlow_closesMenuUpdatesDraftAndReturnsCommittedOrder() {
        val controller = LongPressReorderController<TestItem>()
        controller.onLongPress(sampleItems[0], IntRect(0, 0, 200, 80), reorderEnabled = true)

        controller.onReorderStarted(sampleItems) { it.id }
        assertNull(controller.state.selectedItem)
        assertEquals(LongPressMenuMode.None, controller.state.menuMode)
        assertTrue(controller.state.isReordering)
        assertTrue(controller.state.isGestureLocked)

        controller.onReorderMoved(fromKey = "a", toKey = "c")
        val displayed = applyReorderDraft(sampleItems, controller.state.reorderDraft) { it.id }
        assertEquals(listOf("b", "c", "a"), displayed.map { it.id })

        val committed = controller.onReorderFinished()
        assertEquals(listOf("b", "c", "a"), committed)
        assertFalse(controller.state.isReordering)
        assertFalse(controller.state.isGestureLocked)
    }

    @Test
    fun onReorderFinished_withoutOrderChange_returnsNull() {
        val controller = LongPressReorderController<TestItem>()
        controller.onReorderStarted(sampleItems) { it.id }

        val committed = controller.onReorderFinished()

        assertNull(committed)
        assertNull(controller.state.reorderDraft)
    }

    @Test
    fun onReorderCancelled_resetsAllTransientState() {
        val controller = LongPressReorderController<TestItem>()
        controller.onLongPress(sampleItems[0], IntRect(0, 0, 200, 80), reorderEnabled = true)
        controller.onReorderStarted(sampleItems) { it.id }
        controller.onReorderMoved(fromKey = "a", toKey = "b")

        controller.onReorderCancelled()

        assertEquals(LongPressReorderState<TestItem>(), controller.state)
    }

    @Test
    fun calculateAccessibilityMove_movesWithinBoundsAndRejectsOutOfBounds() {
        val controller = LongPressReorderController<TestItem>()

        assertNull(controller.calculateAccessibilityMove(sampleItems, { it.id }, "a", -1))
        assertNull(controller.calculateAccessibilityMove(sampleItems, { it.id }, "c", 1))
        assertNull(controller.calculateAccessibilityMove(sampleItems, { it.id }, "b", 0))
        assertEquals(
            listOf("b", "a", "c"),
            controller.calculateAccessibilityMove(sampleItems, { it.id }, "a", 1),
        )
        assertEquals(
            listOf("a", "c", "b"),
            controller.calculateAccessibilityMove(sampleItems, { it.id }, "c", -1),
        )
    }

    @Test
    fun syncWithItems_updatesSelectedItemAndDismissesWhenRemoved() {
        val controller = LongPressReorderController<TestItem>()
        controller.onLongPress(sampleItems[1], IntRect(0, 0, 200, 80), reorderEnabled = false)

        val updatedList = listOf(
            sampleItems[0],
            TestItem("b", "板B(更新)"),
            sampleItems[2],
        )
        controller.syncWithItems(updatedList) { it.id }
        assertEquals("板B(更新)", controller.state.selectedItem?.label)

        controller.syncWithItems(listOf(sampleItems[0], sampleItems[2])) { it.id }
        assertNull(controller.state.selectedItem)
        assertEquals(LongPressMenuMode.None, controller.state.menuMode)
    }
}
