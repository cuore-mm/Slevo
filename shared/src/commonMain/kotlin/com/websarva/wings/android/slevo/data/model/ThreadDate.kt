package com.websarva.wings.android.slevo.data.model

/** 掲示板のスレッド作成日時を日本時間で保持する。 */
data class ThreadDate(
    val year: Int,
    val month: Int,
    val day: Int,
    val hour: Int,
    val minute: Int,
    val dayOfWeek: String // 曜日の日本語表記
)
