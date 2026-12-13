package com.websarva.wings.android.slevo.ui.thread.res

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.data.model.NgType
import com.websarva.wings.android.slevo.data.model.TextDisplaySettingsConstraints
import com.websarva.wings.android.slevo.ui.navigation.AppRoute
import com.websarva.wings.android.slevo.ui.thread.state.PostBodySegment
import com.websarva.wings.android.slevo.ui.thread.state.PostReplyPreviewUiState
import com.websarva.wings.android.slevo.ui.thread.state.ReplyPreviewPostUiModel
import com.websarva.wings.android.slevo.ui.thread.state.ReplyTargetCandidateStatus
import com.websarva.wings.android.slevo.ui.thread.state.ReplyTargetCandidateUiModel
import com.websarva.wings.android.slevo.ui.thread.state.ReplyTargetPreviewUiState
import com.websarva.wings.android.slevo.ui.thread.state.ReplyTargetUnavailableRange
import com.websarva.wings.android.slevo.ui.thread.state.ThreadPostUiModel
import com.websarva.wings.android.slevo.ui.util.ImageLoadFailureType

/**
 * スレッドの投稿1件をヘッダー・本文・メディア込みで表示する。
 *
 * メニューやダイアログの表示は呼び出し側へ委譲する。
 * @param modifier 余白やサイズ調整のための修飾子。
 * @param post 表示対象の投稿データ。
 * @param postNum 投稿番号。
 * @param idIndex 同一ID内の通番。
 * @param idTotal 同一IDの総数。
 * @param headerTextScale ヘッダーテキストの拡大率。
 * @param bodyTextScale 本文テキストの拡大率。
 * @param lineHeight 行間の倍率。
 * @param indentWidth インデントの実幅。
 * @param replyFromNumbers 返信元番号の一覧。
 * @param replyPreviewState 本体番号順の返信先・返信元プレビューstate。
 * @param maxPostNumber 安価参照を解決する取得済みレスの上限。
 * @param headerAction ヘッダー右端に表示する任意の操作。
 * @param hiddenHeaderStatus 投稿情報と本文を隠してヘッダーへ表示する状態文言。
 * @param isMyPost 自分の投稿かどうか。
 * @param dimmed 文字を薄く表示するかどうか。
 * @param searchQuery ハイライト対象の検索文字列。
 * @param onReplyFromClick 返信元番号のタップ時コールバック。
 * @param onReplyClick 本文内の返信番号タップ時コールバック。
 * @param onIdClick IDタップ時のコールバック。
 * @param onUrlClick URLタップ時のコールバック。
 * @param onThreadUrlClick スレッドURLタップ時のコールバック。
 * @param transitionNamespace サムネイル shared transition 用の文脈識別子。
 * @param onImageClick 画像サムネイルタップ時のコールバック（URLと同一レス内画像一覧とタップ位置と文脈識別子）。
 * @param onImageLongPress 画像サムネイル長押し時のコールバック（URLと同一レス内画像一覧）。
 * @param onImageLoadStart サムネイル読み込み開始時のコールバック。
 * @param enableSharedElement 画像サムネイルの共有トランジションを有効にするか。
 * @param onRequestMenu 投稿メニュー表示のリクエスト。
 * @param onShowTextMenu テキストメニュー表示のリクエスト。
 * @param onContentClick 本文/ヘッダーの通常タップ時のコールバック。
 * @param sharedTransitionScope 共有トランジションのスコープ。
 * @param animatedVisibilityScope アニメーション表示のスコープ。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PostItem(
    modifier: Modifier = Modifier,
    post: ThreadPostUiModel,
    postNum: Int,
    idIndex: Int,
    idTotal: Int,
    headerTextScale: Float,
    bodyTextScale: Float,
    lineHeight: Float,
    indentWidth: Dp = 0.dp,
    replyFromNumbers: List<Int> = emptyList(),
    replyPreviewState: PostReplyPreviewUiState? = null,
    maxPostNumber: Int = postNum,
    headerAction: (@Composable () -> Unit)? = null,
    hiddenHeaderStatus: String? = null,
    isMyPost: Boolean = false,
    dimmed: Boolean = false,
    searchQuery: String = "",
    onReplyFromClick: ((List<Int>) -> Unit),
    onReplyClick: ((Int) -> Unit)? = null,
    revealedReplyTargetNumbers: Set<Int> = emptySet(),
    onReplyTargetClick: ((Int) -> Unit)? = null,
    onReplyTargetNumbersClick: ((List<Int>) -> Unit)? = null,
    onReplyTargetDisclosureChange: ((Int, Boolean) -> Unit)? = null,
    onIdClick: ((String) -> Unit),
    onUrlClick: (String) -> Unit,
    onThreadUrlClick: (AppRoute.Thread) -> Unit,
    transitionNamespace: String,
    onImageClick: (String, List<String>, Int, String) -> Unit,
    onImageLongPress: (String, List<String>) -> Unit,
    imageLoadFailureByUrl: Map<String, ImageLoadFailureType> = emptyMap(),
    onImageLoadStart: (String) -> Unit = {},
    onImageLoadError: (String, ImageLoadFailureType) -> Unit = { _, _ -> },
    onImageLoadSuccess: (String) -> Unit = {},
    onImageRetry: (String) -> Unit = {},
    enableSharedElement: Boolean = true,
    onRequestMenu: (PostDialogTarget) -> Unit,
    onShowTextMenu: (String, NgType) -> Unit,
    onContentClick: (() -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    // --- 状態 ---
    val interactionState = rememberPostItemInteractionState()
    val scope = rememberCoroutineScope()
    val menuTarget = PostDialogTarget(post = post, postNum = postNum)

    // --- 表示 ---
    val bodyFontSize = MaterialTheme.typography.bodyMedium.fontSize * bodyTextScale
    val headerFontSize = MaterialTheme.typography.bodyMedium.fontSize * headerTextScale
    val sourcePreviewState = replyPreviewState?.takeIf {
        hiddenHeaderStatus == null && it.replySourcePreviews.isNotEmpty()
    }
    PostItemContainer(
        modifier = modifier,
        indentWidth = indentWidth,
        dimmed = dimmed,
        isPressed = interactionState.isContentPressed,
        scope = scope,
        onContentPressedChange = { interactionState.isContentPressed = it },
        onRequestMenu = {
            if (hiddenHeaderStatus == null) onRequestMenu(menuTarget)
        },
        showMyPostIndicator = isMyPost,
        onContentClick = if (hiddenHeaderStatus == null) onContentClick else null,
        footer = sourcePreviewState?.let { previewState ->
            {
                ReplySourcePreviews(
                    state = previewState,
                    hostNamespace = transitionNamespace,
                    headerTextScale = headerTextScale,
                    bodyTextScale = bodyTextScale,
                    lineHeightEm = lineHeight,
                    onReplyClick = { number -> onReplyClick?.invoke(number) },
                    onReplyNumbersClick = onReplyFromClick,
                    onImageClick = onImageClick,
                    onImageLongPress = onImageLongPress,
                    imageLoadFailureByUrl = imageLoadFailureByUrl,
                    onImageLoadStart = onImageLoadStart,
                    onImageLoadError = onImageLoadError,
                    onImageLoadSuccess = onImageLoadSuccess,
                    onImageRetry = onImageRetry,
                    enableSharedElement = enableSharedElement,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                )
            }
        },
    ) {
        PostItemHeader(
            uiModel = PostHeaderUiModel(
                header = post.header,
                postNum = postNum,
                idIndex = idIndex,
                idTotal = idTotal,
                replyFromNumbers = if (hiddenHeaderStatus == null) replyFromNumbers else emptyList(),
            ),
            headerTextStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = headerFontSize),
            lineHeightEm = lineHeight,
            pressedHeaderPart = interactionState.pressedHeaderPart,
            scope = scope,
            onPressedHeaderPartChange = { interactionState.pressedHeaderPart = it },
            onContentPressedChange = { interactionState.isContentPressed = it },
            onRequestMenu = { onRequestMenu(menuTarget) },
            onReplyFromClick = onReplyFromClick,
            onIdClick = onIdClick,
            onHeaderClick = if (hiddenHeaderStatus == null) onContentClick else null,
            onShowTextMenu = { text, type -> onShowTextMenu(text, type) },
            headerAction = headerAction,
            hiddenStatusLabel = hiddenHeaderStatus,
        )
        // --- Hidden NG targets compose only the header and disclosure control ---
        if (hiddenHeaderStatus == null) {
            Spacer(modifier = Modifier.height(4.dp))
            PostItemBody(
                post = post,
                bodyTextStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = bodyFontSize),
                headerTextScale = headerTextScale,
                lineHeightEm = lineHeight,
                searchQuery = searchQuery,
                pressedUrl = interactionState.pressedUrl,
                pressedReply = interactionState.pressedReply,
                scope = scope,
                onPressedUrlChange = { interactionState.pressedUrl = it },
                onPressedReplyChange = { interactionState.pressedReply = it },
                onContentPressedChange = { interactionState.isContentPressed = it },
                onRequestMenu = { onRequestMenu(menuTarget) },
                onReplyClick = onReplyClick,
                onReplyNumbersClick = onReplyFromClick,
                revealedReplyTargetNumbers = revealedReplyTargetNumbers,
                onReplyTargetClick = onReplyTargetClick,
                onReplyTargetNumbersClick = onReplyTargetNumbersClick,
                onReplyTargetDisclosureChange = onReplyTargetDisclosureChange,
                maxPostNumber = maxPostNumber,
                replyPreviewState = replyPreviewState,
                transitionNamespace = transitionNamespace,
                onImageClick = onImageClick,
                onImageLongPress = onImageLongPress,
                imageLoadFailureByUrl = imageLoadFailureByUrl,
                onImageLoadStart = onImageLoadStart,
                onImageLoadError = onImageLoadError,
                onImageLoadSuccess = onImageLoadSuccess,
                onImageRetry = onImageRetry,
                enableSharedElement = enableSharedElement,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                onUrlClick = onUrlClick,
                onThreadUrlClick = onThreadUrlClick,
                onBodyClick = onContentClick,
            )

            PostItemMedia(
                post = post,
                transitionNamespace = transitionNamespace,
                onImageClick = onImageClick,
                onImageLongPress = onImageLongPress,
                imageLoadFailureByUrl = imageLoadFailureByUrl,
                onImageLoadStart = onImageLoadStart,
                onImageLoadError = onImageLoadError,
                onImageLoadSuccess = onImageLoadSuccess,
                onImageRetry = onImageRetry,
                enableSharedElement = enableSharedElement,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(showBackground = true)
@Composable
private fun ReplyCardPreview() {
    SharedTransitionLayout {
        AnimatedVisibility(visible = true) {
            PostItem(
                post = ThreadPostUiModel(
                    header = ThreadPostUiModel.Header(
                        name = "風吹けば名無し (ｵｰﾊﾟｲW ddad-g3Sx [2001:268:98f4:c793:*])",
                        email = "sage",
                        date = "1/21(月) 15:43:45.34",
                        id = "testnanjj",
                        beLoginId = "12345",
                        beRank = "PLT(2000)",
                        beIconUrl = "https://img.5ch.net/ico/1fu.gif",
                    ),
                    body = ThreadPostUiModel.Body(
                        content = "ガチで終わった模様"
                    ),
                ),
                postNum = 1,
                idIndex = 1,
                idTotal = 1,
                headerTextScale = 0.85f,
                bodyTextScale = 1f,
                lineHeight = TextDisplaySettingsConstraints.DEFAULT_LINE_HEIGHT,
                searchQuery = "",
                isMyPost = true,
                sharedTransitionScope = this@SharedTransitionLayout,
                animatedVisibilityScope = this,
                onReplyFromClick = {},
                onReplyClick = {},
                onIdClick = {},
                onUrlClick = {},
                onThreadUrlClick = {},
                transitionNamespace = "preview-post",
                onImageClick = { _, _, _, _ -> },
                onImageLongPress = { _, _ -> },
                onRequestMenu = {},
                onShowTextMenu = { _, _ -> },
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(showBackground = true, name = "Post with reply previews")
@Composable
private fun PostItemWithReplyPreviewsPreview() {
    // --- Preview data ---
    val body = ">>8-2147483647\n返信本文の一行目\n返信本文の二行目"
    val replyTarget = ReplyTargetPreviewUiState(
        lineIndexes = listOf(0),
        lineStartOffset = 0,
        lineEndOffset = 14,
        lineBreakEndOffset = 15,
        anchorLines = listOf(">>8-2147483647"),
        candidates = listOf(
            ReplyTargetCandidateUiModel(
                postNumber = 8,
                status = ReplyTargetCandidateStatus.AVAILABLE,
                post = ReplyPreviewPostUiModel(
                    postNumber = 8,
                    name = "返信先の投稿者",
                    id = "target-id",
                    body = "返信先本文の一行目\n返信先本文の二行目",
                    imageUrls = emptyList(),
                ),
            ),
        ),
        selectedCandidate = ReplyTargetCandidateUiModel(
            postNumber = 8,
            status = ReplyTargetCandidateStatus.AVAILABLE,
            post = ReplyPreviewPostUiModel(
                postNumber = 8,
                name = "返信先の投稿者",
                id = "target-id",
                body = "返信先本文の一行目\n返信先本文の二行目",
                imageUrls = emptyList(),
            ),
        ),
        unavailableRanges = listOf(ReplyTargetUnavailableRange(9, Int.MAX_VALUE)),
    )
    val replySources = listOf(13, 14, 16).map { number ->
        ReplyPreviewPostUiModel(
            postNumber = number,
            name = "返信者$number",
            id = "source-id-$number",
            body = "返信元レス$number の本文です。",
            imageUrls = emptyList(),
        )
    }
    val replyPreviewState = PostReplyPreviewUiState(
        replyTargets = listOf(replyTarget),
        replySourcePreviews = replySources,
        replySourceNumbers = listOf(13, 14, 16, 18),
        bodySegments = listOf(
            PostBodySegment.ReplyTarget(replyTarget),
            PostBodySegment.TextRange(startOffset = 15, endOffset = body.length),
        ),
    )

    // --- Complete post rendering ---
    SharedTransitionLayout {
        AnimatedVisibility(visible = true) {
            PostItem(
                post = ThreadPostUiModel(
                    header = ThreadPostUiModel.Header(
                        name = "風吹けば名無し",
                        email = "sage",
                        date = "10/21(水) 14:32:10",
                        id = "reply-post-id",
                    ),
                    body = ThreadPostUiModel.Body(content = body),
                ),
                postNum = 12,
                idIndex = 1,
                idTotal = 1,
                headerTextScale = 0.85f,
                bodyTextScale = 1f,
                lineHeight = TextDisplaySettingsConstraints.DEFAULT_LINE_HEIGHT,
                replyFromNumbers = replyPreviewState.replySourceNumbers,
                replyPreviewState = replyPreviewState,
                maxPostNumber = 20,
                isMyPost = true,
                searchQuery = "",
                onReplyFromClick = {},
                onReplyClick = {},
                onIdClick = {},
                onUrlClick = {},
                onThreadUrlClick = {},
                transitionNamespace = "preview-post-with-replies",
                onImageClick = { _, _, _, _ -> },
                onImageLongPress = { _, _ -> },
                onRequestMenu = {},
                onShowTextMenu = { _, _ -> },
                sharedTransitionScope = this@SharedTransitionLayout,
                animatedVisibilityScope = this,
            )
        }
    }
}
