package com.websarva.wings.android.slevo.ui.board.screen

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.NavHostController
import com.websarva.wings.android.slevo.R
import com.websarva.wings.android.slevo.ui.bbsroute.TabSelectionResolution
import com.websarva.wings.android.slevo.ui.navigation.AppRoute
import com.websarva.wings.android.slevo.ui.tabs.store.TabSessionStore

/**
 * ルートナビゲーションの板タブに対応する画面を表示する。
 *
 * 選択中の板タブがある場合は板画面を表示し、ない場合は空表示を出す。
 * 板画面ではルート下部ナビバーの占有高を [BoardScaffold] へ渡し、
 * スクロール時の下部バー非表示連動を可能にする。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun BoardHomeScreen(
    appChromePadding: PaddingValues,
    navController: NavHostController,
    tabSessionStore: TabSessionStore,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    isNavigationBottomBarHidden: Boolean = false,
    onNavigationBottomBarHiddenChange: (Boolean) -> Unit = {},
) {
    val boardPresentationState by tabSessionStore.boardPresentationState.collectAsState()
    val selectedBoardTab = (boardPresentationState.selection as? TabSelectionResolution.Selected)
        ?.key
        ?.let { key -> boardPresentationState.tabs.firstOrNull { it.boardUrl == key } }

    if (selectedBoardTab == null) {
        // 空表示では常にナビゲーションバーを表示状態へ戻す。
        LaunchedEffect(Unit) {
            onNavigationBottomBarHiddenChange(false)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(appChromePadding)
                .consumeWindowInsets(appChromePadding),
        ) {
            BoardHomeEmptyContent(modifier = Modifier.fillMaxSize())
        }
    } else {
        BoardScaffold(
            boardRoute = AppRoute.Board(
                boardId = selectedBoardTab.boardId,
                boardName = selectedBoardTab.boardName,
                boardUrl = selectedBoardTab.boardUrl,
            ),
            navController = navController,
            tabSessionStore = tabSessionStore,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            navigationBottomBarPadding = appChromePadding.calculateBottomPadding(),
            isNavigationBottomBarHidden = isNavigationBottomBarHidden,
            onNavigationBottomBarHiddenChange = onNavigationBottomBarHiddenChange,
        )
    }
}

/**
 * 開いている板タブがない場合の仮表示を描画する。
 */
@Composable
private fun BoardHomeEmptyContent(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.no_open_board),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Preview(showBackground = true)
@Composable
fun BoardHomeEmptyContentPreview() {
    MaterialTheme {
        BoardHomeEmptyContent(modifier = Modifier.fillMaxSize())
    }
}
