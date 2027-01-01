package com.websarva.wings.android.slevo.ui.tabs

import com.websarva.wings.android.slevo.ui.common.reorderable.ReorderDraft as CommonReorderDraft
import com.websarva.wings.android.slevo.ui.common.reorderable.applyReorderDraft as applyCommonReorderDraft
import com.websarva.wings.android.slevo.ui.common.reorderable.moveKeyBeforeTarget as moveCommonKeyBeforeTarget

/** タブ一覧で利用する並び替えドラフトの型エイリアス。実体は共通 reorderable パッケージで定義する。 */
typealias ReorderDraft = CommonReorderDraft

/**
 * 指定キーを対象キーの位置へ移動した順序を返す。
 */
fun moveKeyBeforeTarget(
    order: List<String>,
    sourceKey: String,
    targetKey: String,
): List<String> = moveCommonKeyBeforeTarget(order, sourceKey, targetKey)

/**
 * 最新一覧へ一時キー順を適用する。
 */
fun <T> applyReorderDraft(
    items: List<T>,
    draft: ReorderDraft?,
    keyOf: (T) -> String,
): List<T> = applyCommonReorderDraft(items, draft, keyOf)
