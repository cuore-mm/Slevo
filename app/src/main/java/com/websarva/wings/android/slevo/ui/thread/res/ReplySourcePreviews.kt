package com.websarva.wings.android.slevo.ui.thread.res

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.R
import com.websarva.wings.android.slevo.data.model.TextDisplaySettingsConstraints
import com.websarva.wings.android.slevo.ui.common.transition.ImageReplyPreviewType
import com.websarva.wings.android.slevo.ui.theme.SlevoTheme
import com.websarva.wings.android.slevo.ui.thread.state.PostReplyPreviewUiState
import com.websarva.wings.android.slevo.ui.thread.state.ReplyPreviewPostUiModel
import com.websarva.wings.android.slevo.ui.util.ImageLoadFailureType

/** 本文・通常画像の後に見出しなしの返信元プレビューと省略操作を表示する。 */
@Composable
internal fun ReplySourcePreviews(
    state: PostReplyPreviewUiState,
    hostNamespace: String,
    headerTextScale: Float,
    bodyTextScale: Float,
    lineHeightEm: Float,
    onReplyClick: (Int) -> Unit,
    onReplyNumbersClick: (List<Int>) -> Unit,
    onImageClick: (String, List<String>, Int, String) -> Unit,
    onImageLongPress: (String, List<String>) -> Unit,
    imageLoadFailureByUrl: Map<String, ImageLoadFailureType>,
    onImageLoadStart: (String) -> Unit,
    onImageLoadError: (String, ImageLoadFailureType) -> Unit,
    onImageLoadSuccess: (String) -> Unit,
    onImageRetry: (String) -> Unit,
    enableSharedElement: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    // Guard: 返信元がなければ余白や区切り線も表示しない。
    if (state.replySourcePreviews.isEmpty()) return
    val railColor = MaterialTheme.colorScheme.outlineVariant
    val myPostRailColor = replyPreviewOwnPostIndicatorColor(MaterialTheme.colorScheme.primary)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        // --- Oldest visible previews ---
        state.replySourcePreviews.forEach { preview ->
            val previewRailColor = if (preview.isMyPost) myPostRailColor else railColor
            ReplyPreviewPostContent(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val strokeWidth = 2.dp.toPx()
                        // 線の端はリップルの角から内側に収め、表示内容の余白は変えない。
                        drawLine(
                            previewRailColor,
                            Offset(strokeWidth / 2, 4.dp.toPx()),
                            Offset(strokeWidth / 2, size.height - 4.dp.toPx()),
                            strokeWidth,
                        )
                    }
                    .testTag("reply-preview-source-rail-${preview.postNumber}")
                    .clip(MaterialTheme.shapes.medium),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = 8.dp,
                    end = POST_ITEM_HORIZONTAL_PADDING,
                    bottom = 8.dp,
                ),
                post = preview,
                hostNamespace = hostNamespace,
                previewType = ImageReplyPreviewType.REPLY_SOURCE,
                onHide = null,
                headerTextScale = headerTextScale,
                bodyTextScale = bodyTextScale,
                lineHeightEm = lineHeightEm,
                onOpenPost = { onReplyClick(preview.postNumber) },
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
        // --- Overflow action ---
        val footerState = state.replySourceFooterState
        if (footerState != null) {
            val description = stringResource(
                R.string.reply_preview_open_source_list,
                state.replySourceNumbers.size,
            )
            Box(
                modifier = Modifier.fillMaxWidth().testTag("reply-preview-source-footer-container"),
                contentAlignment = Alignment.CenterEnd,
            ) {
                ReplyPreviewFooterContent(
                    state = footerState,
                    arrowNextToCount = true,
                    modifier = Modifier
                        .testTag("reply-preview-source-footer")
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = description,
                            onClick = { onReplyNumbersClick(state.replySourceNumbers) },
                        )
                        .semantics { contentDescription = description }
                        .heightIn(min = 32.dp)
                        .padding(
                            start = 12.dp,
                            top = 8.dp,
                            end = POST_ITEM_HORIZONTAL_PADDING,
                            bottom = 8.dp,
                        ),
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PostReplyPreviewsPreview() {
    SlevoTheme {
        SharedTransitionLayout(modifier = Modifier.padding(16.dp)) {
            AnimatedVisibility(visible = true) {
                ReplySourcePreviews(
                    state = PostReplyPreviewUiState(
                        replySourcePreviews = listOf(
                            ReplyPreviewPostUiModel(2, "名前", "abc123", "返信本文", emptyList(), isMyPost = true),
                            ReplyPreviewPostUiModel(
                                4,
                                "名前",
                                "abc123",
                                "次の返信本文",
                                emptyList()
                            ),
                            ReplyPreviewPostUiModel(6, "", "xyz789", "もう一件", emptyList()),
                        ),
                        replySourceNumbers = listOf(2, 4, 6, 8, 10),
                    ),
                    hostNamespace = "thread-post-12",
                    headerTextScale = 1f,
                    bodyTextScale = 1f,
                    lineHeightEm = TextDisplaySettingsConstraints.DEFAULT_LINE_HEIGHT,
                    onReplyClick = {},
                    onReplyNumbersClick = {},
                    onImageClick = { _, _, _, _ -> },
                    onImageLongPress = { _, _ -> },
                    imageLoadFailureByUrl = emptyMap(),
                    onImageLoadStart = {},
                    onImageLoadError = { _, _ -> },
                    onImageLoadSuccess = {},
                    onImageRetry = {},
                    enableSharedElement = true,
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this,
                )
            }
        }
    }
}
