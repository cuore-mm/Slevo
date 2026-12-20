package slevo.composeapp.screen

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.websarva.wings.android.slevo.ui.icon.ArrowBackIosCentered
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import slevo.composeapp.generated.resources.Res
import slevo.composeapp.generated.resources.back
import slevo.composeapp.generated.resources.refresh

private val CollapsedTitleScale = 0.85f
private val ExpandedSideSlotWidth = 48.dp
private val ExpandedIconTranslation = 6.dp
private val CollapsedTitleHorizontalPadding = 12.dp
private val CollapsedTitleVerticalPadding = 8.dp

/**
 * ボトムバーに置くタイトルカード。
 *
 * タイトル、戻る操作、更新、読み込み進捗、タイトルのタップ・長押しを共通のカードとして描画する。
 * ブックマークなど画面固有の左側操作や、ツールチップ付きの更新操作はスロットで受け取る。
 * Androidのタブ用共有要素遷移は呼び出し元のModifierで適用する。
 */
@Composable
fun BbsBottomBarTitleCard(
    title: String,
    modifier: Modifier = Modifier,
    actionsProgress: Float = 1f,
    titleStyle: TextStyle = MaterialTheme.typography.titleMedium,
    titleTextAlign: TextAlign = TextAlign.Start,
    titleFontWeight: FontWeight = FontWeight.Bold,
    titleMaxLines: Int = 1,
    isLoading: Boolean = false,
    loadProgress: Float = 0f,
    onBack: (() -> Unit)? = null,
    leadingAction: (@Composable (enabled: Boolean) -> Unit)? = null,
    onRefreshClick: (() -> Unit)? = null,
    refreshContentDescription: String = stringResource(Res.string.refresh),
    refreshAction: (@Composable (enabled: Boolean) -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
    onTitleLongClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    onLongClickLabel: String? = null,
) {
    // --- Layout state ---
    val clampedProgress = actionsProgress.coerceIn(0f, 1f)
    val collapsedAlpha = 1f - clampedProgress
    val sideSlotWidth by animateDpAsState(
        targetValue = ExpandedSideSlotWidth * clampedProgress,
        label = "BbsTitleCardSideSlot",
    )
    val baseFontSize = if (titleStyle.fontSize != TextUnit.Unspecified) {
        titleStyle.fontSize
    } else {
        MaterialTheme.typography.titleSmall.fontSize
    }
    val titleFontSize = (baseFontSize.value * (1f - (1f - CollapsedTitleScale) * collapsedAlpha)).sp
    val resolvedTitleFontWeight = if (collapsedAlpha > 0f) FontWeight.Medium else titleFontWeight
    val resolvedTitleMaxLines = if (collapsedAlpha > 0f) 1 else titleMaxLines
    val horizontalPadding = CollapsedTitleHorizontalPadding * collapsedAlpha
    val verticalPadding = CollapsedTitleVerticalPadding * collapsedAlpha
    val actionsEnabled = clampedProgress > 0.5f
    val expandedTranslationPx = with(LocalDensity.current) { ExpandedIconTranslation.toPx() }
    val shape = RoundedCornerShape(20.dp)

    // --- Click handling ---
    val clickModifier = if (onTitleClick != null || onTitleLongClick != null) {
        Modifier.combinedClickable(
            onClick = { onTitleClick?.invoke() },
            onLongClick = onTitleLongClick,
            onClickLabel = onClickLabel,
            onLongClickLabel = onLongClickLabel,
        )
    } else {
        Modifier
    }

    // --- Card content ---
    Card(
        modifier = modifier.clip(shape).then(clickModifier),
        shape = shape,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .animateContentSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = ArrowBackIosCentered,
                            contentDescription = stringResource(Res.string.back),
                        )
                    }
                }
                if (leadingAction != null && clampedProgress > 0f) {
                    Box(
                        modifier = Modifier.width(sideSlotWidth).fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier.graphicsLayer {
                                alpha = clampedProgress
                                translationY = collapsedAlpha * expandedTranslationPx
                            },
                        ) {
                            leadingAction(actionsEnabled)
                        }
                    }
                }
                Text(
                    text = title,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = horizontalPadding, vertical = verticalPadding)
                        .animateContentSize(),
                    fontWeight = resolvedTitleFontWeight,
                    style = titleStyle.copy(
                        fontSize = titleFontSize,
                        fontWeight = resolvedTitleFontWeight,
                    ),
                    maxLines = resolvedTitleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = titleTextAlign,
                )
                if ((onRefreshClick != null || refreshAction != null) && clampedProgress > 0f) {
                    Box(
                        modifier = Modifier.width(sideSlotWidth).fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (refreshAction != null) {
                            Box(
                                modifier = Modifier.graphicsLayer {
                                    alpha = clampedProgress
                                    translationY = collapsedAlpha * expandedTranslationPx
                                },
                            ) {
                                refreshAction(actionsEnabled)
                            }
                        } else if (onRefreshClick != null) {
                            IconButton(
                                onClick = onRefreshClick,
                                enabled = actionsEnabled,
                                modifier = Modifier.graphicsLayer {
                                    alpha = clampedProgress
                                    translationY = collapsedAlpha * expandedTranslationPx
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = refreshContentDescription,
                                )
                            }
                        }
                    }
                }
            }

            // --- Loading progress ---
            if (isLoading) {
                LinearProgressIndicator(
                    progress = { loadProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(2.dp),
                )
            }
        }
    }
}

@Preview
@Composable
private fun BbsBottomBarTitleCardPreview() {
    MaterialTheme(colorScheme = slevoLightColorScheme()) {
        BbsBottomBarTitleCard(
            title = "ニュース速報+",
            onBack = {},
            onRefreshClick = {},
            modifier = Modifier.height(48.dp),
        )
    }
}
