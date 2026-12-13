package com.websarva.wings.android.slevo.ui.thread.viewmodel

import com.websarva.wings.android.slevo.ui.thread.state.ThreadPostUiModel
import com.websarva.wings.android.slevo.data.model.ReplyPreviewSettings
import com.websarva.wings.android.slevo.ui.thread.state.PostBodySegment
import com.websarva.wings.android.slevo.ui.thread.state.ReplyTargetCandidateStatus
import com.websarva.wings.android.slevo.ui.thread.state.ReplyTargetUnavailableRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** [ThreadReplyPreviewTransformer] の返信先・返信元選択とプレビュー整形を検証するテスト。 */
@RunWith(RobolectricTestRunner::class)
class ThreadReplyPreviewTransformerTest {
    /** 自分の投稿フラグを返信元とNG返信先に反映し、他の投稿と区別する。 */
    @Test
    fun marksOwnPostsInSourceAndHiddenTargetPreviews() {
        val posts = listOf(
            post("target", "id1", "NG返信先"),
            post("host", "id2", ">>1\n本文"),
            post("own", "id3", ">>2 自分の返信"),
            post("other", "id4", ">>2 他の返信"),
        )
        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = mapOf(2 to listOf(3, 4)),
            ngPostNumbers = setOf(1),
            defaultName = "",
            myPostNumbers = setOf(1, 3),
        ).getValue(2)

        val target = result.replyTargets.single().selectedCandidate
        assertEquals(ReplyTargetCandidateStatus.NG, target?.status)
        assertEquals(true, target?.post?.isMyPost)
        assertEquals(listOf(true, false), result.replySourcePreviews.map { it.isMyPost })
        assertEquals("自分の返信", result.replySourcePreviews.first().body)
    }

    /** 返信先と返信元の設定を独立して適用し、返信先OFFでは元本文を保持する。 */
    @Test
    fun previewSettingsIndependentlyControlSourceAndTarget() {
        val content = "前文\n>>1\n後文"
        val posts = listOf(
            post("target", "id1", "返信先"),
            post("host", "id2", content),
            post("source", "id3", ">>2 返信元"),
        )
        val replyMap = mapOf(2 to listOf(3))
        fun derive(settings: ReplyPreviewSettings) = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = replyMap,
            ngPostNumbers = emptySet(),
            defaultName = "",
            settings = settings,
        )

        // --- 両方ONと、それぞれ一方だけON ---
        val both = derive(ReplyPreviewSettings()).getValue(2)
        assertEquals(1, both.replyTargets.size)
        assertEquals(listOf(3), both.replySourceNumbers)
        val sourceOnly = derive(ReplyPreviewSettings(showReplyTarget = false)).getValue(2)
        assertTrue(sourceOnly.replyTargets.isEmpty())
        assertEquals(listOf(3), sourceOnly.replySourceNumbers)
        assertEquals(listOf(PostBodySegment.TextRange(0, content.length)), sourceOnly.bodySegments)
        val targetOnly = derive(ReplyPreviewSettings(showReplySource = false)).getValue(2)
        assertEquals(1, targetOnly.replyTargets.size)
        assertTrue(targetOnly.replySourcePreviews.isEmpty())
        assertTrue(targetOnly.replySourceNumbers.isEmpty())

        // 両方OFFなら元の本文描画へフォールバックする。
        assertTrue(derive(ReplyPreviewSettings(false, false)).isEmpty())
        assertEquals(mapOf(2 to listOf(3)), replyMap)
    }

    /** 返信元・返信先のID集計はNGレスを含み、通常レスと同じ投稿順を使う。 */
    @Test
    fun derivesIdPositionAndTotalForSourceAndNgTargetPreviews() {
        // --- 同一ID、単独ID、空IDを含む投稿 ---
        val posts = listOf(
            post("name1", "shared", "先頭"),
            post("name2", "unique", "単独"),
            post("name3", "shared", "中間"),
            post("name4", "shared", "NG"),
            post("name5", "", "IDなし"),
            post("name6", "", "IDなし"),
            post("host", "host", ">>1\n本文\n>>3\n本文\n>>5"),
        )
        val ngPostNumbers = setOf(1, 4)
        val visibleReplySourceMap = deriveVisibleReplySourceMap(
            posts = posts,
            replySourceMap = mapOf(7 to listOf(1, 2, 3, 4, 5, 6)),
            ngPostNumbers = ngPostNumbers,
        )
        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = visibleReplySourceMap,
            ngPostNumbers = ngPostNumbers,
            defaultName = "",
        ).getValue(7)

        // --- 表示される返信元と、NG返信先を含む返信先 ---
        assertEquals(listOf(2, 3, 5), result.replySourcePreviews.map { it.postNumber })
        assertEquals(listOf(1 to 1, 2 to 3, 1 to 1), result.replySourcePreviews.map { it.idIndex to it.idTotal })
        val targets = result.replyTargets.map { it.selectedCandidate }
        assertEquals(ReplyTargetCandidateStatus.NG, targets[0]?.status)
        assertEquals(1 to 3, targets[0]?.post?.let { it.idIndex to it.idTotal })
        assertEquals(2 to 3, targets[1]?.post?.let { it.idIndex to it.idTotal })
        assertEquals(1 to 1, targets[2]?.post?.let { it.idIndex to it.idTotal })
    }

    /** 返信元とNG返信先の両方に、通常レスと同じ表示可能な返信数を渡す。 */
    @Test
    fun derivesVisibleReplyCountsForSourceAndNgTargetPreviews() {
        // --- 投稿とNG除外済みの返信元 ---
        val posts = (1..6).map { number ->
            post(
                name = "name$number",
                id = "id$number",
                content = if (number == 5) ">>1" else "レス$number",
            )
        }
        val ngPostNumbers = setOf(1, 4)
        val visibleReplySourceMap = deriveVisibleReplySourceMap(
            posts = posts,
            replySourceMap = mapOf(1 to listOf(2, 3, 4, 5, 6), 2 to listOf(4, 5)),
            ngPostNumbers = ngPostNumbers,
        )

        // --- 返信元・返信先の件数と0件の扱い ---
        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = visibleReplySourceMap,
            ngPostNumbers = ngPostNumbers,
            defaultName = "",
        )
        val sources = result.getValue(1).replySourcePreviews
        assertEquals(listOf(2, 3, 5), sources.map { it.postNumber })
        assertEquals(listOf(1, 0, 0), sources.map { it.replyCount })
        val target = result.getValue(5).replyTargets.single().selectedCandidate
        assertEquals(ReplyTargetCandidateStatus.NG, target?.status)
        assertEquals(4, target?.post?.replyCount)
    }

    /** 連続する安価行を一つのカードにまとめ、返信元三件の表示上限を検証する。 */
    @Test
    fun mergesConsecutiveAnchorOnlyLinesAndLimitsOldestReplies() {
        val posts = (1..6).map { number ->
            post(
                name = if (number == 2) "名無し" else "name$number",
                id = "id$number",
                content = if (number == 5) " >>1 \n >>2,3 \n>>4" else "レス$number",
            )
        }

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = mapOf(5 to listOf(2, 3, 4, 6)),
            ngPostNumbers = setOf(1, 3),
            defaultName = "名無し",
        ).getValue(5)

        val target = result.replyTargets.single()
        assertEquals(listOf(0, 1, 2), target.lineIndexes)
        assertEquals(listOf(" >>1 ", " >>2,3 ", ">>4"), target.anchorLines)
        assertEquals(2, target.selectedCandidate?.postNumber)
        assertEquals(ReplyTargetCandidateStatus.AVAILABLE, target.selectedCandidate?.status)
        assertEquals(listOf(1, 2, 3, 4), target.referencedNumbers)
        assertEquals(3, target.overflowCount)
        assertEquals(listOf(2, 4, 6), result.replySourceNumbers)
        assertEquals(listOf(2, 4, 6), result.replySourcePreviews.map { it.postNumber })
        assertEquals(emptyList<Pair<Int, Int>>(), result.bodySegments
            .filterIsInstance<PostBodySegment.TextRange>()
            .map { it.startOffset to it.endOffset })
        assertEquals(1, result.bodySegments.filterIsInstance<PostBodySegment.ReplyTarget>().size)
    }

    /** 文中参照を除外し、返信先名・本文・画像をプレビュー向けに整形する。 */
    @Test
    fun excludesInlineTextAndHidesDefaultNameAndImageUrls() {
        val posts = listOf(
            post("名無し", "id1", ">>1 text https://example.com/image.jpg tail"),
            post("custom", "id2", ">>1 ありがとう\n>>1"),
        )

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = emptySet(),
            defaultName = "<b>名無し</b>",
        ).getValue(2)

        assertEquals(listOf(1), result.replyTargets.firstOrNull()?.lineIndexes)
        assertEquals(1, result.replyTargets.size)
        assertEquals(listOf(1), result.replyTargets.firstOrNull()?.lineIndexes)
        assertEquals("", result.replyTargets.firstOrNull()?.selectedCandidate?.post?.name)
        assertEquals(">>1 text  tail", result.replyTargets.firstOrNull()?.selectedCandidate?.post?.body)
        assertEquals(listOf("https://example.com/image.jpg"), result.replyTargets.firstOrNull()?.selectedCandidate?.post?.imageUrls)
        assertNull(result.replyTargets.firstOrNull()?.selectedCandidate?.post?.id?.takeIf(String::isBlank))
    }

    /** HTML表記の名無しだけを省略し、独自名とトリップ付き名を保持する。 */
    /** 板名と同じ名前だけを省略し、独自名・トリップ付き名を保持する。 */
    @Test
    fun omitsOnlyNormalizedBoardDefaultName() {
        val posts = listOf(
            post("名無し", "id1", "target default"),
            post("独自名", "id2", "target custom"),
            post("名無し◆trip", "id3", "target trip"),
            post("host", "id4", ">>1"),
            post("host", "id5", ">>2"),
            post("host", "id6", ">>3"),
        )

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = emptySet(),
            defaultName = "<b>名無し</b>",
        )

        assertEquals("", result.getValue(4).replyTargets.firstOrNull()?.selectedCandidate?.post?.name)
        assertEquals("独自名", result.getValue(5).replyTargets.firstOrNull()?.selectedCandidate?.post?.name)
        assertEquals("名無し◆trip", result.getValue(6).replyTargets.firstOrNull()?.selectedCandidate?.post?.name)
    }

    /** 連続する安価行だけをまとめ、文中安価の行でグループを区切る。 */
    @Test
    fun groupsConsecutiveAnchorLinesAndSkipsInlineTextLine() {
        val posts = (1..10).map { number ->
            post(
                name = "name$number",
                id = "id$number",
                content = if (number == 10) {
                    " >>1 \n>>2-3\n>>4,5\n>>6 >>7\n>>8 ありがとう\n>>9"
                } else {
                    "post $number"
                },
            )
        }

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = setOf(1, 3),
            defaultName = "",
        ).getValue(10)

        assertEquals(listOf(listOf(0, 1, 2, 3), listOf(5)), result.replyTargets.map { it.lineIndexes })
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), result.replyTargets[0].referencedNumbers)
        assertEquals(2, result.replyTargets[0].selectedCandidate?.postNumber)
        assertEquals(listOf(9), result.replyTargets[1].referencedNumbers)
        assertEquals(9, result.replyTargets[1].selectedCandidate?.postNumber)
        assertEquals(2, result.bodySegments.filterIsInstance<PostBodySegment.ReplyTarget>().size)
    }

    /** 前後空白を許容した単一安価行は本文から除き、本文の前後範囲を維持する。 */
    /** 空白付き安価行を置換し、先行・後続の本文offsetを維持する。 */
    @Test
    fun singleAnchorWithWhitespaceBecomesOneInlinePreview() {
        val posts = listOf(
            post("name1", "id1", "target"),
            post("name2", "id2", "before\n  >>1  \nafter"),
        )

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = emptySet(),
            defaultName = "",
        ).getValue(2)

        assertEquals(listOf(1), result.replyTargets.firstOrNull()?.lineIndexes)
        assertEquals(1, result.replyTargets.size)
        assertEquals(listOf(0 to 6, 15 to 20), result.bodySegments
            .filterIsInstance<PostBodySegment.TextRange>()
            .map { it.startOffset to it.endOffset })
        assertEquals(1, result.bodySegments.filterIsInstance<PostBodySegment.ReplyTarget>().size)
    }

    /** 無効構文を除外し、有効な未取得番号は範囲状態として保持する。 */
    @Test
    fun doesNotCreatePreviewsForInvalidOrUnavailableAnchors() {
        val posts = listOf(post("name", "id1", ">>3-1\n>>999\n>>0"))

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = emptySet(),
            defaultName = "",
        )

        assertEquals(1, result.getValue(1).replyTargets.size)
        val target = result.getValue(1).replyTargets.single()
        assertEquals(null, target.selectedCandidate)
        assertEquals(listOf(ReplyTargetUnavailableRange(999, 999)), target.unavailableRanges)
    }

    /** 画像URLだけの行を省き、通常URL・空行・残り本文を保持する。 */
    @Test
    fun removesImageOnlyLineButPreservesTextAndNonImageUrls() {
        val posts = listOf(
            post("name", "id1", "first https://example.com/page\nhttps://example.com/a.jpg\n\nsecond"),
            post("name", "id2", ">>1"),
        )

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = emptySet(),
            defaultName = "",
        ).getValue(2).replyTargets.firstOrNull()?.selectedCandidate?.post

        assertEquals("first https://example.com/page\n\nsecond", result?.body)
        assertEquals(listOf("https://example.com/a.jpg"), result?.imageUrls)
    }

    /** 同じURLの重複を含め、画像URLだけを元の出現順で除去・収集する。 */
    /** 画像URLを全件収集し、重複を含む順序と本文除去を検証する。 */
    @Test
    fun removesEveryRecognizedImageUrlAndKeepsDuplicatesInTheImageList() {
        val imageA = "https://example.com/a.jpg"
        val imageB = "https://example.com/b.png"
        val posts = listOf(
            post("name", "id1", "first https://example.com/page\n$imageA\ntext $imageB tail $imageA\n$imageB"),
            post("name", "id2", ">>1"),
        )

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = emptySet(),
            defaultName = "",
        ).getValue(2).replyTargets.firstOrNull()?.selectedCandidate?.post

        assertEquals("first https://example.com/page\ntext  tail ", result?.body)
        assertEquals(listOf(imageA, imageB, imageA, imageB), result?.imageUrls)
    }

    /** 画像だけの本文では空行を作らず、先頭画像を含む一覧は保持する。 */
    /** 画像のみの本文から空本文行を作らず、画像一覧を保持する。 */
    @Test
    fun imageOnlyPreviewHasNoEmptyBodyLines() {
        val posts = listOf(
            post("name", "id1", "https://example.com/only.gif"),
            post("name", "id2", ">>1"),
        )

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = emptySet(),
            defaultName = "",
        ).getValue(2).replyTargets.firstOrNull()?.selectedCandidate?.post

        assertEquals("", result?.body)
        assertEquals(listOf("https://example.com/only.gif"), result?.imageUrls)
    }

    /** 複数安価がある返信元では親安価を含む全ての安価と本文を保持する。 */
    @Test
    fun preservesEveryAnchorWhenReplySourceBodyHasMultipleAnchors() {
        val sourceBody = listOf(
            ">>2 ありがとう",
            ">>2",
            ">>2,3 カンマ指定",
            ">>2-3 範囲指定",
            ">>2 https://example.com/reply.jpg",
            ">>1 別レス",
            "続き >>2\t本文",
        ).joinToString("\n")
        val posts = listOf(
            post("source", "id1", sourceBody),
            post("host", "id2", ">>1"),
            post("viewer", "id3", ">>1"),
        )

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = mapOf(2 to listOf(1)),
            ngPostNumbers = emptySet(),
            defaultName = "",
        )

        assertEquals(
            ">>2 ありがとう\n>>2\n>>2,3 カンマ指定\n>>2-3 範囲指定\n>>2 \n>>1 別レス\n続き >>2\t本文",
            result.getValue(2).replySourcePreviews.single().body,
        )
        assertEquals(
            listOf("https://example.com/reply.jpg"),
            result.getValue(2).replySourcePreviews.single().imageUrls,
        )
        assertTrue(result.getValue(3).replyTargets.firstOrNull()?.selectedCandidate?.post?.body?.contains(">>2") == true)
        assertEquals(sourceBody, posts.first().body.content)
    }

    /** 本文全体で親宛て単一安価だけのときに限り安価と空白を省略する。 */
    @Test
    fun omitsParentAnchorOnlyWhenItIsTheOnlyAnchorInReplySourceBody() {
        val cases = listOf(
            ">>2 ありがとう" to "ありがとう",
            "before\n  >>2 \nafter" to "before\nafter",
            ">>2 >>3" to ">>2 >>3",
            ">>2\n>>3" to ">>2\n>>3",
            ">>2,3" to ">>2,3",
            ">>2-3" to ">>2-3",
        )

        cases.forEach { (sourceBody, expectedReplySourceBody) ->
            val posts = listOf(
                post("source", "id1", sourceBody),
                post("host", "id2", ">>1"),
                post("viewer", "id3", ">>1"),
            )

            val result = ThreadReplyPreviewTransformer.derive(
                posts = posts,
                visibleReplySourceMap = mapOf(2 to listOf(1)),
                ngPostNumbers = emptySet(),
                defaultName = "",
            )

            assertEquals(
                expectedReplySourceBody,
                result.getValue(2).replySourcePreviews.single().body,
            )
            assertEquals(
                sourceBody,
                result.getValue(3).replyTargets.single().selectedCandidate?.post?.body,
            )
            assertEquals(sourceBody, posts.first().body.content)
        }
    }

    /** 連続する複数行の返信先を一つの候補集合にまとめ、返信元一覧を三件に制限する。 */
    @Test
    fun mergesConsecutiveTargetCandidatesWhileLimitingDisplayedSourcePreviews() {
        val posts = (1..10).map { number ->
            post("name$number", "id$number", if (number == 10) ">>1\n>>3\n>>1\n>>5" else "post$number")
        }

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = mapOf(10 to listOf(9, 8, 6, 4, 2, 2)),
            ngPostNumbers = emptySet(),
            defaultName = "",
        ).getValue(10)

        val target = result.replyTargets.single()
        assertEquals(listOf(1, 3, 5), target.referencedNumbers)
        assertEquals(1, target.selectedCandidate?.postNumber)
        assertEquals(2, target.overflowCount)
        assertEquals(listOf(2, 4, 6, 8, 9), result.replySourceNumbers)
        assertEquals(listOf(2, 4, 6), result.replySourcePreviews.map { it.postNumber })
        assertEquals(2, result.replySourceOverflowCount)
    }

    /** 返信先候補は正常、NG、未取得の優先順で行ごとに一件選択する。 */
    @Test
    fun prefersAvailableThenNgThenUnavailableCandidatesPerLine() {
        val posts = (1..6).map { number ->
            val content = when (number) {
                6 -> ">>1 >>2 >>3 >>4 >>5"
                else -> "post$number"
            }
            post("name$number", "id$number", content)
        }

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = setOf(1, 2, 4),
            defaultName = "",
        ).getValue(6).replyTargets.single()

        assertEquals(listOf(1, 2, 3, 4, 5), result.referencedNumbers)
        assertEquals(3, result.selectedCandidate?.postNumber)
        assertEquals(ReplyTargetCandidateStatus.AVAILABLE, result.selectedCandidate?.status)
        assertEquals(4, result.overflowCount)
    }

    /** 取得済み候補が全件NGなら最初のNGを選び、未取得範囲は残数から除く。 */
    @Test
    fun selectsNgBeforeUnavailableAndRetainsBothKinds() {
        val posts = listOf(
            post("name1", "id1", "target"),
            post("name2", "id2", ">>1 >>2 >>4"),
        )

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = setOf(1, 2),
            defaultName = "",
        ).getValue(2).replyTargets.single()

        assertEquals(1, result.selectedCandidate?.postNumber)
        assertEquals(ReplyTargetCandidateStatus.NG, result.selectedCandidate?.status)
        assertEquals(ReplyTargetCandidateStatus.NG, result.candidates[1].status)
        assertEquals(listOf(ReplyTargetUnavailableRange(4, 4)), result.unavailableRanges)
        assertEquals(1, result.overflowCount)
    }

    /** 正常3件とNG2件では最初の正常を選び、ほか4件を候補に含める。 */
    @Test
    fun keepsAllFiveCandidatesWhenThreeAvailableAndTwoNg() {
        val posts = (1..6).map { number ->
            post("name$number", "id$number", if (number == 6) ">>1-5" else "target$number")
        }

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = setOf(4, 5),
            defaultName = "",
        ).getValue(6).replyTargets.single()

        assertEquals(1, result.selectedCandidate?.postNumber)
        assertEquals(4, result.overflowCount)
        assertEquals(listOf(4, 5), result.candidates
            .filter { it.status == ReplyTargetCandidateStatus.NG }
            .map { it.postNumber })
    }

    /** 正常一件とNG四件のときは正常候補を表示し、NG候補を全件保持する。 */
    @Test
    fun prefersSingleAvailableCandidateOverFourNgCandidates() {
        val posts = (1..6).map { number ->
            post("name$number", "id$number", if (number == 6) ">>1-5" else "target$number")
        }

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = setOf(2, 3, 4, 5),
            defaultName = "",
        ).getValue(6).replyTargets.single()

        assertEquals(1, result.selectedCandidate?.postNumber)
        assertEquals(4, result.overflowCount)
        assertEquals(4, result.candidates.count { it.status == ReplyTargetCandidateStatus.NG })
    }

    /** 全候補がNGのときは最初のNG状態を選び、残り二件を省略数に含める。 */
    @Test
    fun selectsFirstNgWhenAllThreeCandidatesAreNg() {
        val posts = (1..4).map { number ->
            post("name$number", "id$number", if (number == 4) ">>1-3" else "target$number")
        }

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = setOf(1, 2, 3),
            defaultName = "",
        ).getValue(4).replyTargets.single()

        assertEquals(1, result.selectedCandidate?.postNumber)
        assertEquals(ReplyTargetCandidateStatus.NG, result.selectedCandidate?.status)
        assertEquals(2, result.overflowCount)
    }

    /** 未取得だけの参照は番号ごとに展開せず一つの範囲状態にする。 */
    @Test
    fun keepsOnlyUnavailableReferencesAsRanges() {
        val posts = listOf(post("host", "host-id", ">>20-22"))

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = emptySet(),
            defaultName = "",
        ).getValue(1).replyTargets.single()

        assertEquals(emptyList<Int>(), result.referencedNumbers)
        assertEquals(null, result.selectedCandidate)
        assertEquals(listOf(ReplyTargetUnavailableRange(20, 22)), result.unavailableRanges)
        assertEquals(0, result.overflowCount)
    }

    /** 未取得の重複・隣接rangeを統合し、範囲の幅に応じて候補を増やさない。 */
    @Test
    fun mergesOverlappingUnavailableRangesWithoutExpandingThem() {
        val posts = listOf(post("host", "host-id", ">>105-110 >>108-120 >>121-125 >>130"))

        val target = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = emptySet(),
            defaultName = "",
        ).getValue(1).replyTargets.single()

        assertEquals(emptyList<Int>(), target.referencedNumbers)
        assertEquals(
            listOf(
                ReplyTargetUnavailableRange(105, 125),
                ReplyTargetUnavailableRange(130, 130),
            ),
            target.unavailableRanges,
        )
    }

    /** 先頭候補が未取得でも、後続の正常候補を優先して選択する。 */
    @Test
    fun selectsAvailableCandidateAfterUnavailableFirstCandidate() {
        val posts = listOf(
            post("available", "id1", "target"),
            post("host", "host-id", ">>99 >>1"),
        )

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = emptySet(),
            defaultName = "",
        ).getValue(2).replyTargets.single()

        assertEquals(listOf(1), result.referencedNumbers)
        assertEquals(listOf(ReplyTargetUnavailableRange(99, 99)), result.unavailableRanges)
        assertEquals(1, result.selectedCandidate?.postNumber)
        assertEquals(ReplyTargetCandidateStatus.AVAILABLE, result.selectedCandidate?.status)
    }

    /** 取得済みレスだけ候補化し、未取得巨大範囲を保持して後続グループも変換する。 */
    @Test
    fun capsEachGroupIndependentlyAndProcessesFollowingGroups() {
        val posts = (1..1_005).map { number ->
            post(
                name = "name$number",
                id = "id$number",
                content = if (number == 1_005) ">>1-2147483647\n本文\n>>2" else "post$number",
            )
        }

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = emptySet(),
            defaultName = "",
        ).getValue(1_005)

        assertEquals(1_005, result.replyTargets[0].candidates.size)
        assertEquals(
            listOf(ReplyTargetUnavailableRange(1_006, Int.MAX_VALUE)),
            result.replyTargets[0].unavailableRanges,
        )
        assertEquals(listOf(2), result.replyTargets[1].referencedNumbers)
        assertEquals(2, result.bodySegments.filterIsInstance<PostBodySegment.ReplyTarget>().size)
    }

    /** 旧千件上限より後ろの取得済み正常候補も選択対象とする。 */
    @Test
    fun doesNotSelectAvailableCandidateOutsideRetainedLimit() {
        val posts = (1..1_002).map { number ->
            post("name$number", "id$number", if (number == 1_002) ">>1-1001" else "target$number")
        }

        val result = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = (1..1_000).toSet(),
            defaultName = "",
        ).getValue(1_002).replyTargets.single()

        assertEquals(1_001, result.candidates.size)
        assertEquals(emptyList<ReplyTargetUnavailableRange>(), result.unavailableRanges)
        assertEquals(1_001, result.selectedCandidate?.postNumber)
        assertEquals(ReplyTargetCandidateStatus.AVAILABLE, result.selectedCandidate?.status)
    }

    /** 連続する安価行を一つのカードへ置換し、空行・空白行を挟んでもまとめる。 */
    @Test
    fun replacesConsecutiveAndBlankSeparatedAnchorLinesAsOneCard() {
        val cases = listOf(
            ">>1\nbody" to (listOf(0) to "[target]body"),
            "before\n>>1\nafter" to (listOf(1) to "before[target]after"),
            "before\n>>1" to (listOf(1) to "before[target]"),
            ">>1\n>>2\nbody" to (listOf(0, 1) to "[target]body"),
            "before\n\n>>1\n\nafter" to (listOf(2) to "before\n\n[target]\nafter"),
            ">>1\n\n   \n>>2\nbody" to (listOf(0, 3) to "[target]body"),
            "body\n>>1\n \n>>2\nbody2" to (listOf(1, 3) to "body[target]body2"),
        )

        cases.forEach { (content, expected) ->
            val (expectedLineIndexes, expectedRenderedContent) = expected
            val posts = listOf(
                post("target1", "id1", "target one"),
                post("target2", "id2", "target two"),
                post("host", "host-id", content),
            )
            val state = ThreadReplyPreviewTransformer.derive(
                posts = posts,
                visibleReplySourceMap = emptyMap(),
                ngPostNumbers = emptySet(),
                defaultName = "",
            ).getValue(3)
            val renderedContent = state.bodySegments.joinToString(separator = "") { segment ->
                when (segment) {
                    is PostBodySegment.TextRange -> content.substring(segment.startOffset, segment.endOffset)
                    is PostBodySegment.ReplyTarget -> "[target]"
                }
            }

            assertEquals(listOf(expectedLineIndexes), state.replyTargets.map { it.lineIndexes })
            assertEquals(expectedRenderedContent, renderedContent)
        }
    }

    /** 文中・不正安価は通常本文に残り、対象行だけをカードへ置換する。 */
    @Test
    fun preservesInlineAndInvalidAnchorOffsetsAroundTargetLine() {
        val content = "before >>1 inline\n>>0\n>>2\nend"
        val posts = listOf(
            post("target1", "id1", "target one"),
            post("target2", "id2", "target two"),
            post("host", "host-id", content),
        )

        val state = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = emptySet(),
            defaultName = "",
        ).getValue(3)
        val textRanges = state.bodySegments.filterIsInstance<PostBodySegment.TextRange>()

        assertEquals(listOf(listOf(2)), state.replyTargets.map { it.lineIndexes })
        assertEquals(listOf("before >>1 inline\n>>0", "end"), textRanges.map {
            content.substring(it.startOffset, it.endOffset)
        })
    }

    /** 空行を挟んだ二つの安価行を一つのカードにまとめ、後続本文を維持する。 */
    @Test
    fun mergesTwoBlankSeparatedAnchorLinesIntoOneCard() {
        val content = ">>12\n\n>>15\nメッセージ"
        val posts = (1..16).map { number ->
            post("name$number", "id$number", if (number == 16) content else "target$number")
        }

        val state = ThreadReplyPreviewTransformer.derive(
            posts = posts,
            visibleReplySourceMap = emptyMap(),
            ngPostNumbers = emptySet(),
            defaultName = "",
        ).getValue(16)

        val target = state.replyTargets.single()
        assertEquals(listOf(0, 2), target.lineIndexes)
        assertEquals(listOf(12, 15), target.referencedNumbers)
        assertEquals(12, target.selectedCandidate?.postNumber)
        assertEquals(1, target.overflowCount)
        val renderedContent = state.bodySegments.joinToString(separator = "") { segment ->
            when (segment) {
                is PostBodySegment.TextRange -> content.substring(segment.startOffset, segment.endOffset)
                is PostBodySegment.ReplyTarget -> "[target]"
            }
        }
        assertEquals("[target]メッセージ", renderedContent)
    }

    private fun post(name: String, id: String, content: String) = ThreadPostUiModel(
        header = ThreadPostUiModel.Header(name = name, email = "", date = "", id = id),
        body = ThreadPostUiModel.Body(content = content),
    )
}
