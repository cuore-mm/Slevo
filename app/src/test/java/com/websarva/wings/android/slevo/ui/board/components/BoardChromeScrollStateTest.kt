package com.websarva.wings.android.slevo.ui.board.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [BoardChromeScrollState] のスクロール閾値判定と復帰挙動を検証するユニットテスト。
 */
class BoardChromeScrollStateTest {

    @Test
    fun downwardScrollExceedingThreshold_collapsesChrome() {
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
    fun smallUpwardScrollExceedingExpandThreshold_restoresChrome() {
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
    fun reachingListTop_alwaysRestoresChrome() {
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
}
