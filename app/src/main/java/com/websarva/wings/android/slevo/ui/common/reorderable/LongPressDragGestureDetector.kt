package com.websarva.wings.android.slevo.ui.common.reorderable

import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntRect
import com.websarva.wings.android.slevo.BuildConfig
import com.websarva.wings.android.slevo.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import sh.calvin.reorderable.DragGestureDetector

private const val REORDER_LOG_TAG = "ReorderGesture"
private const val REORDER_TOUCH_SLOP_MULTIPLIER = 3.0f
private const val PREVIEW_MOVEMENT_RESISTANCE = 0.25f

/** 長押し並び替えアイテム共通のアニメーション定数。 */
object LongPressReorderDefaults {
    const val DRAG_HANDOFF_MILLIS: Int = 200
    const val DRAGGING_ALPHA_MILLIS: Int = 120
    const val DRAGGING_ITEM_ALPHA: Float = 0.80f
    const val FLOATING_SCALE: Float = 1.04f
    const val FLOATING_SCALE_MILLIS: Int = 220
    const val FLOATING_SCALE_RESTORE_MILLIS: Int = 180
    const val DIM_OVERLAY_ALPHA: Float = 0.30f
    const val DIM_OVERLAY_MILLIS: Int = 200
}

/** Debug build でだけ並び替えジェスチャーの診断メッセージを Logcat へ出力する。 */
internal fun logReorderGesture(message: () -> String) {
    if (BuildConfig.DEBUG) {
        try {
            Log.d(REORDER_LOG_TAG, message())
        } catch (_: RuntimeException) {
            // JVM unit test の Android SDK stub では Log.d が未実装のため無視する。
        }
    }
}

/**
 * 長押し時にメニューを表示し、追加の touch slop 後に reorder drag へ移行する検出器。
 *
 * 長押し前の移動は消費せず、親のスクロールや横スワイプ判定へ委譲する。
 */
class LongPressDragGestureDetector(
    private val onLongPress: () -> Unit,
    private val onLongPressMoved: (Offset) -> Unit,
    private val onDragThresholdActivated: (Offset) -> Unit,
    private val onLongPressReleased: () -> Unit,
    private val onDragFinished: () -> Unit,
    private val onDragCancelled: () -> Unit,
) : DragGestureDetector {

    /**
     * Pointer sequence を長押し、追加 slop、drag、終了の順に処理する。
     *
     * 長押し成立前は親の gesture へ譲り、成立後は UP または cancel まで Main pass で所有する。
     */
    override suspend fun PointerInputScope.detect(
        onDragStart: (Offset) -> Unit,
        onDragEnd: () -> Unit,
        onDragCancel: () -> Unit,
        onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
    ) {
        var longPressStarted = false
        try {
            awaitEachGesture {
                // --- Long press detection ---
                val down = awaitFirstDown(requireUnconsumed = false)
                val longPress = awaitLongPressOrCancellation(down.id)
                    ?: run {
                        logReorderGesture { "LONG_PRESS_ABORT id=${down.id}" }
                        return@awaitEachGesture
                    }

                // 長押し成立後はメニューを表示し、通常 click をキャンセルする。
                longPress.consume()
                longPressStarted = true
                logReorderGesture { "LONG_PRESS id=${longPress.id} pos=${longPress.position}" }
                onLongPress()

                // --- Post-long-press ownership ---
                var accumulatedMovement = Offset.Zero
                var dragStarted = false
                val touchSlop = viewConfiguration.touchSlop * REORDER_TOUCH_SLOP_MULTIPLIER

                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.find { it.id == longPress.id }
                    if (change == null) {
                        // Pointer 消失は通常の UP とは区別し、reorder をキャンセルする。
                        logReorderGesture { "POINTER_MISSING id=${longPress.id}" }
                        onDragCancel()
                        onDragCancelled()
                        longPressStarted = false
                        return@awaitEachGesture
                    }

                    if (!change.pressed) {
                        // Main pass で UP を消費し、drag 前は MenuOpen、drag 後は正常終了にする。
                        logReorderGesture { "UP id=${change.id} dragStarted=$dragStarted" }
                        change.consume()
                        if (dragStarted) {
                            logReorderGesture { "DRAG_END id=${change.id}" }
                            onDragEnd()
                            onDragFinished()
                        } else {
                            logReorderGesture { "MENU_OPEN id=${change.id}" }
                            onLongPressReleased()
                        }
                        longPressStarted = false
                        return@awaitEachGesture
                    }

                    val delta = change.positionChangeIgnoreConsumed()
                    change.consume()
                    if (dragStarted) {
                        // LongPress 成立後は他 handler の consume 状態に関係なく reorder を継続する。
                        onDrag(change, delta)
                        continue
                    }

                    // --- Drag threshold evaluation ---
                    accumulatedMovement += delta
                    val distance = accumulatedMovement.getDistance()
                    if (distance > touchSlop) {
                        dragStarted = true
                        // 論理 drag は全量を Reorderable へ渡し、描画側だけ handoff で補間する。
                        val handoffOffset = accumulatedMovement * (PREVIEW_MOVEMENT_RESISTANCE - 1f)
                        onDragThresholdActivated(handoffOffset)
                        onDragStart(change.position)
                        // 閾値到達時は累積量全体を渡し、抵抗位置から連続的に指へ追従させる。
                        onDrag(change, accumulatedMovement)
                    } else {
                        // 閾値までは移動量を圧縮し、メニュープレビューへだけ反映する。
                        onLongPressMoved(accumulatedMovement * PREVIEW_MOVEMENT_RESISTANCE)
                    }
                }
            }
        } catch (cancellation: CancellationException) {
            if (longPressStarted) {
                // Composition 破棄中も保持中の Preview/draft を残さず、Reorderable へ cancel を通知する。
                logReorderGesture { "COROUTINE_CANCEL longPressStarted=$longPressStarted" }
                onDragCancel()
                onDragCancelled()
            }
            throw cancellation
        }
    }
}

/**
 * 抵抗付きプレビューからドラッグ描画への補間オフセットを保持する状態ホルダー。
 *
 * `TabListCard` のように独自のカード構造を持つ行でも描画ハンドオフを再利用できるよう独立させている。
 */
@Stable
class LongPressDragHandoffState(
    private val coroutineScope: CoroutineScope,
) {
    private val offsetAnimatable = Animatable(Offset.Zero, Offset.VectorConverter)
    private var handoffAnimationJob: Job? = null

    /** 現在の描画補間オフセット。 */
    val offset: Offset
        get() = offsetAnimatable.value

    /**
     * 抵抗付き Preview の残差を設定し、アイテムの描画位置だけを指へ補間する。
     */
    fun animateHandoff(handoffOffset: Offset) {
        handoffAnimationJob?.cancel()
        handoffAnimationJob = coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            offsetAnimatable.snapTo(handoffOffset)
            offsetAnimatable.animateTo(
                targetValue = Offset.Zero,
                animationSpec = tween(
                    durationMillis = LongPressReorderDefaults.DRAG_HANDOFF_MILLIS,
                    easing = LinearOutSlowInEasing,
                ),
            )
        }
    }

    /**
     * ドラッグ終了時の描画 handoff を停止し、settle animation と重ならないよう 0 へ戻す。
     */
    fun reset() {
        handoffAnimationJob?.cancel()
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            offsetAnimatable.snapTo(Offset.Zero)
        }
    }
}

/**
 * [LongPressDragHandoffState] をコンポジション内で生成・保持する。
 */
@Composable
fun rememberLongPressDragHandoffState(): LongPressDragHandoffState {
    val coroutineScope = rememberCoroutineScope()
    return remember(coroutineScope) { LongPressDragHandoffState(coroutineScope) }
}

/**
 * 長押しメニュー表示とそのままドラッグ並び替えに対応する汎用アイテムコンテナ。
 *
 * ウィンドウ座標計測、長押し→ドラッグ検出、ハプティクス、抵抗ハンドオフ補間、
 * 長押しプレビュー中の元行非表示、ドラッグ中透過、アクセシビリティ移動操作を一括で提供する。
 */
@Composable
fun LongPressReorderItem(
    onClick: () -> Unit,
    onLongPress: (IntRect) -> Unit,
    onLongPressMoved: (Offset) -> Unit,
    onLongPressReleased: () -> Unit,
    isHiddenForPreview: Boolean,
    isDragging: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    reorderHandle: ((DragGestureDetector) -> Modifier)? = null,
    onReorderFinished: () -> Unit = {},
    onReorderCancelled: () -> Unit = {},
    onMoveUp: (() -> Boolean)? = null,
    onMoveDown: (() -> Boolean)? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable (itemGestureModifier: Modifier) -> Unit,
) {
    // --- Bounds and handoff state ---
    var itemBounds by remember { mutableStateOf(IntRect.Zero) }
    val handoffState = rememberLongPressDragHandoffState()
    val hapticFeedback = LocalHapticFeedback.current
    val isScaled = isHiddenForPreview || isDragging
    val selectionScale by animateFloatAsState(
        targetValue = if (isScaled) LongPressReorderDefaults.FLOATING_SCALE else 1f,
        animationSpec = tween(
            durationMillis = if (isScaled) {
                LongPressReorderDefaults.FLOATING_SCALE_MILLIS
            } else {
                LongPressReorderDefaults.FLOATING_SCALE_RESTORE_MILLIS
            },
        ),
        label = "longPressReorderSelectionScale",
    )
    val draggingAlpha by animateFloatAsState(
        targetValue = if (isDragging) LongPressReorderDefaults.DRAGGING_ITEM_ALPHA else 1f,
        animationSpec = tween(durationMillis = LongPressReorderDefaults.DRAGGING_ALPHA_MILLIS),
        label = "longPressReorderDraggingAlpha",
    )

    // Keep pointer node callbacks fresh across recompositions during long-press / drag.
    val currentBounds = rememberUpdatedState(itemBounds)
    val currentOnLongPress = rememberUpdatedState(onLongPress)
    val currentOnLongPressMoved = rememberUpdatedState(onLongPressMoved)
    val currentOnLongPressReleased = rememberUpdatedState(onLongPressReleased)
    val currentOnReorderFinished = rememberUpdatedState(onReorderFinished)
    val currentOnReorderCancelled = rememberUpdatedState(onReorderCancelled)

    // --- Gesture and accessibility modifiers ---
    val detector = remember(reorderHandle != null, handoffState, hapticFeedback) {
        if (reorderHandle != null) {
            LongPressDragGestureDetector(
                onLongPress = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    currentOnLongPress.value(currentBounds.value)
                },
                onLongPressMoved = { offset -> currentOnLongPressMoved.value(offset) },
                onDragThresholdActivated = { handoffOffset ->
                    hapticFeedback.performHapticFeedback(
                        HapticFeedbackType.GestureThresholdActivate,
                    )
                    handoffState.animateHandoff(handoffOffset)
                },
                onLongPressReleased = { currentOnLongPressReleased.value() },
                onDragFinished = {
                    handoffState.reset()
                    currentOnReorderFinished.value()
                },
                onDragCancelled = {
                    handoffState.reset()
                    currentOnReorderCancelled.value()
                },
            )
        } else {
            null
        }
    }

    val moveUpLabel = stringResource(R.string.tab_move_up)
    val moveDownLabel = stringResource(R.string.tab_move_down)
    val accessibilityModifier = if (onMoveUp != null || onMoveDown != null) {
        Modifier.semantics {
            customActions = buildList {
                onMoveUp?.let { add(CustomAccessibilityAction(moveUpLabel, it)) }
                onMoveDown?.let { add(CustomAccessibilityAction(moveDownLabel, it)) }
            }
        }
    } else {
        Modifier
    }

    val gestureModifier = if (detector != null && reorderHandle != null) {
        Modifier
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .then(reorderHandle(detector))
            .then(accessibilityModifier)
    } else {
        Modifier
            .combinedClickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress(itemBounds)
                },
            )
            .then(accessibilityModifier)
    }

    // --- Layout ---
    Box(
        modifier = modifier
            .graphicsLayer {
                // 拡大と handoff オフセットを外側へ置き、alpha layer による境界クリップを避ける。
                translationX = handoffState.offset.x
                translationY = handoffState.offset.y
                scaleX = selectionScale
                scaleY = selectionScale
                transformOrigin = TransformOrigin.Center
            },
    ) {
        Box(
            modifier = Modifier
                .onGloballyPositioned { coordinates ->
                    val bounds = coordinates.boundsInWindow()
                    itemBounds = IntRect(
                        left = bounds.left.toInt(),
                        top = bounds.top.toInt(),
                        right = bounds.right.toInt(),
                        bottom = bounds.bottom.toInt(),
                    )
                }
                .graphicsLayer {
                    alpha = if (isHiddenForPreview) 0f else draggingAlpha
                },
        ) {
            content(gestureModifier)
        }
    }
}
