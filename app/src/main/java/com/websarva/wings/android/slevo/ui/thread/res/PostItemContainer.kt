package com.websarva.wings.android.slevo.ui.thread.res

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope

/** 投稿と返信元プレビューの内容に共通する横方向の余白。 */
internal val POST_ITEM_HORIZONTAL_PADDING = 16.dp
/** 自分の投稿を示すラインの幅。 */
internal val MY_POST_INDICATOR_WIDTH = 4.dp

/**
 * 投稿1件の外枠を描画し、押下/長押し/通常タップをまとめて処理する。
 */
@Composable
internal fun PostItemContainer(
    modifier: Modifier,
    indentWidth: Dp,
    dimmed: Boolean,
    isPressed: Boolean,
    scope: CoroutineScope,
    onContentPressedChange: (Boolean) -> Unit,
    onRequestMenu: () -> Unit,
    showMyPostIndicator: Boolean,
    onContentClick: (() -> Unit)?,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    // --- フィードバック ---
    val haptic = LocalHapticFeedback.current

    // --- 外枠 ---
    val boundaryColor = MaterialTheme.colorScheme.outlineVariant
    val myPostIndicatorColor = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = indentWidth)
            .alpha(if (dimmed) 0.6f else 1f)
            .drawBehind {
                if (indentWidth > 0.dp) {
                    val strokeWidth = 1.dp.toPx()
                    drawLine(
                        color = boundaryColor,
                        start = Offset(0f, 0f),
                        end = Offset(0f, size.height),
                        strokeWidth = strokeWidth
                    )
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent {
                    drawContent()
                    // --- 自分の投稿マーカーを測定後に重ねる ---
                    if (showMyPostIndicator) {
                        drawRect(
                            color = myPostIndicatorColor,
                            topLeft = Offset.Zero,
                            size = Size(width = MY_POST_INDICATOR_WIDTH.toPx(), height = size.height),
                        )
                    }
                }
        ) {
            // --- 本文領域 ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (isPressed) MaterialTheme.colorScheme.surfaceVariant
                        else Color.Transparent
                    )
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                handlePressFeedback(
                                    scope = scope,
                                    onFeedbackStart = { onContentPressedChange(true) },
                                    onFeedbackEnd = { onContentPressedChange(false) },
                                    awaitRelease = { awaitRelease() }
                                )
                            },
                            onTap = { onContentClick?.invoke() },
                            onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onRequestMenu()
                            }
                        )
                    },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(
                        start = POST_ITEM_HORIZONTAL_PADDING,
                        top = 8.dp,
                        end = POST_ITEM_HORIZONTAL_PADDING,
                        bottom = if (footer == null) 8.dp else 0.dp,
                    ),
                ) {
                    content()
                }
                // フッターの操作領域は右端と下端まで広げる。
                footer?.let {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = POST_ITEM_HORIZONTAL_PADDING),
                    ) {
                        it()
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PostItemContainerPreview() {
    val scope = rememberCoroutineScope()
    PostItemContainer(
        modifier = Modifier,
        indentWidth = 16.dp,
        dimmed = false,
        isPressed = false,
        scope = scope,
        onContentPressedChange = {},
        onRequestMenu = {},
        showMyPostIndicator = true,
        onContentClick = {},
    ) {
        Text(text = "コンテナプレビュー")
    }
}
