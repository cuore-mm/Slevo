package com.websarva.wings.android.slevo.ui.bbsroute

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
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
 * programmatic scroll、ユーザーによるページ確定通知、外部ページ移動フローを一括で処理し、
 * PendingMissing 中は表示中ページと選択通知を維持する。
 */
@Composable
internal fun <TabInfo : Any, Key : Any> SyncBbsTabPager(
    pagerState: PagerState,
    tabs: List<TabInfo>,
    displayDecision: TabDisplayDecision,
    selectedKey: Key?,
    getKey: (TabInfo) -> Key,
    animateAdjacentSelection: Boolean,
    onTabSelected: (TabInfo) -> Unit,
    animateToPageFlow: Flow<Int>?,
) {
    val selectedPage = (displayDecision as? TabDisplayDecision.Selected)?.index ?: -1
    var lastSynchronizedSelectedKey by remember { mutableStateOf(selectedKey) }

    // --- Selection synchronization ---
    LaunchedEffect(displayDecision, tabs, animateAdjacentSelection) {
        if (displayDecision is TabDisplayDecision.Selected &&
            selectedPage in tabs.indices &&
            pagerState.currentPage != selectedPage
        ) {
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
    }

    // --- Settled page notification ---
    LaunchedEffect(pagerState, tabs, displayDecision, selectedKey) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collectLatest { page ->
                // PendingMissing中は一覧の再bindによる選択callbackを抑止する。
                if (displayDecision !is TabDisplayDecision.Selected) return@collectLatest
                val settledTab = tabs.getOrNull(page) ?: return@collectLatest
                val selectedTab = tabs.getOrNull(selectedPage) ?: return@collectLatest
                // selected key起因のprogrammatic scroll中はユーザー選択として通知しない。
                if (selectedKey != lastSynchronizedSelectedKey) {
                    if (page == selectedPage) lastSynchronizedSelectedKey = selectedKey
                    return@collectLatest
                }
                if (getKey(settledTab) != getKey(selectedTab)) {
                    onTabSelected(settledTab)
                }
            }
    }

    // --- External page animation ---
    LaunchedEffect(animateToPageFlow, pagerState) {
        animateToPageFlow?.let { flow ->
            flow.collectLatest { target ->
                if (pagerState.pageCount <= 0) return@collectLatest
                val bounded = target.coerceIn(0, pagerState.pageCount - 1)
                if (bounded != pagerState.currentPage) {
                    pagerState.animateScrollToPage(bounded)
                }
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
