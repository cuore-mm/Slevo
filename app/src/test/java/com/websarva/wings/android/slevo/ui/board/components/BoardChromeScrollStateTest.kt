package com.websarva.wings.android.slevo.ui.board.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [BoardChromeScrollState] と [shouldCollapseBoardTopBar] のスクロール判定を検証するユニットテスト。
 */
class BoardChromeScrollStateTest {

    @Test
    fun downwardScrollExceedingThreshold_collapsesNavBar() {
        val state = BoardChromeScrollState(
            collapseThresholdPx = 24f,
            expandThresholdPx = 12f,
        )

        state.onScrollDelta(deltaY = -10f, isAtTop = false)
        assertFalse(state.isCollapsed)

        state.onScrollDelta(deltaY = -14f, isAtTop = false)
        assertTrue(state.isCollapsed)
    }

    @Test
    fun smallUpwardScrollExceedingExpandThreshold_restoresNavBar() {
        val state = BoardChromeScrollState(
            collapseThresholdPx = 24f,
            expandThresholdPx = 12f,
            initialCollapsed = true,
        )

        state.onScrollDelta(deltaY = 6f, isAtTop = false)
        assertTrue(state.isCollapsed)

        state.onScrollDelta(deltaY = 6f, isAtTop = false)
        assertFalse(state.isCollapsed)
    }

    @Test
    fun reachingListTop_alwaysRestoresNavBar() {
        val state = BoardChromeScrollState(
            collapseThresholdPx = 24f,
            expandThresholdPx = 12f,
            initialCollapsed = true,
        )

        state.onScrollDelta(deltaY = -40f, isAtTop = true)
        assertFalse(state.isCollapsed)
    }

    @Test
    fun reversingScrollDirection_resetsOppositeAccumulation() {
        val state = BoardChromeScrollState(
            collapseThresholdPx = 24f,
            expandThresholdPx = 12f,
        )

        state.onScrollDelta(deltaY = -20f, isAtTop = false)
        state.onScrollDelta(deltaY = 4f, isAtTop = false)
        state.onScrollDelta(deltaY = -10f, isAtTop = false)
        assertFalse(state.isCollapsed)

        state.onScrollDelta(deltaY = -14f, isAtTop = false)
        assertTrue(state.isCollapsed)
    }

    @Test
    fun isBoardListAtTop_treatsTopAnchorAndFirstThreadZeroOffsetAsTop() {
        assertTrue(isBoardListAtTop(firstVisibleItemIndex = 0, firstVisibleItemScrollOffset = 0))
        assertTrue(isBoardListAtTop(firstVisibleItemIndex = 1, firstVisibleItemScrollOffset = 0))
        assertFalse(isBoardListAtTop(firstVisibleItemIndex = 1, firstVisibleItemScrollOffset = 1))
        assertFalse(isBoardListAtTop(firstVisibleItemIndex = 2, firstVisibleItemScrollOffset = 0))
    }

    @Test
    fun shouldCollapseBoardTopBar_collapsesWhenScrolledPastThresholdOrBeyondFirstThread() {
        assertFalse(
            shouldCollapseBoardTopBar(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0,
                thresholdPx = 24,
            ),
        )
        assertFalse(
            shouldCollapseBoardTopBar(
                firstVisibleItemIndex = 1,
                firstVisibleItemScrollOffset = 0,
                thresholdPx = 24,
            ),
        )
        assertFalse(
            shouldCollapseBoardTopBar(
                firstVisibleItemIndex = 1,
                firstVisibleItemScrollOffset = 23,
                thresholdPx = 24,
            ),
        )
        assertTrue(
            shouldCollapseBoardTopBar(
                firstVisibleItemIndex = 1,
                firstVisibleItemScrollOffset = 24,
                thresholdPx = 24,
            ),
        )
        assertTrue(
            shouldCollapseBoardTopBar(
                firstVisibleItemIndex = 2,
                firstVisibleItemScrollOffset = 0,
                thresholdPx = 24,
            ),
        )
    }
}
