package com.websarva.wings.android.slevo.ui.thread.res

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.websarva.wings.android.slevo.R
import com.websarva.wings.android.slevo.data.model.TextDisplaySettingsConstraints
import com.websarva.wings.android.slevo.ui.common.ImageThumbnail
import com.websarva.wings.android.slevo.ui.common.transition.ImageReplyPreviewType
import com.websarva.wings.android.slevo.ui.common.transition.ImageSharedTransitionKeyFactory
import com.websarva.wings.android.slevo.ui.theme.SlevoTheme
import com.websarva.wings.android.slevo.ui.theme.idColor
import com.websarva.wings.android.slevo.ui.theme.replyCountColor
import com.websarva.wings.android.slevo.ui.thread.state.ReplyPreviewFooterUiState
import com.websarva.wings.android.slevo.ui.thread.state.ReplyPreviewPostUiModel
import com.websarva.wings.android.slevo.ui.thread.state.ReplyTargetUnavailableRange
import com.websarva.wings.android.slevo.ui.thread.state.replyPreviewFooterState
import com.websarva.wings.android.slevo.ui.util.ImageLoadFailureType
import com.websarva.wings.android.slevo.ui.util.ImageLoadProgressRegistry
import com.websarva.wings.android.slevo.ui.util.ImageLoadProgressState

private val REPLY_PREVIEW_CONTENT_HORIZONTAL_PADDING = 12.dp
private val REPLY_PREVIEW_CONTENT_VERTICAL_PADDING = 8.dp
private const val REPLY_PREVIEW_ACCENT_ALPHA = 0.8f

/** 自分の投稿を示すプレビューのライン色をテキストと同じ濃さにする。 */
internal fun replyPreviewOwnPostIndicatorColor(primary: Color): Color =
    primary.copy(alpha = REPLY_PREVIEW_ACCENT_ALPHA)

/** 返信先の投稿と未取得範囲を状態に応じてカード内に表示する。 */
@Composable
internal fun ReplyTargetPreviewCard(
    modifier: Modifier = Modifier,
    post: ReplyPreviewPostUiModel?,
    hostNamespace: String,
    overflowCount: Int = 0,
    overflowNumbers: List<Int> = emptyList(),
    unavailableRanges: List<ReplyTargetUnavailableRange> = emptyList(),
    footerState: ReplyPreviewFooterUiState? =
        replyPreviewFooterState(overflowCount, overflowNumbers, unavailableRanges),
    onHide: (() -> Unit)? = null,
    isNgHidden: Boolean = false,
    onReveal: (() -> Unit)? = null,
    headerTextScale: Float,
    bodyTextScale: Float,
    lineHeightEm: Float,
    onOpenPost: () -> Unit,
    onOpenOverflow: (List<Int>) -> Unit,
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
    // --- Reply-target card surface ---
    val myPostIndicatorColor = replyPreviewOwnPostIndicatorColor(MaterialTheme.colorScheme.primary)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("reply-preview-target-${post?.postNumber ?: "unavailable"}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            // --- State-specific header and post content ---
            // 未取得の投稿にはヘッダーや本文を表示しない。
            if (post != null) {
                ReplyPreviewPostContent(
                    modifier = Modifier
                        .drawWithContent {
                            drawContent()
                            // NG非表示中も自分の投稿ラインを維持する。
                            if (post.isMyPost) {
                                drawRect(
                                    color = myPostIndicatorColor,
                                    size = Size(MY_POST_INDICATOR_WIDTH.toPx(), size.height),
                                )
                            }
                        }
                        .testTag("reply-preview-target-content-${post.postNumber}"),
                    post = post,
                    hostNamespace = hostNamespace,
                    previewType = ImageReplyPreviewType.REPLY_TARGET,
                    onHide = onHide,
                    isNgHidden = isNgHidden,
                    onReveal = onReveal,
                    headerTextScale = headerTextScale,
                    bodyTextScale = bodyTextScale,
                    lineHeightEm = lineHeightEm,
                    onOpenPost = onOpenPost,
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

            // --- Footer and optional list action ---
            if (footerState != null) {
                if (post != null) {
                    HorizontalDivider(
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .testTag("reply-preview-footer-divider")
                    )
                }
                val canOpen = footerState is ReplyPreviewFooterUiState.More ||
                        footerState is ReplyPreviewFooterUiState.MoreAndUnavailable
                val description =
                    stringResource(R.string.reply_preview_open_target_list, overflowNumbers.size)
                val footerModifier = if (canOpen) {
                    Modifier
                        .clickable(
                            role = Role.Button,
                            onClickLabel = description,
                            onClick = { onOpenOverflow(overflowNumbers) },
                        )
                        .semantics { contentDescription = description }
                } else {
                    Modifier
                }
                ReplyPreviewFooterContent(
                    state = footerState,
                    modifier = footerModifier
                        .testTag("reply-preview-footer")
                        .padding(
                            horizontal = REPLY_PREVIEW_CONTENT_HORIZONTAL_PADDING,
                            vertical = REPLY_PREVIEW_CONTENT_VERTICAL_PADDING,
                        ),
                )
            }
        }
    }
}

/** 通常表示・開示表示のヘッダーと本文・画像を既存のカード形式で構成する。 */
@Composable
internal fun ReplyPreviewPostContent(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(
        horizontal = REPLY_PREVIEW_CONTENT_HORIZONTAL_PADDING,
        vertical = REPLY_PREVIEW_CONTENT_VERTICAL_PADDING,
    ),
    post: ReplyPreviewPostUiModel,
    hostNamespace: String,
    previewType: ImageReplyPreviewType,
    onHide: (() -> Unit)?,
    isNgHidden: Boolean = false,
    onReveal: (() -> Unit)? = null,
    headerTextScale: Float,
    bodyTextScale: Float,
    lineHeightEm: Float,
    onOpenPost: () -> Unit,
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
    // --- Content semantics and transition metadata ---
    val openPostDescription = stringResource(
        if (previewType == ImageReplyPreviewType.REPLY_TARGET) {
            R.string.reply_preview_open_target_post
        } else {
            R.string.reply_preview_open_source_post
        },
        post.postNumber,
    )
    val previewHeaderTextSize =
        MaterialTheme.typography.bodyMedium.fontSize * headerTextScale * 0.9f
    val previewBodyTextSize = MaterialTheme.typography.bodyMedium.fontSize * bodyTextScale * 0.9f

    // --- Existing clickable post content and inner spacing ---
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isNgHidden) Modifier.clickable(onClick = {}) else Modifier.clickable(
                    role = Role.Button,
                    onClickLabel = openPostDescription,
                    onClick = onOpenPost,
                ),
            )
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (previewType == ImageReplyPreviewType.REPLY_TARGET) {
            ReplyTargetAnimatedHeader(
                post = post,
                headerTextSize = previewHeaderTextSize,
                lineHeightEm = lineHeightEm,
                isNgHidden = isNgHidden,
                onHide = onHide,
                onReveal = onReveal,
            )
        } else {
            ReplyPreviewCardPostHeader(post, previewHeaderTextSize, lineHeightEm, onHide)
        }
        // --- Body visibility and image metadata ---
        AnimatedVisibility(
            visible = !isNgHidden,
            enter = fadeIn(tween(180)) + expandVertically(tween(180)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(120)),
        ) {
            val progressByUrl by ImageLoadProgressRegistry.progressByUrl.collectAsState()
            val imageDescription = stringResource(
                R.string.reply_preview_image_description,
                post.imageUrls.size,
                (post.imageUrls.size - 1).coerceAtLeast(0),
                post.postNumber,
            )
            val imageNamespace = ImageSharedTransitionKeyFactory.replyPreviewNamespace(
                hostNamespace = hostNamespace,
                previewType = previewType,
                targetPostNumber = post.postNumber,
            )
            ReplyPreviewPostBody(
                post = post,
                imageNamespace = imageNamespace,
                imageDescription = imageDescription,
                progressByUrl = progressByUrl,
                imageLoadFailureByUrl = imageLoadFailureByUrl,
                textSize = previewBodyTextSize,
                lineHeightEm = lineHeightEm,
                onImageClick = onImageClick,
                onImageLongPress = onImageLongPress,
                onImageLoadStart = onImageLoadStart,
                onImageLoadError = onImageLoadError,
                onImageLoadSuccess = onImageLoadSuccess,
                onImageRetry = onImageRetry,
                enableSharedElement = enableSharedElement,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }
    }
}

/** 返信先番号を固定し、残りのヘッダーをNG表示状態に応じて切り替える。 */
@Composable
private fun ReplyTargetAnimatedHeader(
    post: ReplyPreviewPostUiModel,
    headerTextSize: TextUnit,
    lineHeightEm: Float,
    isNgHidden: Boolean,
    onHide: (() -> Unit)?,
    onReveal: (() -> Unit)?,
) {
    // --- Fixed number and reply count ---
    val numberColor = if (post.replyCount > 0) {
        replyCountColor(post.replyCount).copy(alpha = REPLY_PREVIEW_ACCENT_ALPHA)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val idTextColor = replyPreviewIdColor(post.idTotal)
    val metadataSpacing = with(LocalDensity.current) { (headerTextSize * 0.5f).toDp() }
    Row(
        modifier = Modifier.fillMaxWidth().testTag("reply-preview-header-${post.postNumber}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (post.replyCount > 0) {
                "${post.postNumber} (${post.replyCount})"
            } else {
                post.postNumber.toString()
            },
            modifier = Modifier
                .alignByBaseline()
                .testTag("reply-preview-number-${post.postNumber}"),
            fontSize = headerTextSize,
            fontWeight = FontWeight.Medium,
            lineHeight = lineHeightEm.em,
            color = numberColor,
        )
        // --- NG disclosure header ---
        AnimatedContent(
            targetState = isNgHidden,
            // 折り返したメタデータの1行目と番号のベースラインをそろえる。
            modifier = Modifier.weight(1f).alignByBaseline(),
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "ngReplyHeader",
        ) { hidden ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (hidden) {
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = stringResource(R.string.reply_preview_ng_hidden),
                        modifier = Modifier.weight(1f)
                            .testTag("reply-preview-hidden-status-${post.postNumber}"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    onReveal?.let {
                        ReplyTargetDisclosureAction(post.postNumber, false, it)
                    }
                } else {
                    // 表示中だけ名前とIDを組み立て、元の順序と区切りを保つ。
                    val metadata = buildReplyPreviewMetadata(post, idTextColor)
                    if (metadata.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(metadataSpacing))
                    }
                    Text(
                        text = metadata,
                        modifier = Modifier.weight(1f)
                            .testTag("reply-preview-metadata-${post.postNumber}"),
                        fontSize = headerTextSize,
                        lineHeight = lineHeightEm.em,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    onHide?.let {
                        ReplyTargetDisclosureAction(post.postNumber, true, it)
                    }
                }
            }
        }
    }
}

/** 番号・名前・IDと開示操作を配置し、メタデータを番号の右側で折り返す。 */
@Composable
private fun ReplyPreviewCardPostHeader(
    post: ReplyPreviewPostUiModel,
    headerTextSize: TextUnit,
    lineHeightEm: Float,
    onHide: (() -> Unit)?,
) {
    // --- Metadata mapping ---
    val numberColor = if (post.replyCount > 0) {
        replyCountColor(post.replyCount).copy(alpha = REPLY_PREVIEW_ACCENT_ALPHA)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val idTextColor = replyPreviewIdColor(post.idTotal)
    val metadata = buildReplyPreviewMetadata(post, idTextColor)
    val metadataSpacing = with(LocalDensity.current) { (headerTextSize * 0.5f).toDp() }
    // --- Existing header layout ---
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reply-preview-header-${post.postNumber}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (post.replyCount > 0) {
                "${post.postNumber} (${post.replyCount})"
            } else {
                post.postNumber.toString()
            },
            modifier = Modifier
                .alignByBaseline()
                .testTag("reply-preview-number-${post.postNumber}"),
            fontSize = headerTextSize,
            fontWeight = FontWeight.Medium,
            lineHeight = lineHeightEm.em,
            color = numberColor,
        )
        if (metadata.isNotEmpty()) {
            Spacer(modifier = Modifier.width(metadataSpacing))
        }
        Text(
            text = metadata,
            modifier = Modifier
                .weight(1f)
                .alignByBaseline()
                .testTag("reply-preview-metadata-${post.postNumber}"),
            fontSize = headerTextSize,
            fontWeight = FontWeight.Normal,
            lineHeight = lineHeightEm.em,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        onHide?.let { hide ->
            ReplyTargetDisclosureAction(
                postNumber = post.postNumber,
                isRevealed = true,
                onClick = hide,
            )
        }
    }
}

/** 同一IDの投稿数に応じたプレビュー用の控えめな色を返す。 */
@Composable
private fun replyPreviewIdColor(idTotal: Int): Color =
    if (idTotal > 1) idColor(idTotal).copy(alpha = REPLY_PREVIEW_ACCENT_ALPHA) else Color.Unspecified

/** 名前とIDを連結し、同一IDが複数ある場合は通番・総数と色を付ける。 */
private fun buildReplyPreviewMetadata(post: ReplyPreviewPostUiModel, idTextColor: Color): AnnotatedString =
    buildAnnotatedString {
        if (post.name.isNotBlank()) append(post.name)
        if (post.id.isNotBlank()) {
            if (post.name.isNotBlank()) append("  ")
            if (post.idTotal > 1) {
                withStyle(SpanStyle(color = idTextColor)) {
                    append("ID:${post.id} (${post.idIndex}/${post.idTotal})")
                }
            } else {
                append("ID:${post.id}")
            }
        }
    }

/** 本文と先頭画像を表示し、画像操作を既存の共有遷移へ接続する。 */
@Composable
private fun ReplyPreviewPostBody(
    post: ReplyPreviewPostUiModel,
    imageNamespace: String,
    imageDescription: String,
    progressByUrl: Map<String, ImageLoadProgressState>,
    imageLoadFailureByUrl: Map<String, ImageLoadFailureType>,
    textSize: TextUnit,
    lineHeightEm: Float,
    onImageClick: (String, List<String>, Int, String) -> Unit,
    onImageLongPress: (String, List<String>) -> Unit,
    onImageLoadStart: (String) -> Unit,
    onImageLoadError: (String, ImageLoadFailureType) -> Unit,
    onImageLoadSuccess: (String) -> Unit,
    onImageRetry: (String) -> Unit,
    enableSharedElement: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    // --- Body and optional thumbnail preview ---
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (post.body.isNotBlank()) {
            Text(
                text = post.body,
                modifier = Modifier
                    .weight(1f)
                    .testTag("reply-preview-body-${post.postNumber}"),
                fontSize = textSize,
                lineHeight = lineHeightEm.em,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (post.imageUrls.isNotEmpty()) {
            Box(modifier = Modifier.size(56.dp)) {
                ImageThumbnail(
                    url = post.imageUrls.first(),
                    imageUrls = post.imageUrls,
                    imageIndex = 0,
                    transitionNamespace = imageNamespace,
                    modifier = Modifier.size(56.dp),
                    onImageClick = onImageClick,
                    onImageLongPress = onImageLongPress,
                    imageLoadFailureByUrl = imageLoadFailureByUrl,
                    loadProgressByUrl = progressByUrl,
                    onImageLoadStart = onImageLoadStart,
                    onImageLoadError = onImageLoadError,
                    onImageLoadSuccess = onImageLoadSuccess,
                    onImageRetry = onImageRetry,
                    enableSharedElement = enableSharedElement,
                    imageContentDescription = imageDescription,
                    cacheKeyPrefix = "reply-preview-${post.postNumber}",
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                )
                if (post.imageUrls.size > 1) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .clearAndSetSemantics { },
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(topStart = 6.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.reply_preview_image_more,
                                post.imageUrls.size - 1,
                            ),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ReplyPreviewCardPreview() {
    SlevoTheme {
        SharedTransitionLayout {
            AnimatedVisibility(visible = true) {
                ReplyPreviewPostContent(
                    post = ReplyPreviewPostUiModel(
                        postNumber = 12,
                        name = "投稿者名",
                        id = "sample-id",
                        body = "返信内容のプレビューを表示します。",
                        imageUrls = emptyList(),
                        idIndex = 2,
                        idTotal = 3,
                    ),
                    hostNamespace = "thread-post-20",
                    previewType = ImageReplyPreviewType.REPLY_SOURCE,
                    onHide = null,
                    headerTextScale = 1f,
                    bodyTextScale = 1f,
                    lineHeightEm = TextDisplaySettingsConstraints.DEFAULT_LINE_HEIGHT,
                    onOpenPost = {},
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

@Preview(showBackground = true, name = "Reply preview with images")
@Composable
private fun ReplyPreviewCardWithImagesPreview() {
    SlevoTheme {
        SharedTransitionLayout {
            AnimatedVisibility(visible = true) {
                ReplyTargetPreviewCard(
                    post = ReplyPreviewPostUiModel(
                        postNumber = 12,
                        name = "投稿者名",
                        id = "sample-id",
                        body = "画像の説明と本文を表示します。",
                        imageUrls = listOf(
                            "https://example.com/first.jpg",
                            "https://example.com/second.jpg",
                            "https://example.com/third.jpg",
                        ),
                        idIndex = 2,
                        idTotal = 3,
                        isMyPost = true,
                    ),
                    hostNamespace = "thread-post-20",
                    headerTextScale = 1f,
                    bodyTextScale = 1f,
                    lineHeightEm = TextDisplaySettingsConstraints.DEFAULT_LINE_HEIGHT,
                    onOpenPost = {},
                    onOpenOverflow = {},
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

@Preview(showBackground = true, name = "Image-only reply preview")
@Composable
private fun ReplyPreviewCardImageOnlyPreview() {
    SlevoTheme {
        SharedTransitionLayout {
            AnimatedVisibility(visible = true) {
                ReplyPreviewPostContent(
                    post = ReplyPreviewPostUiModel(
                        postNumber = 13,
                        name = "",
                        id = "sample-id",
                        body = "",
                        imageUrls = listOf("https://example.com/only.jpg"),
                    ),
                    hostNamespace = "thread-post-20",
                    previewType = ImageReplyPreviewType.REPLY_SOURCE,
                    onHide = null,
                    headerTextScale = 1f,
                    bodyTextScale = 1f,
                    lineHeightEm = TextDisplaySettingsConstraints.DEFAULT_LINE_HEIGHT,
                    onOpenPost = {},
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

@Preview(showBackground = true, name = "Reply target with disjoint ranges")
@Composable
private fun ReplyPreviewCardWithDisjointUnavailableRangesPreview() {
    SlevoTheme {
        SharedTransitionLayout {
            AnimatedVisibility(visible = true) {
                ReplyTargetPreviewCard(
                    post = ReplyPreviewPostUiModel(
                        postNumber = 8,
                        name = "返信先の投稿者",
                        id = "reply-target-id",
                        body = "取得済み候補の本文です。",
                        imageUrls = emptyList(),
                    ),
                    hostNamespace = "thread-post-20",
                    unavailableRanges = listOf(
                        ReplyTargetUnavailableRange(101, 103),
                        ReplyTargetUnavailableRange(105, 200),
                    ),
                    headerTextScale = 1f,
                    bodyTextScale = 1f,
                    lineHeightEm = TextDisplaySettingsConstraints.DEFAULT_LINE_HEIGHT,
                    onOpenPost = {},
                    onOpenOverflow = {},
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

@Preview(showBackground = true, name = "Revealed NG reply target")
@Composable
private fun RevealedNgReplyPreviewCardPreview() {
    SlevoTheme {
        SharedTransitionLayout {
            AnimatedVisibility(visible = true) {
                ReplyTargetPreviewCard(
                    post = ReplyPreviewPostUiModel(
                        postNumber = 14,
                        name = "一時表示中の投稿者",
                        id = "temporarily-visible-id",
                        body = "開示されたNG本文のプレビューです。\n二行目\n三行目\n四行目は省略されます。",
                        imageUrls = emptyList(),
                    ),
                    hostNamespace = "thread-post-20",
                    overflowCount = 2,
                    overflowNumbers = listOf(14, 16, 18),
                    unavailableRanges = listOf(ReplyTargetUnavailableRange(15, Int.MAX_VALUE)),
                    onHide = {},
                    headerTextScale = 1f,
                    bodyTextScale = 1f,
                    lineHeightEm = TextDisplaySettingsConstraints.DEFAULT_LINE_HEIGHT,
                    onOpenPost = {},
                    onOpenOverflow = {},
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

@Preview(showBackground = true, name = "Hidden NG reply target")
@Composable
private fun HiddenNgReplyPreviewCardPreview() {
    SlevoTheme {
        SharedTransitionLayout {
            AnimatedVisibility(visible = true) {
                ReplyTargetPreviewCard(
                    post = ReplyPreviewPostUiModel(
                        postNumber = 14,
                        name = "非表示中の投稿者",
                        id = "hidden-id",
                        body = "この本文は非表示中にcompositionへ入りません。",
                        imageUrls = emptyList(),
                    ),
                    hostNamespace = "thread-post-20",
                    isNgHidden = true,
                    onReveal = {},
                    headerTextScale = 1f,
                    bodyTextScale = 1f,
                    lineHeightEm = TextDisplaySettingsConstraints.DEFAULT_LINE_HEIGHT,
                    onOpenPost = {},
                    onOpenOverflow = {},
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
