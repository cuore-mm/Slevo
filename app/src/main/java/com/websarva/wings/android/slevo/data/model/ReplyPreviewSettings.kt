package com.websarva.wings.android.slevo.data.model

/** 返信先と返信元のプレビューをそれぞれ表示するかを表す設定。 */
data class ReplyPreviewSettings(
    val showReplyTarget: Boolean = true,
    val showReplySource: Boolean = true,
)
