package com.websarva.wings.android.slevo.ui.bbsroute

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs

/**
 * Loading 中の一瞬の空表示を避けるため、直前の有効なタブ表示状態を保持する。
 *
 * 新しい canonical snapshot が Loading 中のみキャッシュを返し、それ以外は入力状態をそのまま返す。
 */
@Composable
internal fun <TabInfo : Any, Key : Any> rememberCachedTabPresentationState(
    presentationState: TabPresentationState<TabInfo, Key>,
): TabPresentationState<TabInfo, Key> {
    var cachedPresentationState by remember {
        mutableStateOf<TabPresentationState<TabInfo, Key>?>(null)
    }
    if (presentationState.selection !is TabSelectionResolution.Loading && presentationState.tabs.isNotEmpty()) {
        cachedPresentationState = presentationState
    }
    return if (
        presentationState.selection is TabSelectionResolution.Loading &&
        cachedPresentationState != null
    ) {
        cachedPresentationState!!
    } else {
        presentationState
    }
}

/**
 * タブ選択状態と HorizontalPager のページ位置を同期する。
 *
 * 選択状態を正として programmatic scroll を行い、外部ページ移動フローだけは
 * アニメーション完了後に移動先タブを選択通知する。Pager の確定ページから
 * 選択状態を推測して書き戻す経路は持たない。
 */
@Composable
internal fun <TabInfo : Any> SyncBbsTabPager(
    pagerState: PagerState,
    tabs: List<TabInfo>,
    displayDecision: TabDisplayDecision,
    animateAdjacentSelection: Boolean,
    onTabSelected: (TabInfo) -> Unit,
    animateToPageFlow: Flow<Int>?,
) {
    val selectedPage = (displayDecision as? TabDisplayDecision.Selected)?.index ?: -1

    // --- Selection synchronization ---
    LaunchedEffect(selectedPage, tabs.size, animateAdjacentSelection) {
        val moveBehavior = pagerMoveBehavior(pagerState.currentPage, selectedPage, tabs.size)
            .let { behavior ->
                if (!animateAdjacentSelection && behavior == PagerMoveBehavior.Animate) {
                    PagerMoveBehavior.Immediate
                } else {
                    behavior
                }
            }
        when (moveBehavior) {
            PagerMoveBehavior.Animate -> pagerState.animateScrollToPage(selectedPage)
            PagerMoveBehavior.Immediate -> pagerState.scrollToPage(selectedPage)
            PagerMoveBehavior.None -> Unit
        }
    }

    // --- External page animation ---
    val currentTabs by rememberUpdatedState(tabs)
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)
    LaunchedEffect(animateToPageFlow, pagerState) {
        animateToPageFlow?.let { flow ->
            flow.collectLatest { target ->
                if (pagerState.pageCount <= 0) return@collectLatest
                val bounded = target.coerceIn(0, pagerState.pageCount - 1)
                if (bounded != pagerState.currentPage) {
                    try {
                        pagerState.animateScrollToPage(bounded)
                    } catch (cancellation: CancellationException) {
                        // 選択同期スクロールへ交代した場合は通知せず、Effect自体の破棄だけ伝播する。
                        currentCoroutineContext().ensureActive()
                        return@collectLatest
                    }
                }
                val targetTab = currentTabs.getOrNull(bounded) ?: return@collectLatest
                currentOnTabSelected(targetTab)
            }
        }
    }
}

/**
 * Pagerの選択同期で使用する移動方式を表す。
 */
internal enum class PagerMoveBehavior {
    /** 現在ページと対象ページが同一、または対象を解決できないため移動しない。 */
    None,

    /** 隣接ページへ遷移するためアニメーションする。 */
    Animate,

    /** 離れた有効ページへアニメーションなしで移動する。 */
    Immediate,
}

/**
 * 現在ページと選択先の距離からPagerの移動方式を決定する。
 */
internal fun pagerMoveBehavior(currentPage: Int, targetPage: Int, pageCount: Int): PagerMoveBehavior {
    if (pageCount <= 0 || targetPage !in 0 until pageCount) {
        return PagerMoveBehavior.None
    }
    // Pagerが古いpage indexを返しても、有効な選択先への同期は即時完了させる。
    if (currentPage !in 0 until pageCount) return PagerMoveBehavior.Immediate

    return when (abs(currentPage - targetPage)) {
        0 -> PagerMoveBehavior.None
        1 -> PagerMoveBehavior.Animate
        else -> PagerMoveBehavior.Immediate
    }
}

/**
 * Pager内部の一時的な範囲外要求に対してstable keyを生成する。
 */
internal data class PagerFallbackKey(val revision: Any, val page: Int)
