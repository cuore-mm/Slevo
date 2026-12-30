package com.websarva.wings.android.slevo.ui.bbsroute

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * atomic presentation state から Pager 表示判断とページ移動方式を導出する規則を検証する。
 * 画面種別ではなく resolution の種類だけを入力として扱う。
 */
class TabPagerSyncTest {

    /** 初回 canonical snapshot 前は loading decision になることを確認する。 */
    @Test
    fun loading_returnsLoadingDecision() {
        val result = deriveTabDisplayDecision(
            TabPresentationState(listOf("a"), TabSelectionResolution.Loading),
            getKey = { it },
        )

        assertEquals(TabDisplayDecision.Loading, result)
    }

    /** 有効な key は一覧内の各 index をそのまま返すことを確認する。 */
    @Test
    fun selected_returnsEveryMatchingIndex() {
        listOf("a", "b", "c").forEachIndexed { index, key ->
            val result = deriveTabDisplayDecision(
                TabPresentationState(listOf("a", "b", "c"), TabSelectionResolution.Selected(key)),
                getKey = { it },
            )

            assertEquals(TabDisplayDecision.Selected(index), result)
        }
    }

    /** タブ順が変わっても stable key から再解決した index を使用することを確認する。 */
    @Test
    fun reorderedTabs_resolvesSelectedKeyToNewIndex() {
        val result = deriveTabDisplayDecision(
            TabPresentationState(
                listOf("last", "selected", "first"),
                TabSelectionResolution.Selected("first"),
            ),
            getKey = { it },
        )

        assertEquals(TabDisplayDecision.Selected(2), result)
    }

    /** 同一ページではPagerを移動させないことを確認する。 */
    @Test
    fun pagerMoveBehavior_samePage_returnsNone() {
        assertEquals(PagerMoveBehavior.None, pagerMoveBehavior(1, 1, 3))
    }

    /** 隣接ページではアニメーション移動を選ぶことを確認する。 */
    @Test
    fun pagerMoveBehavior_adjacentPage_returnsAnimate() {
        assertEquals(PagerMoveBehavior.Animate, pagerMoveBehavior(1, 2, 4))
    }

    /** 離れたページでは即時移動を選ぶことを確認する。 */
    @Test
    fun pagerMoveBehavior_distantPage_returnsImmediate() {
        assertEquals(PagerMoveBehavior.Immediate, pagerMoveBehavior(0, 2, 4))
    }

    /** 選択先が範囲外なら待機し、現在pageだけが範囲外なら即時同期することを確認する。 */
    @Test
    fun pagerMoveBehavior_outOfBounds_usesTargetValidity() {
        assertEquals(PagerMoveBehavior.Immediate, pagerMoveBehavior(3, 1, 3))
        assertEquals(PagerMoveBehavior.None, pagerMoveBehavior(1, 3, 3))
    }

    /** pending missing は programmatic scroll を発行せず現在 page を保持することを確認する。 */
    @Test
    fun pendingMissing_preservesCurrentPage() {
        val result = deriveTabDisplayDecision(
            TabPresentationState(listOf("a", "b"), TabSelectionResolution.PendingMissing("target")),
            getKey = { it },
        )

        assertEquals(TabDisplayDecision.PreserveCurrent, result)
    }

    /** loaded empty は loading と区別された empty decision になることを確認する。 */
    @Test
    fun empty_returnsEmptyDecision() {
        val result = deriveTabDisplayDecision(
            TabPresentationState(emptyList<String>(), TabSelectionResolution.Empty),
            getKey = { it },
        )

        assertEquals(TabDisplayDecision.Empty, result)
    }

    /** Selected key の invariant 違反は page 0 fallback ではなく失敗することを確認する。 */
    @Test(expected = IllegalStateException::class)
    fun selectedMissingFromTabs_failsInvariant() {
        deriveTabDisplayDecision(
            TabPresentationState(listOf("a"), TabSelectionResolution.Selected("missing")),
            getKey = { it },
        )
    }
}
