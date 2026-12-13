package com.websarva.wings.android.slevo.ui.thread.viewmodel

import androidx.core.text.HtmlCompat
import com.websarva.wings.android.slevo.data.util.ReplyAnchorParser
import com.websarva.wings.android.slevo.data.model.ReplyPreviewSettings
import com.websarva.wings.android.slevo.ui.thread.state.PostReplyPreviewUiState
import com.websarva.wings.android.slevo.ui.thread.state.PostBodySegment
import com.websarva.wings.android.slevo.ui.thread.state.ReplyPreviewPostUiModel
import com.websarva.wings.android.slevo.ui.thread.state.ReplyTargetCandidateStatus
import com.websarva.wings.android.slevo.ui.thread.state.ReplyTargetCandidateUiModel
import com.websarva.wings.android.slevo.ui.thread.state.ReplyTargetPreviewUiState
import com.websarva.wings.android.slevo.ui.thread.state.ReplyTargetUnavailableRange
import com.websarva.wings.android.slevo.ui.thread.state.ThreadPostUiModel
import com.websarva.wings.android.slevo.ui.util.extractImageUrls
import com.websarva.wings.android.slevo.ui.util.extractImageUrlSpans
import com.websarva.wings.android.slevo.ui.util.removeImageUrls

/** 通常の番号順投稿一覧から返信プレビュー用の不変表示データを導出する。 */
internal object ThreadReplyPreviewTransformer {
    private val singleAnchorRegex = Regex(">>\\d+")

    /** 行ごとの返信先候補とNG除外済み返信元最大三件を投稿番号別に作成する。 */
    fun derive(
        posts: List<ThreadPostUiModel>,
        visibleReplySourceMap: Map<Int, List<Int>>,
        ngPostNumbers: Set<Int>,
        defaultName: String,
        settings: ReplyPreviewSettings = ReplyPreviewSettings(),
        myPostNumbers: Set<Int> = emptySet(),
    ): Map<Int, PostReplyPreviewUiState> {
        // 両方が無効なら本文を分割せず、プレビューも生成しない。
        if (!settings.showReplyTarget && !settings.showReplySource) return emptyMap()
        val previewByNumber = mutableMapOf<Int, ReplyPreviewPostUiModel>()
        val replySourcePreviewByHost = mutableMapOf<Pair<Int, Int>, ReplyPreviewPostUiModel>()
        // 通常レスと同じ投稿順・NG適用前の集計を用いる。
        val (idCountMap, idIndexList) = deriveThreadIdStats(posts)

        /** レス番号に対応するプレビューを再利用し、必要な場合だけNGレスも含める。 */
        fun preview(number: Int, includeNg: Boolean = false): ReplyPreviewPostUiModel? {
            if (!includeNg && number in ngPostNumbers) return null
            return previewByNumber.getOrPut(number) {
                // 未取得レスはプレビューを作成しない。
                val post = posts.getOrNull(number - 1) ?: return null
                // 通常レスと同じ表示用逆引きマップからNG除外済みの返信数を取得する。
                post.toReplyPreview(
                    number = number,
                    defaultName = defaultName,
                    replyCount = visibleReplySourceMap[number]?.size ?: 0,
                    idIndex = idIndexList.getOrElse(number - 1) { 1 },
                    idTotal = if (post.header.id.isBlank()) 1 else idCountMap[post.header.id] ?: 1,
                    isMyPost = number in myPostNumbers,
                )
            }
        }

        /** 親レス番号に応じて単一安価を除いた返信元プレビューを返す。 */
        fun replySourcePreview(number: Int, hostNumber: Int): ReplyPreviewPostUiModel? {
            val basePreview = preview(number) ?: return null
            return replySourcePreviewByHost.getOrPut(number to hostNumber) {
                basePreview.copy(body = removeReplySourceAnchor(basePreview.body, hostNumber))
            }
        }

        // --- Reply-target selection and source candidate normalization ---
        return posts.mapIndexedNotNull { index, post ->
            val postNumber = index + 1
            val contentLines = if (settings.showReplyTarget) splitContentLines(post.body.content) else emptyList()
            val anchorGroups = groupAnchorOnlyLines(contentLines, posts.size)
            val replyTargets = anchorGroups.map { group ->
                val references = ReplyAnchorParser.extractReplyTargetReferences(
                    content = group.anchorText,
                    maxPostNumber = posts.size,
                )
                val candidates = references.numbers.map { number ->
                    val targetPost = posts.getOrNull(number - 1)
                    val status = when {
                        targetPost == null -> ReplyTargetCandidateStatus.UNAVAILABLE
                        number in ngPostNumbers -> ReplyTargetCandidateStatus.NG
                        else -> ReplyTargetCandidateStatus.AVAILABLE
                    }
                    ReplyTargetCandidateUiModel(
                        postNumber = number,
                        status = status,
                        post = targetPost?.let { preview(number, includeNg = status == ReplyTargetCandidateStatus.NG) },
                    )
                }
                // 取得済み候補では正常を優先し、すべてNGなら最初のNGを選ぶ。
                val selectedCandidate = candidates.firstOrNull {
                    it.status == ReplyTargetCandidateStatus.AVAILABLE
                } ?: candidates.firstOrNull { it.status == ReplyTargetCandidateStatus.NG }
                ReplyTargetPreviewUiState(
                    lineIndexes = group.lines.map { it.index },
                    lineStartOffset = group.lines.first().startOffset,
                    lineEndOffset = group.lines.last().endOffset,
                    lineBreakEndOffset = group.lines.last().lineBreakEndOffset,
                    anchorLines = group.lines.map { it.text },
                    candidates = candidates,
                    selectedCandidate = selectedCandidate,
                    unavailableRanges = references.unavailableRanges.map { range ->
                        ReplyTargetUnavailableRange(
                            firstPostNumber = range.first,
                            lastPostNumber = range.last,
                        )
                    },
                )
            }

            val replyNumbers = if (settings.showReplySource) {
                visibleReplySourceMap[postNumber].orEmpty()
                    .asSequence()
                    .filter { it in 1..posts.size && it !in ngPostNumbers }
                    .distinct()
                    .sorted()
                    .toList()
            } else {
                emptyList()
            }
            val replyPreviews = replyNumbers.take(MAX_REPLY_PREVIEWS)
                .mapNotNull { number -> replySourcePreview(number, postNumber) }
            // --- Original-offset body segments and immutable row state ---
            val bodySegments = if (replyTargets.isEmpty()) {
                listOf(PostBodySegment.TextRange(0, post.body.content.length))
            } else {
                buildBodySegments(post.body.content, replyTargets)
            }
            if (replyTargets.isEmpty() && replyPreviews.isEmpty()) {
                null
            } else {
                postNumber to PostReplyPreviewUiState(
                    replyTargets = replyTargets,
                    replySourcePreviews = replyPreviews,
                    replySourceNumbers = replyNumbers,
                    bodySegments = bodySegments,
                )
            }
        }.toMap()
    }

    /** 一行の非空内容がすべて有効な安価tokenと空白で構成されるか判定する。 */
    private fun isAnchorOnlyLine(line: String): Boolean {
        val tokens = ReplyAnchorParser.parseAnchors(line)
        if (tokens.isEmpty()) return false
        var cursor = 0
        tokens.forEach { token ->
            if (line.substring(cursor, token.start).any { !it.isWhitespace() }) return false
            cursor = token.end
        }
        return line.substring(cursor).all(Char::isWhitespace)
    }

    /**
     * 安価だけの行を、空行・空白行を挟んで連続する単位でまとめる。
     *
     * 通常本文の行が現れた時点でグループを区切る。
     */
    private fun groupAnchorOnlyLines(
        lines: List<ContentLine>,
        maxPostNumber: Int,
    ): List<AnchorOnlyGroup> {
        val groups = mutableListOf<AnchorOnlyGroup>()
        var currentLines = mutableListOf<ContentLine>()

        // 現在のグループを確定し、次の安価行から新しいグループを開始する。
        fun flush() {
            if (currentLines.isNotEmpty()) {
                groups += AnchorOnlyGroup(currentLines)
                currentLines = mutableListOf()
            }
        }

        lines.forEach { line ->
            when {
                isAnchorOnlyLine(line.text) -> {
                    val references = ReplyAnchorParser.extractReplyTargetReferences(
                        content = line.text,
                        maxPostNumber = maxPostNumber,
                    )
                    // Guard: 有効な取得済み番号も未取得範囲もない行は対象にしない。
                    if (references.numbers.isNotEmpty() || references.unavailableRanges.isNotEmpty()) {
                        currentLines += line
                    } else {
                        flush()
                    }
                }

                // 空行・空白行は直前のグループを閉じず、後続の安価行を同じカードへまとめる。
                line.text.isBlank() -> Unit
                else -> flush()
            }
        }
        flush()
        return groups
    }

    /** 本文を改行単位に分け、改行を含む元offsetを保持する。 */
    private fun splitContentLines(content: String): List<ContentLine> {
        val lines = mutableListOf<ContentLine>()
        var startOffset = 0
        var lineIndex = 0
        while (startOffset <= content.length) {
            val newlineOffset = content.indexOf('\n', startOffset)
            val endOffset = if (newlineOffset == -1) content.length else newlineOffset
            lines += ContentLine(
                index = lineIndex,
                text = content.substring(startOffset, endOffset),
                startOffset = startOffset,
                endOffset = endOffset,
                lineBreakEndOffset = if (newlineOffset == -1) endOffset else newlineOffset + 1,
            )
            if (newlineOffset == -1) break
            startOffset = newlineOffset + 1
            lineIndex++
        }
        return lines
    }

    /** 対象グループをそれぞれ置換し、通常本文のoffset順を維持する。 */
    private fun buildBodySegments(
        content: String,
        targetPreviews: List<ReplyTargetPreviewUiState>,
    ): List<PostBodySegment> = buildList {
        var cursor = 0
        targetPreviews.forEach { targetPreview ->
            val previousLineIsBlank = targetPreview.lineStartOffset > 0 &&
                previousLineText(content, targetPreview.lineStartOffset).isBlank()
            val prefixEnd = when {
                targetPreview.lineStartOffset == 0 -> cursor
                previousLineIsBlank -> targetPreview.lineStartOffset
                else -> (targetPreview.lineStartOffset - 1).coerceAtLeast(cursor)
            }
            if (prefixEnd > cursor) {
                add(PostBodySegment.TextRange(startOffset = cursor, endOffset = prefixEnd))
            }
            add(PostBodySegment.ReplyTarget(targetPreview))
            cursor = targetPreview.lineBreakEndOffset
        }
        if (cursor < content.length) {
            add(PostBodySegment.TextRange(cursor, content.length))
        }
    }

    /** 指定offset直前の行内容を返す。 */
    private fun previousLineText(content: String, lineStartOffset: Int): String {
        val previousLineEnd = lineStartOffset - 1
        val previousLineStart = content.lastIndexOf('\n', previousLineEnd - 1) + 1
        return content.substring(previousLineStart, previousLineEnd)
    }

    /** レス本文から画像URLを除き、プレビュー用の名前・本文・画像一覧を作る。 */
    private fun ThreadPostUiModel.toReplyPreview(
        number: Int,
        defaultName: String,
        replyCount: Int,
        idIndex: Int,
        idTotal: Int,
        isMyPost: Boolean,
    ): ReplyPreviewPostUiModel {
        val images = extractImageUrls(body.content)
        val previewBody = splitContentLines(body.content).mapNotNull { line ->
            val hadImage = extractImageUrlSpans(line.text).isNotEmpty()
            val text = removeImageUrls(line.text)
            if (hadImage && text.isBlank()) null else text
        }.joinToString("\n")
        val normalizedDefaultName = normalizeName(defaultName)
        val normalizedPostName = normalizeName(header.name)
        return ReplyPreviewPostUiModel(
            postNumber = number,
            name = if (normalizedDefaultName.isNotEmpty() && normalizedPostName == normalizedDefaultName) {
                ""
            } else {
                header.name
            },
            id = header.id,
            body = previewBody,
            imageUrls = images,
            replyCount = replyCount,
            idIndex = idIndex,
            idTotal = idTotal,
            isMyPost = isMyPost,
        )
    }

    /** 本文全体で唯一の親番号への単一安価だけを除き、安価だけの行を省く。 */
    private fun removeReplySourceAnchor(body: String, hostNumber: Int): String {
        val anchors = ReplyAnchorParser.parseAnchors(body)
        // Guard: 複数の返信対象から一部だけを消すと、残った安価だけへの返信に見える。
        if (anchors.size != 1) return body

        val anchor = anchors.single()
        val range = anchor.ranges.singleOrNull()
        // Guard: 親番号への単一指定以外は返信対象を示す情報として残す。
        if (
            !singleAnchorRegex.matches(anchor.rawText) ||
            range == null ||
            range.first != hostNumber ||
            range.last != hostNumber
        ) {
            return body
        }

        return splitContentLines(body).mapNotNull { line ->
            val (text, removedAnchor) = removeReplySourceAnchorFromLine(line.text, hostNumber)
            if (removedAnchor && text.isBlank()) null else text
        }.joinToString("\n")
    }

    /** 一行から親番号への単一安価を除き、除去の有無と残りの文字列を返す。 */
    private fun removeReplySourceAnchorFromLine(line: String, hostNumber: Int): Pair<String, Boolean> {
        val tokens = ReplyAnchorParser.parseAnchors(line)
        if (tokens.isEmpty()) return line to false

        val result = StringBuilder(line.length)
        var cursor = 0
        var removedAnchor = false
        tokens.forEach { token ->
            val range = token.ranges.singleOrNull()
            val isSingleNumber = singleAnchorRegex.matches(token.rawText) &&
                range != null && range.first == hostNumber && range.last == hostNumber
            if (!isSingleNumber) return@forEach

            result.append(line, cursor, token.start)
            cursor = token.end
            while (cursor < line.length && line[cursor].isWhitespace()) cursor++
            removedAnchor = true
        }
        if (!removedAnchor) return line to false

        result.append(line, cursor, line.length)
        return result.toString() to true
    }

    /** DAT由来の名前と板設定名をHTML表示文字列に正規化して比較する。 */
    private fun normalizeName(name: String): String = HtmlCompat
        .fromHtml(name, HtmlCompat.FROM_HTML_MODE_LEGACY)
        .toString()
        .trim()

    /** 行の本文とoffset範囲を保持する。 */
    private data class ContentLine(
        val index: Int,
        val text: String,
        val startOffset: Int,
        val endOffset: Int,
        val lineBreakEndOffset: Int,
    )

    /** 空行・空白行を挟んで連続する安価だけの行を、一つの返信先カードの対象としてまとめる。 */
    private data class AnchorOnlyGroup(
        val lines: List<ContentLine>,
    ) {
        /** グループ全体の安価をまとめて解析するための、行を改行で連結した本文。 */
        val anchorText: String = lines.joinToString("\n") { it.text }
    }

    private const val MAX_REPLY_PREVIEWS = 3
}
