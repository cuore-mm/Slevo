package com.websarva.wings.android.slevo.ui.common.reorderable

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntRect

/**
 * 長押しメニューの表示段階を表す。
 *
 * [Preview] は pointer sequence 継続中の非操作表示、[Open] は指を離した後の操作可能表示である。
 */
enum class LongPressMenuMode {
    None,
    Preview,
    Open,
}

/**
 * ドラッグ中に保持するアイテムキーの一時的な順序を表す。
 *
 * 表示モデル自体は複製せず、開始時と現在の stable key 列だけを保持する。
 */
@Immutable
data class ReorderDraft(
    val originalOrder: List<String>,
    val currentOrder: List<String>,
)

/**
 * 長押しメニュー表示とドラッグ並び替えの UI 状態スナップショット。
 *
 * 呼び出し側の ViewModel や [LongPressReorderController] が保持し、
 * 汎用リストとオーバーレイ層へ渡して表示を同期する。
 */
@Immutable
data class LongPressReorderState<T>(
    val selectedItem: T? = null,
    val selectedItemBounds: IntRect? = null,
    val menuMode: LongPressMenuMode = LongPressMenuMode.None,
    val previewOffset: Offset = Offset.Zero,
    val reorderDraft: ReorderDraft? = null,
) {
    /** 長押しによるメニューまたはプレビューが表示中かどうか。 */
    val isInLongPressMenu: Boolean
        get() = selectedItem != null && menuMode != LongPressMenuMode.None

    /** 長押しメニューがタップ・戻る操作を受け付ける確定表示状態かどうか。 */
    val isMenuInteractive: Boolean
        get() = isInLongPressMenu && menuMode == LongPressMenuMode.Open

    /** ドラッグ並び替えドラフトが進行中かどうか。 */
    val isReordering: Boolean
        get() = reorderDraft != null

    /** 長押しメニュー表示中または並び替え中のため、親の競合ジェスチャーを止めるべきか。 */
    val isGestureLocked: Boolean
        get() = isInLongPressMenu || isReordering
}

/**
 * 指定キーを対象キーの位置へ移動した順序を返す。
 *
 * 対象が見つからない場合や同じキーの場合は、入力順序を変更せず返す。
 */
fun moveKeyBeforeTarget(
    order: List<String>,
    sourceKey: String,
    targetKey: String,
): List<String> {
    val sourceIndex = order.indexOf(sourceKey)
    val targetIndex = order.indexOf(targetKey)
    if (sourceIndex < 0 || targetIndex < 0 || sourceKey == targetKey) return order

    val updated = order.toMutableList()
    val moved = updated.removeAt(sourceIndex)
    val insertionIndex = targetIndex.coerceIn(0, updated.size)
    updated.add(insertionIndex, moved)
    return updated
}

/**
 * 最新一覧へ一時キー順を適用する。
 *
 * 消失したキーは除外し、最新一覧にだけ存在するキーは現在の相対順で末尾へ残す。
 */
fun <T> applyReorderDraft(
    items: List<T>,
    draft: ReorderDraft?,
    keyOf: (T) -> String,
): List<T> {
    if (draft == null) return items
    val byKey = items.associateBy(keyOf)
    val orderedKeys = buildList {
        draft.currentOrder.forEach { key ->
            if (key in byKey && key !in this) add(key)
        }
        items.forEach { item ->
            val key = keyOf(item)
            if (key !in this) add(key)
        }
    }
    return orderedKeys.mapNotNull(byKey::get)
}

/**
 * 長押しメニューとドラッグ並び替えの状態遷移をまとめて管理するコントローラ。
 *
 * サイドバーのように ViewModel 側へ長押し一時状態を持ち上げずに
 * 自己完結で長押しメニュー＋並び替えを使いたい画面で利用する。
 */
@Stable
class LongPressReorderController<T> {
    /** 現在の長押しメニュー・並び替え状態。 */
    var state: LongPressReorderState<T> by mutableStateOf(LongPressReorderState())
        private set

    /**
     * アイテムの長押し開始を反映し、メニュー表示状態へ遷移する。
     *
     * [reorderEnabled] が `true` の場合は指を離すまで [LongPressMenuMode.Preview] とし、
     * 無効な場合は即座に操作可能な [LongPressMenuMode.Open] へ遷移する。
     */
    fun onLongPress(
        item: T,
        bounds: IntRect,
        reorderEnabled: Boolean,
    ) {
        state = state.copy(
            selectedItem = item,
            selectedItemBounds = bounds,
            menuMode = if (reorderEnabled) LongPressMenuMode.Preview else LongPressMenuMode.Open,
            previewOffset = Offset.Zero,
        )
    }

    /** 長押し継続中の抵抗付きプレビュー移動量を更新する。 */
    fun onLongPressMoved(offset: Offset) {
        if (state.menuMode != LongPressMenuMode.Preview) return
        state = state.copy(previewOffset = offset)
    }

    /** ドラッグへ移行せず指を離したときに、メニューを操作可能な状態へ確定する。 */
    fun onLongPressReleased() {
        if (state.selectedItem == null) return
        state = state.copy(
            menuMode = LongPressMenuMode.Open,
            previewOffset = Offset.Zero,
        )
    }

    /** 長押しからドラッグ並び替えへ移行したときにドラフトを開始し、メニューを閉じる。 */
    fun onReorderStarted(
        items: List<T>,
        keyOf: (T) -> String,
    ) {
        val keys = items.map(keyOf)
        if (keys.size <= 1) return
        state = state.copy(
            selectedItem = null,
            selectedItemBounds = null,
            menuMode = LongPressMenuMode.None,
            previewOffset = Offset.Zero,
            reorderDraft = ReorderDraft(originalOrder = keys, currentOrder = keys),
        )
    }

    /** ドラッグ中にアイテム同士の位置が入れ替わったときにドラフト順序を更新する。 */
    fun onReorderMoved(
        fromKey: String,
        toKey: String,
    ) {
        val draft = state.reorderDraft ?: return
        val updatedOrder = moveKeyBeforeTarget(draft.currentOrder, fromKey, toKey)
        if (updatedOrder == draft.currentOrder) return
        state = state.copy(reorderDraft = draft.copy(currentOrder = updatedOrder))
    }

    /**
     * ドラッグ完了時にドラフトを終了し、順序が変化した場合のみ確定後のキー列を返す。
     */
    fun onReorderFinished(): List<String>? {
        val draft = state.reorderDraft
        state = state.copy(reorderDraft = null, previewOffset = Offset.Zero)
        if (draft == null || draft.currentOrder == draft.originalOrder) return null
        return draft.currentOrder
    }

    /** ドラッグや長押しがキャンセルされたときに一時状態をすべてクリアする。 */
    fun onReorderCancelled() {
        state = LongPressReorderState()
    }

    /**
     * アクセシビリティ操作で対象アイテムを前後へ 1 ステップ移動したキー列を計算する。
     *
     * 移動できない位置にある場合は `null` を返す。
     */
    fun calculateAccessibilityMove(
        items: List<T>,
        keyOf: (T) -> String,
        targetKey: String,
        delta: Int,
    ): List<String>? {
        if (delta == 0) return null
        val keys = items.map(keyOf)
        val fromIndex = keys.indexOf(targetKey)
        val toIndex = fromIndex + delta
        if (fromIndex < 0 || toIndex !in keys.indices) return null
        return moveKeyBeforeTarget(keys, targetKey, keys[toIndex])
    }

    /** 長押しメニューを閉じて通常状態へ戻す。 */
    fun dismissMenu() {
        state = state.copy(
            selectedItem = null,
            selectedItemBounds = null,
            menuMode = LongPressMenuMode.None,
            previewOffset = Offset.Zero,
        )
    }

    /**
     * 一覧データの更新に合わせて選択中アイテムを最新要素へ同期する。
     *
     * 選択中アイテムが一覧から消えていた場合はメニューを閉じる。
     */
    fun syncWithItems(
        items: List<T>,
        keyOf: (T) -> String,
    ) {
        val selected = state.selectedItem ?: return
        val selectedKey = keyOf(selected)
        val updated = items.find { keyOf(it) == selectedKey }
        if (updated == null) {
            dismissMenu()
        } else if (updated != selected) {
            state = state.copy(selectedItem = updated)
        }
    }
}

/**
 * コンポジション単位で [LongPressReorderController] を生成・保持する。
 */
@Composable
fun <T> rememberLongPressReorderController(): LongPressReorderController<T> {
    return remember { LongPressReorderController() }
}
