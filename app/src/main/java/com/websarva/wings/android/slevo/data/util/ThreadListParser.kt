package com.websarva.wings.android.slevo.data.util

import androidx.core.text.HtmlCompat
import com.websarva.wings.android.slevo.data.model.ThreadDate
import com.websarva.wings.android.slevo.data.model.ThreadInfo
import slevo.parseSubjects

object ThreadListParser {
    /** 共通の掲載順でAndroidのタイトル表記と勢い・日時を持つスレ一覧を作る。 */
    fun parseSubjectTxt(text: String): List<ThreadInfo> {
        val currentUnixTime = System.currentTimeMillis() / 1000
        return parseSubjects(text) { HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_LEGACY).toString() }
            .map { subject ->
                val derived = ThreadInfoDerivedCalculator.calculate(subject.key, subject.count, currentUnixTime)
                ThreadInfo(
                    title = subject.title,
                    key = subject.key,
                    resCount = subject.count,
                    date = derived.date,
                    momentum = derived.momentum,
                )
            }
    }

    /**
     * スレッドキーからスレ作成日を計算する。
     *
     * 既存コードからの呼び出し互換のため残す。内部では
     * [ThreadInfoDerivedCalculator.calculateDate] に委譲する。
     */
    fun calculateThreadDate(threadKey: String): ThreadDate {
        return ThreadInfoDerivedCalculator.calculateDate(threadKey)
    }
}
