package com.websarva.wings.android.slevo.ui.board.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalWideNavigationRail
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailState
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.R
import com.websarva.wings.android.slevo.ui.common.AnchoredOverlayMenuItem
import com.websarva.wings.android.slevo.ui.common.DialogSystemBarsEffect
import com.websarva.wings.android.slevo.ui.common.favicon.BoardFaviconBadge
import com.websarva.wings.android.slevo.ui.common.reorderable.LongPressReorderController
import com.websarva.wings.android.slevo.ui.common.reorderable.LongPressReorderOverlay
import com.websarva.wings.android.slevo.ui.common.reorderable.LongPressReorderableList
import com.websarva.wings.android.slevo.ui.common.reorderable.rememberLongPressReorderController
import com.websarva.wings.android.slevo.ui.tabs.model.BoardTabInfo
import com.websarva.wings.android.slevo.ui.theme.SlevoTheme
import com.websarva.wings.android.slevo.ui.util.parseServiceName

private val BOARD_SIDEBAR_CONTENT_WIDTH = 272.dp
private val BOARD_SIDEBAR_RAIL_TRAILING_PADDING = 20.dp
private val BOARD_SIDEBAR_ITEM_MIN_HEIGHT = 56.dp
private val BOARD_SIDEBAR_MENU_ICON_SIZE = 20.dp

/**
 * 板画面左上のメニューから開くモーダルサイドバーを描画する。
 *
 * [ModalWideNavigationRail]（`hideOnCollapse = true`）を土台にし、
 * 上部に閉じるボタンとフラットな「新しい板を開く」FAB、下部に [LongPressReorderableList] を使った
 * 開いている板タブ一覧（長押しメニュー「詳細」「タブを閉じる」およびドラッグ並び替え対応）を配置する。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BoardTabSidebar(
    railState: WideNavigationRailState,
    tabs: List<BoardTabInfo>,
    selectedBoardUrl: String,
    onClose: () -> Unit,
    onOpenNewBoardClick: () -> Unit,
    onSelectTab: (BoardTabInfo) -> Unit,
    onDetailClick: (BoardTabInfo) -> Unit,
    onCloseTab: (BoardTabInfo) -> Unit,
    onReorderTabs: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val controller = rememberLongPressReorderController<BoardTabInfo>()

    // サイドバーが閉じる際は進行中の長押しメニュー・並び替えドラフトを確実に破棄する。
    LaunchedEffect(railState.targetValue) {
        if (railState.targetValue == WideNavigationRailValue.Collapsed) {
            controller.onReorderCancelled()
        }
    }

    ModalWideNavigationRail(
        modifier = modifier,
        state = railState,
        hideOnCollapse = true,
        header = null,
        windowInsets = WindowInsets(0),
        contentPadding = PaddingValues(0.dp),
    ) {
        BoardTabSidebarContent(
            tabs = tabs,
            selectedBoardUrl = selectedBoardUrl,
            controller = controller,
            isBackHandlerEnabled = railState.targetValue == WideNavigationRailValue.Expanded,
            onClose = onClose,
            onOpenNewBoardClick = onOpenNewBoardClick,
            onSelectTab = onSelectTab,
            onDetailClick = onDetailClick,
            onCloseTab = onCloseTab,
            onReorderTabs = onReorderTabs,
        )
    }
}

/**
 * [BoardTabSidebar] の内部コンテンツ（ヘッダー・板一覧・長押しオーバーレイ）を描画する。
 *
 * `ModalWideNavigationRail` の `content` 全体へ単一の [Box] として配置することで、
 * ヘッダーや FAB を含むサイドバー全面に長押し暗幕と浮き上がりプレビューを重ねられるようにしている。
 */
@Composable
internal fun BoardTabSidebarContent(
    tabs: List<BoardTabInfo>,
    selectedBoardUrl: String,
    controller: LongPressReorderController<BoardTabInfo>,
    isBackHandlerEnabled: Boolean,
    onClose: () -> Unit,
    onOpenNewBoardClick: () -> Unit,
    onSelectTab: (BoardTabInfo) -> Unit,
    onDetailClick: (BoardTabInfo) -> Unit,
    onCloseTab: (BoardTabInfo) -> Unit,
    onReorderTabs: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    DialogSystemBarsEffect()

    val reorderState = controller.state
    val errorColor = MaterialTheme.colorScheme.error
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface

    // --- Sidebar container ---
    Box(
        modifier = modifier
            .width(BOARD_SIDEBAR_CONTENT_WIDTH)
            .fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WideNavigationRailDefaults.windowInsets)
                .padding(top = 12.dp),
        ) {
            // --- Header ---
            IconButton(
                onClick = onClose,
                modifier = Modifier.padding(start = 16.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.MenuOpen,
                    contentDescription = stringResource(R.string.close_board_sidebar),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            ExtendedFloatingActionButton(
                onClick = onOpenNewBoardClick,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp,
                    focusedElevation = 0.dp,
                    hoveredElevation = 0.dp,
                ),
                modifier = Modifier.padding(start = 20.dp),
                icon = {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.open_new_board),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
            Spacer(modifier = Modifier.height(16.dp))

            // --- Open board tab list ---
            LongPressReorderableList(
                items = tabs,
                keyOf = BoardTabInfo::boardUrl,
                onItemClick = onSelectTab,
                onReorderCommit = onReorderTabs,
                controller = controller,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                verticalSpacing = 2.dp,
                showScrollbar = true,
                renderOverlay = false,
                headerContent = {
                    item(key = "section_open_boards") {
                        Text(
                            text = stringResource(R.string.open_boards),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(
                                start = 28.dp,
                                end = 12.dp,
                                top = 8.dp,
                                bottom = 8.dp,
                            ),
                        )
                    }
                },
                menuContent = { _, _ -> },
            ) { tab, _, gestureModifier ->
                BoardSidebarTabItem(
                    tab = tab,
                    selected = tab.boardUrl == selectedBoardUrl,
                    modifier = gestureModifier,
                )
            }
        }

        // --- Long-press overlay ---
        LongPressReorderOverlay(
            selectedItem = reorderState.selectedItem,
            anchorBoundsInWindow = reorderState.selectedItemBounds,
            menuMode = reorderState.menuMode,
            previewOffset = reorderState.previewOffset,
            onDismiss = controller::dismissMenu,
            isBackHandlerEnabled = isBackHandlerEnabled,
            dimExtraEndWidth = BOARD_SIDEBAR_RAIL_TRAILING_PADDING,
            floatingItemContent = { tab ->
                BoardSidebarTabItem(
                    tab = tab,
                    selected = tab.boardUrl == selectedBoardUrl,
                    isFloatingPreview = true,
                )
            },
            menuContent = { tab ->
                AnchoredOverlayMenuItem(
                    text = stringResource(R.string.tab_action_detail),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = onSurfaceColor,
                            modifier = Modifier.size(BOARD_SIDEBAR_MENU_ICON_SIZE),
                        )
                    },
                    enabled = reorderState.isMenuInteractive,
                    onClick = {
                        controller.dismissMenu()
                        onDetailClick(tab)
                    },
                )
                AnchoredOverlayMenuItem(
                    text = stringResource(R.string.tab_action_close),
                    textColor = errorColor,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = null,
                            tint = errorColor,
                            modifier = Modifier.size(BOARD_SIDEBAR_MENU_ICON_SIZE),
                        )
                    },
                    enabled = reorderState.isMenuInteractive,
                    onClick = {
                        controller.dismissMenu()
                        onCloseTab(tab)
                    },
                )
            },
        )
    }
}

/**
 * サイドバー内の板タブ 1 行（ファビコン角丸バッジ＋板名・サービス名の 2 行ピル）を描画する。
 */
@Composable
private fun BoardSidebarTabItem(
    tab: BoardTabInfo,
    selected: Boolean,
    modifier: Modifier = Modifier,
    isFloatingPreview: Boolean = false,
) {
    val containerColor = when {
        selected -> MaterialTheme.colorScheme.secondaryContainer
        isFloatingPreview -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> Color.Transparent
    }
    val titleColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val serviceColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val serviceName = tab.serviceName.ifBlank { parseServiceName(tab.boardUrl) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp)
            .clip(CircleShape),
        shape = CircleShape,
        color = containerColor,
        tonalElevation = if (isFloatingPreview) 3.dp else 0.dp,
        shadowElevation = if (isFloatingPreview) 4.dp else 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BOARD_SIDEBAR_ITEM_MIN_HEIGHT)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BoardFaviconBadge(
                boardUrl = tab.boardUrl,
                fallbackTint = titleColor,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tab.boardName,
                    style = MaterialTheme.typography.labelLarge,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = serviceName,
                    style = MaterialTheme.typography.bodySmall,
                    color = serviceColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Preview(showBackground = true)
@Composable
private fun BoardTabSidebarContentPreview() {
    SlevoTheme {
        val railState = rememberWideNavigationRailState(WideNavigationRailValue.Expanded)
        val railColors = WideNavigationRailDefaults.colors()
        val controller = rememberLongPressReorderController<BoardTabInfo>()
        val sampleTabs = listOf(
            BoardTabInfo(1L, "なんでも実況G", "https://nova.5ch.net/livegalileo/", "5ch.net"),
            BoardTabInfo(2L, "ニュー速(嫌儲)", "https://greta.5ch.net/poverty/", "5ch.net"),
            BoardTabInfo(3L, "おーぷん実況J", "https://hayabusa.open2ch.net/livejupiter/", "open2ch.net"),
        )
        WideNavigationRail(
            state = railState,
            shape = WideNavigationRailDefaults.modalExpandedShape,
            colors = railColors.copy(
                containerColor = railColors.modalContainerColor,
                contentColor = railColors.modalContentColor,
            ),
            header = null,
            windowInsets = WindowInsets(0),
            contentPadding = PaddingValues(0.dp),
        ) {
            BoardTabSidebarContent(
                tabs = sampleTabs,
                selectedBoardUrl = sampleTabs.first().boardUrl,
                controller = controller,
                isBackHandlerEnabled = false,
                onClose = {},
                onOpenNewBoardClick = {},
                onSelectTab = {},
                onDetailClick = {},
                onCloseTab = {},
                onReorderTabs = {},
            )
        }
    }
}
