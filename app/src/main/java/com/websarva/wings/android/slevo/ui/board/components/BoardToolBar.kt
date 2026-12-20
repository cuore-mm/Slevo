package com.websarva.wings.android.slevo.ui.board.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.websarva.wings.android.slevo.R
import com.websarva.wings.android.slevo.data.model.BoardInfo
import com.websarva.wings.android.slevo.ui.board.state.BoardUiState
import com.websarva.wings.android.slevo.ui.common.FeedbackTooltipIconButton
import com.websarva.wings.android.slevo.ui.common.TabDestinationAction
import com.websarva.wings.android.slevo.ui.common.TabDestinationIconButton
import com.websarva.wings.android.slevo.ui.common.TabDestinationPosition
import com.websarva.wings.android.slevo.ui.tabs.model.BoardTabInfo
import com.websarva.wings.android.slevo.ui.theme.bookmarkColor
import slevo.composeapp.screen.BbsBottomBar
import slevo.composeapp.screen.BbsBottomBarTitleCard
import slevo.composeapp.screen.BbsScreenAction

/**
 * 板Toolbarに表示するPager連動タイトルカードを構成する。
 *
 * 板固有のタイトル表示設定とカード操作をこのToolbarファイルに集約し、Pagerの移動計算は呼び出し元へ委譲する。
 */
@Composable
fun BoardTabTitleCard(
    tab: BoardTabInfo,
    uiState: BoardUiState,
    actionProgress: Float,
    modifier: Modifier = Modifier,
    onTitleClick: (BoardTabInfo) -> Unit,
    onTitleLongClick: (BoardTabInfo) -> Unit,
    onBookmarkClick: (BoardTabInfo) -> Unit,
    onRefreshClick: (BoardTabInfo) -> Unit,
) {
    val bookmarkLabel = stringResource(R.string.bookmark)
    val tintColor = uiState.bookmarkStatusState.selectedGroup?.colorName
        ?.let { colorName -> bookmarkColor(colorName) }
        ?: LocalContentColor.current
    BbsBottomBarTitleCard(
        title = uiState.boardInfo.name,
        modifier = modifier.fillMaxHeight(),
        actionsProgress = actionProgress,
        titleStyle = MaterialTheme.typography.titleMedium,
        titleTextAlign = TextAlign.Center,
        titleFontWeight = FontWeight.Bold,
        titleMaxLines = 1,
        isLoading = uiState.isLoading,
        loadProgress = uiState.loadProgress,
        leadingAction = { enabled ->
            FeedbackTooltipIconButton(
                tooltipText = bookmarkLabel,
                showTooltipHost = enabled,
                onClick = {
                    if (enabled) {
                        onBookmarkClick(tab)
                    }
                },
            ) {
                if (uiState.bookmarkStatusState.isBookmarked) {
                    Box {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = tintColor,
                        )
                        Icon(
                            imageVector = Icons.Outlined.StarOutline,
                            contentDescription = bookmarkLabel,
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Outlined.StarOutline,
                        contentDescription = bookmarkLabel,
                    )
                }
            }
        },
        refreshAction = { enabled ->
            val refreshLabel = stringResource(R.string.refresh)
            FeedbackTooltipIconButton(
                tooltipText = refreshLabel,
                showTooltipHost = enabled,
                onClick = {
                    if (enabled) {
                        onRefreshClick(tab)
                    }
                },
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = refreshLabel,
                )
            }
        },
        onTitleClick = { onTitleClick(tab) },
        onTitleLongClick = { onTitleLongClick(tab) },
        onClickLabel = stringResource(R.string.open_tablist),
        onLongClickLabel = stringResource(R.string.show_details),
    )
}

/**
 * Board固有の操作を共有ボトムバーへ接続するアダプタ。
 *
 * 並び替え・検索・スレッド作成・その他の操作と、スレッドタブへの画面種別ボタンを共有ボトムバーへ渡す。
 * Pager連動のタイトルカードは呼び出し元から受け取り、検索モードの切り替えも共有ボトムバーに委ねる。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardToolBar(
    modifier: Modifier = Modifier,
    destinationModifier: Modifier = Modifier,
    actionsRowModifier: Modifier = Modifier,
    onSortClick: () -> Unit,
    onPostClick: () -> Unit,
    onSearchClick: () -> Unit,
    onMoreClick: () -> Unit,
    actionsProgress: Float = 1f,
    canOpenThread: Boolean,
    onOpenThreadClick: () -> Unit,
    titleContent: @Composable (Modifier) -> Unit,
    isSearchActive: Boolean = false,
    searchQuery: String = "",
    searchPlaceholder: String = stringResource(R.string.search_in_board),
    onSearchQueryChange: (String) -> Unit = {},
    onCloseSearch: () -> Unit = {},
    searchTrailingContent: (@Composable () -> Unit)? = null,
) {
    // --- Shared bottom bar actions ---
    val actions = listOf(
        BbsScreenAction(
            icon = Icons.AutoMirrored.Outlined.Sort,
            contentDescription = stringResource(R.string.sort),
            onClick = onSortClick,
        ),
        BbsScreenAction(
            icon = Icons.Outlined.Search,
            contentDescription = stringResource(R.string.search),
            onClick = onSearchClick,
        ),
        BbsScreenAction(
            icon = Icons.Outlined.Create,
            contentDescription = stringResource(R.string.create_thread),
            onClick = onPostClick,
        ),
        BbsScreenAction(
            icon = Icons.Outlined.Menu,
            contentDescription = stringResource(R.string.other_options),
            onClick = onMoreClick,
        ),
    )
    val destinationAction = TabDestinationAction(
        icon = Icons.Outlined.Forum,
        label = stringResource(R.string.open_thread_screen),
        contentDescription = stringResource(R.string.open_thread_screen_description),
        position = TabDestinationPosition.End,
        enabled = canOpenThread,
        onClick = onOpenThreadClick,
    )
    val destinationContent: @Composable () -> Unit = {
        TabDestinationIconButton(
            modifier = destinationModifier.fillMaxHeight(),
            action = destinationAction,
        )
    }

    BbsBottomBar(
        actions = actions,
        titleContent = titleContent,
        leadingContent = if (destinationAction.position == TabDestinationPosition.Start) destinationContent else null,
        trailingContent = if (destinationAction.position == TabDestinationPosition.End) destinationContent else null,
        collapsedAction = BbsScreenAction(
            icon = Icons.Outlined.Create,
            contentDescription = stringResource(R.string.create_thread),
            onClick = onPostClick,
        ),
        actionsProgress = actionsProgress,
        actionsRowModifier = actionsRowModifier,
        isSearchActive = isSearchActive,
        searchQuery = searchQuery,
        searchPlaceholder = searchPlaceholder,
        onSearchQueryChange = onSearchQueryChange,
        onCloseSearch = onCloseSearch,
        searchTrailingContent = searchTrailingContent,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true)
@Composable
fun BoardToolBarPreview() {
    val tab = BoardTabInfo(
        boardId = 1L,
        boardName = "板のタイトル",
        boardUrl = "https://example.com/board/",
        serviceName = "example",
    )
    val uiState = BoardUiState(
        boardInfo = BoardInfo(
            boardId = tab.boardId,
            name = tab.boardName,
            url = tab.boardUrl,
        ),
    )
    BoardToolBar(
        onSortClick = {},
        onPostClick = {},
        onSearchClick = {},
        onMoreClick = {},
        canOpenThread = true,
        onOpenThreadClick = {},
        titleContent = { modifier ->
            BoardTabTitleCard(
                modifier = modifier,
                tab = tab,
                uiState = uiState,
                actionProgress = 1f,
                onTitleClick = {},
                onTitleLongClick = {},
                onBookmarkClick = {},
                onRefreshClick = {},
            )
        },
    )
}
