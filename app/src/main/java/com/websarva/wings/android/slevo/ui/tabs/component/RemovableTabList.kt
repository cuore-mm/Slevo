package com.websarva.wings.android.slevo.ui.tabs.component

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.websarva.wings.android.slevo.ui.common.reorderable.ReorderableList
import sh.calvin.reorderable.DragGestureDetector

/**
 * タブ一覧の削除アニメーション・並び替え付きリスト表示を共通化するラッパー。
 *
 * 実体のリスト制御は汎用の [ReorderableList] に委譲し、タブ一覧固有の寸法・アニメーション定数と
 * 削除コールバックの呼び出し形式を適合させる。
 */
@Composable
internal fun <T> RemovableTabList(
    modifier: Modifier = Modifier,
    tabItems: List<T>,
    keyOf: (T) -> String,
    contentPadding: PaddingValues,
    listState: LazyListState = rememberLazyListState(),
    verticalSpacing: Dp = TabListLayoutDefaults.listItemSpacing,
    removalDurationMillis: Int = TabListAnimationDefaults.ITEM_REMOVAL_MILLIS,
    removingKeys: Set<String> = emptySet(),
    onRemoveConfirmed: (T) -> Unit,
    userScrollEnabled: Boolean = true,
    reorderEnabled: Boolean = false,
    onReorderStarted: (T) -> Unit = {},
    onReorderMoved: (from: T, to: T) -> Unit = { _, _ -> },
    onReorderFinished: (T) -> Unit = {},
    onReorderCancelled: (T) -> Unit = {},
    itemContent: @Composable (
        item: T,
        isRemoving: Boolean,
        requestRemove: () -> Unit,
        isDragging: Boolean,
        reorderHandle: (DragGestureDetector) -> Modifier,
        onReorderFinished: () -> Unit,
        onReorderCancelled: () -> Unit,
    ) -> Unit,
) {
    val collapseMillis = (removalDurationMillis - TabListAnimationDefaults.ITEM_COLLAPSE_DELAY_MILLIS)
        .coerceAtLeast(0)
    ReorderableList(
        items = tabItems,
        keyOf = keyOf,
        modifier = modifier,
        listState = listState,
        contentPadding = contentPadding,
        verticalSpacing = verticalSpacing,
        removingKeys = removingKeys,
        removalFadeOutMillis = TabListAnimationDefaults.ITEM_FADE_OUT_MILLIS,
        removalCollapseDelayMillis = TabListAnimationDefaults.ITEM_COLLAPSE_DELAY_MILLIS,
        removalCollapseMillis = collapseMillis,
        userScrollEnabled = userScrollEnabled,
        reorderEnabled = reorderEnabled,
        reorderAutoScrollThreshold = TabListLayoutDefaults.reorderAutoScrollThreshold,
        showScrollbar = true,
        scrollbarBottomInset = TabListLayoutDefaults.scrollbarBottomInset,
        onReorderStarted = onReorderStarted,
        onReorderMoved = onReorderMoved,
        onReorderFinished = onReorderFinished,
        onReorderCancelled = onReorderCancelled,
    ) { item, isRemoving, isDragging ->
        itemContent(
            item,
            isRemoving,
            {
                if (!isRemoving) {
                    onRemoveConfirmed(item)
                }
            },
            isDragging,
            reorderHandle,
            this.onReorderFinished,
            this.onReorderCancelled,
        )
    }
}
