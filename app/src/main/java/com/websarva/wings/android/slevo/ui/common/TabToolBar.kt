package com.websarva.wings.android.slevo.ui.common

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FlexibleBottomAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.R
import slevo.composeapp.screen.BbsBottomBarTitleCard

/**
 * タブ型ボトムバーに並べる単体アクションの表示情報を保持する。
 *
 * アイコンとアクセシビリティ文言、実行コールバックをひとまとまりで扱う。
 */
data class TabToolBarAction(
    val icon: ImageVector,
    @param:StringRes val contentDescriptionRes: Int,
    val onClick: () -> Unit,
    val tint: Color? = null,
)

/**
 * タイトルカード外に表示する画面種別切替アクションを保持する。
 *
 * Board/Thread固有のToolbarが内容を構成し、共通Headerが配置と描画を担当する。
 */
data class TabDestinationAction(
    val icon: ImageVector,
    val label: String,
    val contentDescription: String,
    val position: TabDestinationPosition,
    val enabled: Boolean,
    val onClick: () -> Unit,
)

/**
 * タイトルカードに対する画面種別切替アクションの論理配置を表す。
 */
enum class TabDestinationPosition {
    Start,
    End,
}

private const val IconEnableThreshold = 0.5f
private val ExpandedHeight = 108.dp
private val CollapsedHeight = 56.dp
private val TitleRowHeight = 48.dp
private val ActionRowHeight = 48.dp
private val ActionRowSpacing = 4.dp
private val SideSlotMaxWidth = 48.dp
private val ActionRowTranslation = 24.dp
private val CollapsedIconTranslation = 8.dp

/**
 * TabToolBar のレイアウト計算結果をまとめて保持する。
 *
 * 縮退率に応じたバーの高さ、カード外アイコン枠、アクション行の移動量を保持する。
 */
data class TabToolBarLayoutState(
    val clampedProgress: Float,
    val collapsedAlpha: Float,
    val expandedHeight: Dp,
    val sideSlotWidth: Dp,
    val actionTranslationPx: Float,
    val collapsedTranslationPx: Float,
    val collapsedIconEnabled: Boolean,
)

/**
 * TabToolBar の表示補間に使うレイアウト値を計算する。
 *
 * 進捗値からバーの高さ、カード外アイコンの幅、アクション行の移動量を導出する。
 */
@Composable
fun rememberTabToolBarLayoutState(
    actionsProgress: Float,
): TabToolBarLayoutState {
    // --- Progress ---
    val clampedProgress = actionsProgress.coerceIn(0f, 1f)
    val collapsedAlpha = 1f - clampedProgress

    // --- Heights ---
    val targetHeight = CollapsedHeight + (ExpandedHeight - CollapsedHeight) * clampedProgress
    val expandedHeight by animateDpAsState(
        targetValue = targetHeight,
        label = "BottomBarHeight",
    )
    val sideSlotWidth by animateDpAsState(
        targetValue = SideSlotMaxWidth * collapsedAlpha,
        label = "CollapsedSideSlotWidth",
    )
    // --- Translations ---
    val density = LocalDensity.current
    val actionTranslationPx = with(density) { ActionRowTranslation.toPx() }
    val collapsedTranslationPx = with(density) { CollapsedIconTranslation.toPx() }

    // --- Thresholds ---
    val collapsedIconEnabled = collapsedAlpha > IconEnableThreshold

    return TabToolBarLayoutState(
        clampedProgress = clampedProgress,
        collapsedAlpha = collapsedAlpha,
        expandedHeight = expandedHeight,
        sideSlotWidth = sideSlotWidth,
        actionTranslationPx = actionTranslationPx,
        collapsedTranslationPx = collapsedTranslationPx,
        collapsedIconEnabled = collapsedIconEnabled,
    )
}

/**
 * 板/スレッド画面のボトムバー表示を共通化する。
 *
 * 上段はタイトル・ブックマーク・更新、下段はアクション群を並べる。
 * `actionsProgress` でアクション群の縮退率を制御する。
 * 縮退時はタイトルを小さくし、カード外に書き込みアイコンを表示する。
 * 縮退時は56dp、展開時はタイトル行と下段アクションが収まる108dpで表示する。
 * タイトル領域は必須の`titleContent` slotから受け取り、画面種別アクションをタイトル外へ固定する。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TabToolBar(
    modifier: Modifier = Modifier,
    destinationModifier: Modifier = Modifier,
    actionsRowModifier: Modifier = Modifier,
    actions: List<TabToolBarAction>,
    onPostClick: () -> Unit,
    postIconContentDescriptionRes: Int,
    destinationAction: TabDestinationAction,
    actionsProgress: Float = 1f,
    titleContent: @Composable (Modifier) -> Unit,
) {
    // --- Layout state ---
    val layoutState = rememberTabToolBarLayoutState(
        actionsProgress = actionsProgress,
    )
    val titleModifier = Modifier.fillMaxWidth()

    // --- Layout ---
    Box(modifier = modifier.fillMaxWidth()) {
        FlexibleBottomAppBar(
            contentPadding = PaddingValues(horizontal = 8.dp),
            expandedHeight = layoutState.expandedHeight,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            ) {
                // --- Header ---
                TabToolBarHeader(
                    onPostClick = onPostClick,
                    postIconContentDescriptionRes = postIconContentDescriptionRes,
                    destinationAction = destinationAction,
                    destinationModifier = destinationModifier,
                    layoutState = layoutState,
                    titleModifier = titleModifier,
                    titleContent = titleContent,
                )

                // --- Actions row ---
                BottomActionsRow(
                    actions = actions,
                    layoutState = layoutState,
                    modifier = actionsRowModifier,
                )
            }
        }
    }
}

/**
 * TabToolBar の上段ヘッダーを組み立てる。
 *
 * 右側の縮退アイコン、画面種別切替ボタン、中央のタイトルカードをまとめて配置する。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabToolBarHeader(
    modifier: Modifier = Modifier,
    onPostClick: () -> Unit,
    @StringRes postIconContentDescriptionRes: Int,
    destinationAction: TabDestinationAction,
    destinationModifier: Modifier,
    layoutState: TabToolBarLayoutState,
    titleModifier: Modifier,
    titleContent: @Composable (Modifier) -> Unit,
) {
    // --- Fixed side actions and title slot ---
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(TitleRowHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (destinationAction.position == TabDestinationPosition.Start) {
            TabDestinationIconButton(
                modifier = destinationModifier.fillMaxHeight(),
                action = destinationAction,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        titleContent(
            titleModifier
                .weight(1f)
                .fillMaxHeight(),
        )

        if (destinationAction.position == TabDestinationPosition.End) {
            Spacer(modifier = Modifier.width(8.dp))
            TabDestinationIconButton(
                modifier = destinationModifier.fillMaxHeight(),
                action = destinationAction,
            )
        }

        CollapsedSideAction(
            slotWidth = layoutState.sideSlotWidth,
            alpha = layoutState.collapsedAlpha,
            translationY = layoutState.collapsedTranslationPx,
            enabled = layoutState.collapsedIconEnabled,
            tooltipText = stringResource(postIconContentDescriptionRes),
            onClick = onPostClick,
        ) {
            Icon(
                imageVector = Icons.Outlined.Create,
                contentDescription = stringResource(postIconContentDescriptionRes),
            )
        }
    }
}

/**
 * タイトルカード外に置く画面種別切替ボタンを描画する。
 *
 * アイコンの下に短い可視ラベルを表示し、Tooltipは使用しない。disabled時は遷移先の
 * タブが解決できない状態を意味し、クリック不可とdisabled semanticsを公開する。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TabDestinationIconButton(
    action: TabDestinationAction,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .width(SideSlotMaxWidth)
            .fillMaxHeight()
            .graphicsLayer {
                alpha = if (action.enabled) 1f else 0.38f
            }
            .semantics(mergeDescendants = true) {
                this.contentDescription = action.contentDescription
                if (!action.enabled) {
                    disabled()
                }
            },
        enabled = action.enabled,
        onClick = action.onClick,
        shape = MaterialTheme.shapes.largeIncreased,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = action.label,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 縮退時にカード外へ表示する左右アクションを描画する。
 *
 * スロット幅を保ちながらアイコンの透過と移動を同期させる。
 */
@Composable
private fun CollapsedSideAction(
    slotWidth: Dp,
    alpha: Float,
    translationY: Float,
    enabled: Boolean,
    tooltipText: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier.width(slotWidth),
        contentAlignment = Alignment.Center,
    ) {
        if (alpha > 0f) {
            FeedbackTooltipIconButton(
                modifier = Modifier.graphicsLayer {
                    this.alpha = alpha
                    this.translationY = (1f - alpha) * translationY
                },
                tooltipText = tooltipText,
                showTooltipHost = enabled,
                onClick = {
                    // Guard: アイコンが薄い間は押下を抑止する。
                    if (enabled) {
                        onClick()
                    }
                },
            ) {
                icon()
            }
        }
    }
}

/**
 * 下段のアクションボタン群を描画する。
 *
 * 展開率に応じて透過と移動を適用し、タイトルカードの下に並べる。
 */
@Composable
private fun BottomActionsRow(
    actions: List<TabToolBarAction>,
    layoutState: TabToolBarLayoutState,
    modifier: Modifier = Modifier,
) {
    if (layoutState.clampedProgress <= 0f) {
        return
    }

    Spacer(modifier = Modifier.height(ActionRowSpacing))

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(ActionRowHeight)
            .graphicsLayer {
                alpha = layoutState.clampedProgress
                translationY =
                    (1f - layoutState.clampedProgress) *
                            layoutState.actionTranslationPx
            },
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        actions.forEach { action ->
            FeedbackTooltipIconButton(
                tooltipText = stringResource(action.contentDescriptionRes),
                onClick = action.onClick,
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = stringResource(action.contentDescriptionRes),
                    tint = action.tint ?: LocalContentColor.current,
                )
            }
        }
    }
}

private val TabToolBarPreviewActions = listOf(
    TabToolBarAction(
        icon = Icons.Filled.Create,
        contentDescriptionRes = R.string.post,
        onClick = {},
    ),
    TabToolBarAction(
        icon = Icons.Filled.Refresh,
        contentDescriptionRes = R.string.refresh,
        onClick = {},
    ),
)

@Composable
private fun TabToolBarPreviewTitleContent(
    modifier: Modifier,
    actionsProgress: Float,
) {
    BbsBottomBarTitleCard(
        modifier = modifier,
        title = "共通Toolbarのタイトル",
        actionsProgress = actionsProgress,
        titleStyle = MaterialTheme.typography.titleSmall,
        titleTextAlign = TextAlign.Start,
        onTitleClick = {},
        onTitleLongClick = {},
        leadingAction = {
            Icon(
                imageVector = Icons.Outlined.StarOutline,
                contentDescription = "ブックマーク",
            )
        },
        onRefreshClick = {},
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Preview(showBackground = true, name = "TabToolBar Expanded")
@Composable
fun TabToolBarExpandedPreview() {
    TabToolBar(
        actions = TabToolBarPreviewActions,
        onPostClick = {},
        postIconContentDescriptionRes = R.string.post,
        destinationAction = TabDestinationAction(
            icon = Icons.Filled.CropSquare,
            label = "スレ",
            contentDescription = "スレッドタブに移動",
            position = TabDestinationPosition.End,
            enabled = true,
            onClick = {},
        ),
        titleContent = { modifier ->
            TabToolBarPreviewTitleContent(modifier, 1f)
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Preview(showBackground = true, name = "TabToolBar Collapsed")
@Composable
fun TabToolBarCollapsedPreview() {
    TabToolBar(
        actions = TabToolBarPreviewActions,
        onPostClick = {},
        postIconContentDescriptionRes = R.string.post,
        destinationAction = TabDestinationAction(
            icon = Icons.Filled.CropSquare,
            label = "スレ",
            contentDescription = "スレッドタブに移動",
            position = TabDestinationPosition.End,
            enabled = true,
            onClick = {},
        ),
        actionsProgress = 0f,
        titleContent = { modifier ->
            TabToolBarPreviewTitleContent(modifier, 0f)
        },
    )
}
