package com.websarva.wings.android.slevo.ui.thread.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.websarva.wings.android.slevo.ui.tabs.model.ThreadTabInfo
import com.websarva.wings.android.slevo.ui.thread.state.ThreadUiState
import kotlinx.coroutines.flow.StateFlow

/**
 * スレ画面の本文 Pager の連続位置から、タイトルカードの表示列を構成する。
 *
 * 表示対象は現在ページと前後ページに限定し、本文とタイトルの viewport で表示進行率が
 * 一致するページ距離で移動させる。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ThreadPagerTitleCards(
    modifier: Modifier,
    pagerState: PagerState,
    tabs: List<ThreadTabInfo>,
    getUiState: (ThreadTabInfo) -> StateFlow<ThreadUiState>,
    getActionProgress: (ThreadTabInfo) -> Float,
    overscrollOffsetPx: () -> Float = { 0f },
    titleCard: @Composable (ThreadTabInfo, ThreadUiState, Float, Modifier, () -> Unit) -> Unit,
    openTabListSheet: () -> Unit,
) {
    // --- Visible page window ---
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(MaterialTheme.shapes.largeIncreased),
    ) {
        val visiblePages = pagerTitlePageRange(
            currentPage = pagerState.currentPage,
            pageCount = tabs.size,
        )

        // --- Page-specific title cards ---
        for (page in visiblePages) {
            val tab = tabs.getOrNull(page) ?: continue
            val tabKey = tab.id.value
            key(tabKey) {
                ThreadPagerTitleCardPage(
                    page = page,
                    tab = tab,
                    pagerState = pagerState,
                    isRtl = isRtl,
                    getUiState = getUiState,
                    getActionProgress = getActionProgress,
                    overscrollOffsetPx = overscrollOffsetPx,
                    titleCard = titleCard,
                    openTabListSheet = openTabListSheet,
                )
            }
        }
    }
}

/**
 * stable key で識別された 1 タブ分のスレタイトルカードを描画する。
 *
 * タブ固有の StateFlow 購読とカード描画を同じ key グループ内へ置き、描画 window の位置が
 * 別タブへ移動しても前のタブの UiState を再利用しない。
 */
@Composable
private fun ThreadPagerTitleCardPage(
    page: Int,
    tab: ThreadTabInfo,
    pagerState: PagerState,
    isRtl: Boolean,
    getUiState: (ThreadTabInfo) -> StateFlow<ThreadUiState>,
    getActionProgress: (ThreadTabInfo) -> Float,
    overscrollOffsetPx: () -> Float,
    titleCard: @Composable (ThreadTabInfo, ThreadUiState, Float, Modifier, () -> Unit) -> Unit,
    openTabListSheet: () -> Unit,
) {
    // --- Tab-specific state ---
    val uiState by getUiState(tab).collectAsState()
    val actionProgress = getActionProgress(tab)

    // --- Card rendering ---
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val titlePageDistance = calculateTitlePageDistance(
                    titleViewportWidthPx = size.width,
                    bodyPageSizePx = pagerState.layoutInfo.pageSize,
                    bodyPageSpacingPx = pagerState.layoutInfo.pageSpacing,
                )
                val titleOverscrollOffset = calculateTitleOverscrollOffset(
                    overscrollOffsetPx = overscrollOffsetPx(),
                    titleViewportWidthPx = size.width,
                    bodyPageSizePx = pagerState.layoutInfo.pageSize,
                )
                // 本文とタイトルviewport内の表示進行率を揃えて移動させる。
                translationX =
                    pagerState.getOffsetDistanceInPages(page) * titlePageDistance *
                            (if (isRtl) -1f else 1f) + titleOverscrollOffset
            },
    ) {
        titleCard(
            tab,
            uiState,
            actionProgress,
            Modifier.fillMaxSize(),
            openTabListSheet,
        )
    }
}

/**
 * スレ画面の本文 Pager のページ進行をタイトル viewport の移動距離へ変換する。
 *
 * タイトル viewport が固定ボタン分だけ狭くても、本文のページピッチに対する表示進行率が
 * 一致するように移動距離を比例計算する。初期レイアウトで本文幅が未確定の場合は 0 を返す。
 */
internal fun calculateTitlePageDistance(
    titleViewportWidthPx: Float,
    bodyPageSizePx: Int,
    bodyPageSpacingPx: Int,
): Float {
    if (titleViewportWidthPx <= 0f || bodyPageSizePx <= 0) {
        return 0f
    }

    return titleViewportWidthPx * (bodyPageSizePx + bodyPageSpacingPx) / bodyPageSizePx
}

/**
 * スレ画面の本文境界変位をタイトル viewport の幅へ比例変換する。
 *
 * タイトルカードが本文と同じ表示進行率で境界へ追従するように、タイトル viewport 幅を
 * 本文 Pager のページ幅で割る。初期レイアウトでどちらかの幅が未確定の場合は 0 を返す。
 */
internal fun calculateTitleOverscrollOffset(
    overscrollOffsetPx: Float,
    titleViewportWidthPx: Float,
    bodyPageSizePx: Int,
): Float {
    if (titleViewportWidthPx <= 0f || bodyPageSizePx <= 0) {
        return 0f
    }

    return overscrollOffsetPx * titleViewportWidthPx / bodyPageSizePx
}

/**
 * スレ画面で現在ページ前後のタイトルカードを描画する範囲へ制限する。
 *
 * page 削除・reorder 直後に Pager が一時的な範囲外 index を返した場合は空範囲を返し、
 * 先頭ページへ暗黙に戻さない。
 */
internal fun pagerTitlePageRange(currentPage: Int, pageCount: Int): IntRange {
    if (pageCount <= 0 || currentPage !in 0 until pageCount) return IntRange.EMPTY

    return (currentPage - 1).coerceAtLeast(0)..(currentPage + 1).coerceAtMost(pageCount - 1)
}
