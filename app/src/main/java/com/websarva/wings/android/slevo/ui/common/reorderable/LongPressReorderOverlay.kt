package com.websarva.wings.android.slevo.ui.common.reorderable

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.ui.common.AnchoredOverlayMenu
import com.websarva.wings.android.slevo.ui.common.AnchoredOverlayMenuItem
import com.websarva.wings.android.slevo.ui.common.HorizontalAnchorAlignment
import com.websarva.wings.android.slevo.ui.common.VerticalAnchorAlignment
import com.websarva.wings.android.slevo.ui.theme.SlevoTheme
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt

/**
 * 長押し選択中のオーバーレイ層を描画する汎用 Composable。
 *
 * 暗幕（dim overlay）、浮き上がりプレビュー（1.04 倍スケール＋抵抗オフセット）、
 * アンカードアクションメニュー、[BackHandler] を一箇所に集約する。
 */
@Composable
fun <T> LongPressReorderOverlay(
    selectedItem: T?,
    anchorBoundsInWindow: IntRect?,
    menuMode: LongPressMenuMode,
    previewOffset: Offset,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    isBackHandlerEnabled: Boolean = true,
    horizontalAlignment: HorizontalAnchorAlignment = HorizontalAnchorAlignment.Start,
    verticalAlignment: VerticalAnchorAlignment = VerticalAnchorAlignment.Auto,
    verticalSpacing: Dp = 8.dp,
    dimExtraEndWidth: Dp = 0.dp,
    floatingItemContent: @Composable (T) -> Unit,
    menuContent: @Composable ColumnScope.(T) -> Unit,
) {
    // --- Floating preview scale ---
    val isShowing = selectedItem != null && menuMode != LongPressMenuMode.None
    val isInteractive = isShowing && menuMode == LongPressMenuMode.Open
    val floatingScale = remember { Animatable(1f) }

    LaunchedEffect(isShowing) {
        if (isShowing) {
            floatingScale.snapTo(1f)
            floatingScale.animateTo(
                targetValue = LongPressReorderDefaults.FLOATING_SCALE,
                animationSpec = tween(durationMillis = LongPressReorderDefaults.FLOATING_SCALE_MILLIS),
            )
        } else {
            floatingScale.snapTo(1f)
        }
    }

    val boxWindowOffset = remember { mutableStateOf(IntOffset.Zero) }
    val previewOffsetInPixels = IntOffset(
        x = previewOffset.x.roundToInt(),
        y = previewOffset.y.roundToInt(),
    )
    // メニュー退出アニメーション中に項目が消えないよう直前の選択要素を保持する。
    val retainedItem = remember { mutableStateOf<T?>(null) }
    if (selectedItem != null) {
        retainedItem.value = selectedItem
    }

    // --- Overlay container ---
    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                val pos = coordinates.positionInWindow()
                boxWindowOffset.value = IntOffset(pos.x.toInt(), pos.y.toInt())
            },
    ) {
        // --- Dim overlay ---
        val dimAlpha by animateFloatAsState(
            targetValue = if (isShowing) LongPressReorderDefaults.DIM_OVERLAY_ALPHA else 0f,
            animationSpec = tween(durationMillis = LongPressReorderDefaults.DIM_OVERLAY_MILLIS),
            label = "longPressReorderDimAlpha",
        )
        if (isShowing || dimAlpha > 0f) {
            val dimColor = Color.Black.copy(alpha = dimAlpha)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        // WideNavigationRail 等の末尾予約余白まで暗幕を途切れなく伸ばす。
                        drawRect(
                            color = dimColor,
                            topLeft = Offset.Zero,
                            size = Size(
                                width = size.width + dimExtraEndWidth.toPx(),
                                height = size.height,
                            ),
                        )
                    }
                    .clickable(enabled = isInteractive) { onDismiss() },
            )
        }

        // --- Floating preview ---
        val density = LocalDensity.current
        if (selectedItem != null && menuMode != LongPressMenuMode.None && anchorBoundsInWindow != null) {
            val localLeft = anchorBoundsInWindow.left - boxWindowOffset.value.x
            val localTop = anchorBoundsInWindow.top - boxWindowOffset.value.y
            val itemWidthPx = anchorBoundsInWindow.right - anchorBoundsInWindow.left
            Box(
                modifier = Modifier
                    .width(with(density) { itemWidthPx.toDp() })
                    .offset {
                        IntOffset(
                            x = localLeft + previewOffsetInPixels.x,
                            y = localTop + previewOffsetInPixels.y,
                        )
                    }
                    .graphicsLayer {
                        scaleX = floatingScale.value
                        scaleY = floatingScale.value
                        transformOrigin = TransformOrigin.Center
                    }
                    .clickable { /* 選択中プレビューのタップでは解除しない */ },
            ) {
                floatingItemContent(selectedItem)
            }
        }

        // --- Anchored menu ---
        AnchoredOverlayMenu(
            expanded = isShowing,
            anchorBoundsInWindow = anchorBoundsInWindow,
            hazeState = hazeState,
            horizontalAlignment = horizontalAlignment,
            verticalAlignment = verticalAlignment,
            verticalSpacing = verticalSpacing,
            focusable = isInteractive,
            dismissOnBackPress = isInteractive,
            dismissOnClickOutside = isInteractive,
            onDismissRequest = onDismiss,
        ) {
            val menuTarget = selectedItem ?: retainedItem.value
            if (menuTarget != null) {
                menuContent(menuTarget)
            }
        }
    }

    // --- Back handler ---
    if (isInteractive && isBackHandlerEnabled) {
        BackHandler { onDismiss() }
    }
}

/**
 * 長押しメニュー表示からそのままドラッグ並び替えまでを 1 つで完結させる汎用リスト。
 *
 * 呼び出し側は行の見た目（[itemContent]）、長押しメニュー項目（[menuContent]）、
 * 並び替え確定コールバック（[onReorderCommit]）を渡すだけで利用できる。
 * オーバーレイを画面全体などリスト外へ重ねたい場合は、[controller] と [renderOverlay] を使って
 * [LongPressReorderOverlay] を親側で配置できる。
 */
@Composable
fun <T> LongPressReorderableList(
    items: List<T>,
    keyOf: (T) -> String,
    onItemClick: (T) -> Unit,
    onReorderCommit: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    controller: LongPressReorderController<T> = rememberLongPressReorderController(),
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalSpacing: Dp = 0.dp,
    removingKeys: Set<String> = emptySet(),
    reorderEnabled: Boolean = true,
    showScrollbar: Boolean = true,
    scrollbarBottomInset: Dp = 0.dp,
    renderOverlay: Boolean = true,
    isBackHandlerEnabled: Boolean = true,
    hazeState: HazeState? = null,
    headerContent: (LazyListScope.() -> Unit)? = null,
    footerContent: (LazyListScope.() -> Unit)? = null,
    floatingItemContent: (@Composable (T) -> Unit)? = null,
    menuContent: @Composable ColumnScope.(item: T, dismiss: () -> Unit) -> Unit,
    itemContent: @Composable (item: T, isDragging: Boolean, gestureModifier: Modifier) -> Unit,
) {
    // --- State synchronization ---
    LaunchedEffect(items) {
        controller.syncWithItems(items, keyOf)
    }

    val state = controller.state
    val displayedItems = applyReorderDraft(items, state.reorderDraft, keyOf)
    val selectedKey = state.selectedItem?.let(keyOf)

    // --- Layout ---
    Box(modifier = modifier) {
        ReorderableList(
            items = displayedItems,
            keyOf = keyOf,
            modifier = Modifier.fillMaxSize(),
            listState = listState,
            contentPadding = contentPadding,
            verticalSpacing = verticalSpacing,
            removingKeys = removingKeys,
            userScrollEnabled = !state.isInLongPressMenu,
            reorderEnabled = reorderEnabled,
            showScrollbar = showScrollbar,
            scrollbarBottomInset = scrollbarBottomInset,
            headerContent = headerContent,
            footerContent = footerContent,
            onReorderStarted = { controller.onReorderStarted(displayedItems, keyOf) },
            onReorderMoved = { from, to ->
                controller.onReorderMoved(keyOf(from), keyOf(to))
            },
            onReorderFinished = {
                controller.onReorderFinished()?.let(onReorderCommit)
            },
            onReorderCancelled = { controller.onReorderCancelled() },
        ) { item, isRemoving, isDragging ->
            val itemKey = keyOf(item)
            val isHiddenForPreview = state.isInLongPressMenu && selectedKey == itemKey
            val canReorderItem = reorderEnabled && !isRemoving && displayedItems.size > 1
            LongPressReorderItem(
                onClick = {
                    if (!isRemoving) onItemClick(item)
                },
                onLongPress = { bounds ->
                    if (!isRemoving) {
                        controller.onLongPress(
                            item = item,
                            bounds = bounds,
                            reorderEnabled = canReorderItem,
                        )
                    }
                },
                onLongPressMoved = controller::onLongPressMoved,
                onLongPressReleased = controller::onLongPressReleased,
                isHiddenForPreview = isHiddenForPreview,
                isDragging = isDragging,
                enabled = !isRemoving,
                reorderHandle = reorderHandle.takeIf { canReorderItem },
                onReorderFinished = onReorderFinished,
                onReorderCancelled = onReorderCancelled,
                onMoveUp = if (canReorderItem) {
                    {
                        val moved = controller.calculateAccessibilityMove(
                            items = displayedItems,
                            keyOf = keyOf,
                            targetKey = itemKey,
                            delta = -1,
                        )
                        if (moved != null) {
                            onReorderCommit(moved)
                            true
                        } else {
                            false
                        }
                    }
                } else {
                    null
                },
                onMoveDown = if (canReorderItem) {
                    {
                        val moved = controller.calculateAccessibilityMove(
                            items = displayedItems,
                            keyOf = keyOf,
                            targetKey = itemKey,
                            delta = 1,
                        )
                        if (moved != null) {
                            onReorderCommit(moved)
                            true
                        } else {
                            false
                        }
                    }
                } else {
                    null
                },
            ) { gestureModifier ->
                itemContent(item, isDragging, gestureModifier)
            }
        }

        if (renderOverlay) {
            LongPressReorderOverlay(
                selectedItem = state.selectedItem,
                anchorBoundsInWindow = state.selectedItemBounds,
                menuMode = state.menuMode,
                previewOffset = state.previewOffset,
                onDismiss = controller::dismissMenu,
                hazeState = hazeState,
                isBackHandlerEnabled = isBackHandlerEnabled,
                floatingItemContent = { item ->
                    if (floatingItemContent != null) {
                        floatingItemContent(item)
                    } else {
                        itemContent(item, false, Modifier)
                    }
                },
                menuContent = { item ->
                    menuContent(item, controller::dismissMenu)
                },
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LongPressReorderableListPreview() {
    SlevoTheme {
        val sampleItems = listOf("なんでも実況G", "ニュー速(嫌儲)", "スマホアプリ")
        LongPressReorderableList(
            items = sampleItems,
            keyOf = { it },
            onItemClick = {},
            onReorderCommit = {},
            contentPadding = PaddingValues(12.dp),
            verticalSpacing = 8.dp,
            menuContent = { _, dismiss ->
                AnchoredOverlayMenuItem(text = "詳細", onClick = dismiss)
                AnchoredOverlayMenuItem(
                    text = "閉じる",
                    textColor = MaterialTheme.colorScheme.error,
                    onClick = dismiss,
                )
            },
        ) { title, _, gestureModifier ->
            Surface(
                modifier = gestureModifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(text = title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "5ch.net",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
