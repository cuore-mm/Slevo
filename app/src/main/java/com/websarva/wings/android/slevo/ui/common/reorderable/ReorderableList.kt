package com.websarva.wings.android.slevo.ui.common.reorderable

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.ui.common.SlevoLazyColumnScrollbar
import sh.calvin.reorderable.DragGestureDetector
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import kotlin.math.roundToInt

/**
 * [ReorderableList] の各行へ渡される並び替えハンドルとライフサイクル通知のスコープ。
 */
@Stable
class ReorderableListItemScope internal constructor(
    val reorderHandle: (DragGestureDetector) -> Modifier,
    val onReorderFinished: () -> Unit,
    val onReorderCancelled: () -> Unit,
)

/**
 * ドラッグ並び替えと任意の削除縮小アニメーションに対応する汎用 `LazyColumn` ラッパー。
 *
 * `headerContent` / `footerContent` が存在しても並び替え対象のキー解決がズレないよう、
 * `LazyListItemInfo.key` ベースで移動元・移動先を特定する。
 */
@Composable
fun <T> ReorderableList(
    items: List<T>,
    keyOf: (T) -> String,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalSpacing: Dp = 0.dp,
    removingKeys: Set<String> = emptySet(),
    removalFadeOutMillis: Int = DEFAULT_REMOVAL_FADE_OUT_MILLIS,
    removalCollapseDelayMillis: Int = DEFAULT_REMOVAL_COLLAPSE_DELAY_MILLIS,
    removalCollapseMillis: Int = DEFAULT_REMOVAL_COLLAPSE_MILLIS,
    userScrollEnabled: Boolean = true,
    reorderEnabled: Boolean = false,
    reorderAutoScrollThreshold: Dp = DEFAULT_REORDER_AUTO_SCROLL_THRESHOLD,
    showScrollbar: Boolean = true,
    scrollbarBottomInset: Dp = 0.dp,
    headerContent: (LazyListScope.() -> Unit)? = null,
    footerContent: (LazyListScope.() -> Unit)? = null,
    onReorderStarted: (T) -> Unit = {},
    onReorderMoved: (from: T, to: T) -> Unit = { _, _ -> },
    onReorderFinished: (T) -> Unit = {},
    onReorderCancelled: (T) -> Unit = {},
    itemContent: @Composable ReorderableListItemScope.(
        item: T,
        isRemoving: Boolean,
        isDragging: Boolean,
    ) -> Unit,
) {
    // --- Reorder state ---
    val contentPaddingTop = contentPadding.calculateTopPadding()
    val contentPaddingBottom = contentPadding.calculateBottomPadding()
    val reorderScrollThresholdPadding = remember(
        contentPaddingTop,
        contentPaddingBottom,
        reorderAutoScrollThreshold,
    ) {
        PaddingValues(
            // 判定帯の内側境界を、実際にアイテムが表示される領域の境界へ合わせる。
            top = (contentPaddingTop - reorderAutoScrollThreshold).coerceAtLeast(0.dp),
            bottom = (contentPaddingBottom - reorderAutoScrollThreshold).coerceAtLeast(0.dp),
        )
    }
    val reorderableState = rememberReorderableLazyListState(
        lazyListState = listState,
        scrollThresholdPadding = reorderScrollThresholdPadding,
        scrollThreshold = reorderAutoScrollThreshold,
    ) { from, to ->
        val fromKey = from.key as? String
        val toKey = to.key as? String
        val fromItem = fromKey?.let { key -> items.find { keyOf(it) == key } }
        val toItem = toKey?.let { key -> items.find { keyOf(it) == key } }
        logReorderGesture {
            "REORDERABLE_MOVE fromKey=$fromKey toKey=$toKey " +
                "fromFound=${fromItem != null} toFound=${toItem != null}"
        }
        if (fromItem != null && toItem != null) {
            onReorderMoved(fromItem, toItem)
        }
    }
    val reorderPlacementSpec: FiniteAnimationSpec<IntOffset>? = if (
        reorderEnabled && removingKeys.isEmpty()
    ) {
        spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        )
    } else {
        null
    }

    // --- List layout ---
    Box(modifier = modifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(contentPadding),
            contentPadding = contentPadding,
            userScrollEnabled = userScrollEnabled,
        ) {
            headerContent?.invoke(this)

            itemsIndexed(items, key = { _, item -> keyOf(item) }) { index, item ->
                val itemKey = keyOf(item)
                val isRemoving = itemKey in removingKeys
                val hasVisibleItemAfter = verticalSpacing > 0.dp &&
                    items.drop(index + 1).any { keyOf(it) !in removingKeys }

                // --- Removal animation ---
                val removalHeightFraction by animateFloatAsState(
                    targetValue = if (isRemoving) 0f else 1f,
                    animationSpec = tween(
                        durationMillis = removalCollapseMillis,
                        delayMillis = removalCollapseDelayMillis,
                        easing = FastOutLinearInEasing,
                    ),
                    label = "reorderableItemRemovalHeight",
                )
                val removalAlpha by animateFloatAsState(
                    targetValue = if (isRemoving) 0f else 1f,
                    animationSpec = tween(
                        durationMillis = removalFadeOutMillis,
                        easing = LinearEasing,
                    ),
                    label = "reorderableItemRemovalAlpha",
                )
                val removalModifier = if (isRemoving || removalHeightFraction < 1f || removalAlpha < 1f) {
                    Modifier
                        .graphicsLayer { alpha = removalAlpha }
                        .then(if (isRemoving) Modifier.clipToBounds() else Modifier)
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            // LazyColumn の主軸 constraint は無限になり得るため、実測高を縮小する。
                            val animatedHeight = (placeable.height * removalHeightFraction)
                                .roundToInt()
                                .coerceIn(constraints.minHeight, constraints.maxHeight)
                            layout(placeable.width, animatedHeight) {
                                placeable.placeRelative(
                                    x = 0,
                                    y = (animatedHeight - placeable.height) / 2,
                                )
                            }
                        }
                } else {
                    Modifier
                }

                ReorderableItem(
                    state = reorderableState,
                    key = itemKey,
                    enabled = reorderEnabled && !isRemoving,
                    animateItemModifier = Modifier.animateItem(
                        fadeInSpec = tween(removalCollapseDelayMillis + removalCollapseMillis),
                        fadeOutSpec = null,
                        placementSpec = reorderPlacementSpec,
                    ),
                ) { isDragging ->
                    val itemScope = ReorderableListItemScope(
                        reorderHandle = { detector ->
                            Modifier.draggableHandle(
                                enabled = reorderEnabled && !isRemoving,
                                dragGestureDetector = detector,
                                onDragStarted = {
                                    logReorderGesture { "REORDERABLE_STARTED key=$itemKey" }
                                    onReorderStarted(item)
                                },
                            )
                        },
                        onReorderFinished = {
                            logReorderGesture { "REORDERABLE_FINISHED key=$itemKey" }
                            onReorderFinished(item)
                        },
                        onReorderCancelled = {
                            logReorderGesture { "REORDERABLE_CANCELLED key=$itemKey" }
                            onReorderCancelled(item)
                        },
                    )

                    Column(modifier = removalModifier) {
                        itemScope.itemContent(item, isRemoving, isDragging)
                        if (hasVisibleItemAfter) {
                            Spacer(modifier = Modifier.height(verticalSpacing))
                        }
                    }
                }
            }

            footerContent?.invoke(this)
        }

        if (showScrollbar) {
            SlevoLazyColumnScrollbar(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = contentPaddingTop,
                        bottom = (contentPaddingBottom - scrollbarBottomInset).coerceAtLeast(0.dp),
                    ),
                state = listState,
                enabled = items.size > 1,
            ) {}
        }
    }
}

private val DEFAULT_REORDER_AUTO_SCROLL_THRESHOLD = 48.dp
private const val DEFAULT_REMOVAL_FADE_OUT_MILLIS = 100
private const val DEFAULT_REMOVAL_COLLAPSE_DELAY_MILLIS = 40
private const val DEFAULT_REMOVAL_COLLAPSE_MILLIS = 160
