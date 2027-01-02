package com.websarva.wings.android.slevo.ui.board.screen

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberContainedSearchBarState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.websarva.wings.android.slevo.R
import com.websarva.wings.android.slevo.data.model.BoardInfo
import com.websarva.wings.android.slevo.data.model.ThreadInfo
import com.websarva.wings.android.slevo.ui.bbsroute.BbsUrlOpenDialogHost
import com.websarva.wings.android.slevo.ui.bbsroute.ObserveScrollPositionPersistence
import com.websarva.wings.android.slevo.ui.bbsroute.PagerFallbackKey
import com.websarva.wings.android.slevo.ui.bbsroute.PagerRubberBandOverscrollEffect
import com.websarva.wings.android.slevo.ui.bbsroute.PagerRubberBandScrollableState
import com.websarva.wings.android.slevo.ui.bbsroute.SyncBbsTabPager
import com.websarva.wings.android.slevo.ui.bbsroute.TabDisplayDecision
import com.websarva.wings.android.slevo.ui.bbsroute.TabSelectionResolution
import com.websarva.wings.android.slevo.ui.bbsroute.deriveTabDisplayDecision
import com.websarva.wings.android.slevo.ui.bbsroute.rememberCachedTabPresentationState
import com.websarva.wings.android.slevo.ui.board.components.BOARD_TOP_BAR_COLLAPSE_SCROLL_THRESHOLD
import com.websarva.wings.android.slevo.ui.board.components.BOARD_TOP_BAR_EXPANDED_HEIGHT
import com.websarva.wings.android.slevo.ui.board.components.BoardFloatingToolbar
import com.websarva.wings.android.slevo.ui.board.components.BoardSearchOverlay
import com.websarva.wings.android.slevo.ui.board.components.BoardSearchResultContainer
import com.websarva.wings.android.slevo.ui.board.components.BoardTabSidebar
import com.websarva.wings.android.slevo.ui.board.components.BoardTopBar
import com.websarva.wings.android.slevo.ui.board.components.isBoardListAtTop
import com.websarva.wings.android.slevo.ui.board.components.rememberBoardChromeScrollController
import com.websarva.wings.android.slevo.ui.board.components.shouldCollapseBoardTopBar
import com.websarva.wings.android.slevo.ui.board.viewmodel.BoardRouteViewModel
import com.websarva.wings.android.slevo.ui.common.PostDialog
import com.websarva.wings.android.slevo.ui.common.PostDialogMode
import com.websarva.wings.android.slevo.ui.common.PostingDialog
import com.websarva.wings.android.slevo.ui.common.bookmark.BookmarkSheetHost
import com.websarva.wings.android.slevo.ui.common.interaction.CommonGestureActionHandlers
import com.websarva.wings.android.slevo.ui.common.interaction.dispatchCommonGestureAction
import com.websarva.wings.android.slevo.ui.common.postdialog.PostDialogAction
import com.websarva.wings.android.slevo.ui.common.rememberVoiceSearchLauncher
import com.websarva.wings.android.slevo.ui.navigation.AppRoute
import com.websarva.wings.android.slevo.ui.navigation.buildImageViewerRoute
import com.websarva.wings.android.slevo.ui.navigation.navigateToThreadScreen
import com.websarva.wings.android.slevo.ui.tabs.TabsBottomSheet
import com.websarva.wings.android.slevo.ui.tabs.model.BoardTabInfo
import com.websarva.wings.android.slevo.ui.tabs.store.TabSessionStore
import com.websarva.wings.android.slevo.ui.thread.dialog.ResponseWebViewDialog
import com.websarva.wings.android.slevo.ui.thread.sheet.ThreadInfoBottomSheet
import com.websarva.wings.android.slevo.ui.util.parseBoardUrl
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * 板画面の表示とタブ解決をまとめて行う。
 *
 * URL検証に成功した場合のみタブを保存し、無効URLは保存せずに戻る。
 * M3E の上部 AppBar（通常／検索）・右下フローティングツールバー・下部横スワイプによるタブ切替と、
 * スクロール連動のクローム非表示・画面内シートを構成する。
 */
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class,
)
@Composable
fun BoardScaffold(
    boardRoute: AppRoute.Board,
    navController: NavHostController,
    tabSessionStore: TabSessionStore,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    navigationBottomBarPadding: Dp = 0.dp,
    isNavigationBottomBarHidden: Boolean = false,
    onNavigationBottomBarHiddenChange: (Boolean) -> Unit = {},
) {
    // --- Tab/state ---
    val routeViewModel: BoardRouteViewModel = hiltViewModel()
    val boardPresentationState by tabSessionStore.boardPresentationState.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(boardRoute, boardPresentationState) {
        if (boardPresentationState.selection is TabSelectionResolution.Loading ||
            boardPresentationState.selection is TabSelectionResolution.PendingMissing
        ) {
            return@LaunchedEffect
        }
        // route 引数は初期化入力・placeholder として扱い、既に有効な選択中タブがある場合は上書きしない。
        if (boardPresentationState.selection is TabSelectionResolution.Selected) {
            return@LaunchedEffect
        }
        // --- Board resolution ---
        val info = tabSessionStore.resolveBoardInfo(
            boardId = boardRoute.boardId,
            boardUrl = boardRoute.boardUrl,
            boardName = boardRoute.boardName,
        )
        if (info == null) {
            // URL検証に失敗したため、タブ保存を行わずに戻る。
            Toast.makeText(context, R.string.invalid_url, Toast.LENGTH_SHORT).show()
            navController.navigateUp()
            return@LaunchedEffect
        }
        val index = tabSessionStore.ensureBoardTab(
            AppRoute.Board(
                boardId = info.boardId,
                boardName = info.name,
                boardUrl = info.url,
            ),
        )
        if (index >= 0) {
            tabSessionStore.selectBoardTab(info.url)
        }
    }

    // --- Tab display decision ---
    val getKey = { tab: BoardTabInfo -> tab.boardUrl }
    val displayDecision = remember(boardPresentationState) {
        deriveTabDisplayDecision(boardPresentationState, getKey)
    }
    LaunchedEffect(displayDecision) {
        if (displayDecision is TabDisplayDecision.Empty) {
            navController.navigateUp()
        }
    }
    val renderState = rememberCachedTabPresentationState(boardPresentationState)
    val tabs = renderState.tabs
    val selectedPage = (displayDecision as? TabDisplayDecision.Selected)?.index ?: -1

    DisposableEffect(Unit) {
        onDispose {
            // 板画面から離脱する際はナビゲーションバーを確実に表示状態へ戻す。
            onNavigationBottomBarHiddenChange(false)
        }
    }

    if (tabs.isNotEmpty()) {
        // --- Pager and list states ---
        val pagerState = androidx.compose.foundation.pager.rememberPagerState(
            initialPage = selectedPage.takeIf { it in tabs.indices } ?: 0,
            pageCount = { tabs.size },
        )
        val pagerSnapshotRevision = remember(tabs) { Any() }
        val listStates = remember { mutableMapOf<String, LazyListState>() }

        SideEffect {
            val currentKeys = tabs.map(getKey).toSet()
            listStates.keys.retainAll(currentKeys)
        }

        SyncBbsTabPager(
            pagerState = pagerState,
            tabs = tabs,
            displayDecision = displayDecision,
            animateAdjacentSelection = false,
            onTabSelected = { tabSessionStore.selectBoardTab(it.boardUrl) },
            animateToPageFlow = tabSessionStore.boardPageAnimation,
        )

        // --- Shared overlays and controller state ---
        val bookmarkSheetState = rememberModalBottomSheetState()
        val sidebarBookmarkSheetState = rememberModalBottomSheetState()
        val threadInfoBookmarkSheetState = rememberModalBottomSheetState()
        val tabListSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val sidebarRailState = rememberWideNavigationRailState(WideNavigationRailValue.Collapsed)
        var showTabListSheet by rememberSaveable { mutableStateOf(false) }
        var showUrlDialog by rememberSaveable { mutableStateOf(false) }
        var sidebarDetailBoardUrl by rememberSaveable { mutableStateOf<String?>(null) }

        // PendingMissingではsettled pageを優先し、selection keyを直接表示に使わない。
        val settledPage = pagerState.settledPage
        val settledTab = tabs.getOrNull(settledPage)
        if (settledTab == null) {
            // タブ削除・並べ替え中の範囲外pageでは、別タブを暗黙に表示しない。
            Box(modifier = Modifier.fillMaxSize())
            return
        }
        val settledUiState by routeViewModel.uiStateFor(settledTab.boardUrl).collectAsState()
        val settledTabKey = getKey(settledTab)
        val settledListState = listStates.getOrPut(settledTabKey) {
            LazyListState(
                firstVisibleItemIndex = settledTab.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = settledTab.firstVisibleItemScrollOffset,
            )
        }
        val isSettledListAtTop by remember(settledListState) {
            derivedStateOf {
                isBoardListAtTop(
                    firstVisibleItemIndex = settledListState.firstVisibleItemIndex,
                    firstVisibleItemScrollOffset = settledListState.firstVisibleItemScrollOffset,
                )
            }
        }

        // --- Chrome scroll visibility ---
        val searchBarState = rememberContainedSearchBarState()
        val currentIsSearchActive by rememberUpdatedState(settledUiState.isSearchActive)
        var hasExpandedSearchBar by remember(settledTabKey) { mutableStateOf(false) }

        LaunchedEffect(settledTab.boardUrl, settledUiState.isSearchActive) {
            if (settledUiState.isSearchActive) {
                searchBarState.animateToExpanded()
            } else if (searchBarState.currentValue != SearchBarValue.Collapsed) {
                searchBarState.animateToCollapsed()
            }
        }
        LaunchedEffect(searchBarState, settledTab.boardUrl) {
            snapshotFlow { searchBarState.currentValue to searchBarState.targetValue }
                .distinctUntilChanged()
                .collect { (current, target) ->
                    if (current == SearchBarValue.Expanded || target == SearchBarValue.Expanded) {
                        hasExpandedSearchBar = true
                    } else if (
                        hasExpandedSearchBar &&
                        current == SearchBarValue.Collapsed &&
                        target == SearchBarValue.Collapsed
                    ) {
                        hasExpandedSearchBar = false
                        // 戻るジェスチャー等で検索ビューが閉じ切ったときに検索状態を終了する。
                        if (currentIsSearchActive) {
                            routeViewModel.setSearchMode(settledTab.boardUrl, false)
                        }
                    }
                }
        }

        val density = LocalDensity.current
        val topBarCollapseThresholdPx = with(density) {
            BOARD_TOP_BAR_COLLAPSE_SCROLL_THRESHOLD.roundToPx()
        }
        // スワイプ遷移中のトップバー展開・折りたたみを早めるため、確定前の targetPage を参照する。
        val targetTab = tabs.getOrNull(pagerState.targetPage) ?: settledTab
        // 並び替え直後は page index とタブ順が一時的にずれるため、選択表示は選択中 key を優先する。
        val sidebarSelectedBoardUrl = when (val selection = boardPresentationState.selection) {
            is TabSelectionResolution.Selected -> selection.key
            is TabSelectionResolution.PendingMissing -> selection.key
            else -> targetTab.boardUrl
        }
        val targetTabKey = getKey(targetTab)
        val targetListState = listStates.getOrPut(targetTabKey) {
            LazyListState(
                firstVisibleItemIndex = targetTab.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = targetTab.firstVisibleItemScrollOffset,
            )
        }
        val topBarTitle = if (targetTab.boardUrl == settledTab.boardUrl) {
            settledUiState.boardInfo.name
        } else {
            targetTab.boardName.ifBlank { settledUiState.boardInfo.name }
        }
        val isTopBarCollapsed by remember(targetListState, topBarCollapseThresholdPx) {
            derivedStateOf {
                shouldCollapseBoardTopBar(
                    firstVisibleItemIndex = targetListState.firstVisibleItemIndex,
                    firstVisibleItemScrollOffset = targetListState.firstVisibleItemScrollOffset,
                    thresholdPx = topBarCollapseThresholdPx,
                )
            }
        }

        val chromeScrollController = rememberBoardChromeScrollController(
            enabled = !settledUiState.isSearchActive && searchBarState.currentValue == SearchBarValue.Collapsed,
            isAtTop = { isSettledListAtTop },
        )
        LaunchedEffect(settledTabKey, isSettledListAtTop) {
            if (isSettledListAtTop) {
                chromeScrollController.state.reset()
                // 先頭スレッド（index = 1, offset = 0）で止まった場合も固定アンカー（index = 0）へ吸着させる。
                if (settledListState.firstVisibleItemIndex != 0) {
                    settledListState.scrollToItem(0)
                }
            }
        }
        val isChromeCollapsed = chromeScrollController.state.isCollapsed
        val isSearchOverlayOpen = searchBarState.currentValue == SearchBarValue.Expanded
        LaunchedEffect(isChromeCollapsed) {
            onNavigationBottomBarHiddenChange(isChromeCollapsed)
        }

        // --- Bottom horizontal tab-swipe controller ---
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val rubberBandResistancePx = with(density) {
            PAGER_RUBBER_BAND_RESISTANCE.toPx()
        }
        val pagerOverscrollEffect = remember(pagerState, rubberBandResistancePx, tabs.size) {
            PagerRubberBandOverscrollEffect(
                scope = coroutineScope,
                resistanceLimitPx = rubberBandResistancePx,
            )
        }
        val isTabSwipeActive = settledUiState.isTabSwipeEnabled && !settledUiState.isSearchActive
        LaunchedEffect(pagerOverscrollEffect, isTabSwipeActive) {
            if (!isTabSwipeActive) {
                pagerOverscrollEffect.reset()
            }
        }
        val controllerState: ScrollableState = remember(pagerState, tabs.size) {
            if (tabs.size == 1) {
                // PagerState reports no scrollable direction for one tab, so expose both directions
                // to let the overscroll effect receive the boundary gesture.
                PagerRubberBandScrollableState(pagerState)
            } else {
                pagerState
            }
        }
        val flingBehavior = PagerDefaults.flingBehavior(state = pagerState)

        // --- Insets and toolbar positioning ---
        val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val listTopPadding = statusBarTopPadding + BOARD_TOP_BAR_EXPANDED_HEIGHT
        val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val effectiveNavigationBottomBarPadding = maxOf(navigationBottomBarPadding, navBarBottomPadding)
        val toolbarBaseBottomPadding by animateDpAsState(
            targetValue = if (isNavigationBottomBarHidden) {
                navBarBottomPadding
            } else {
                effectiveNavigationBottomBarPadding
            },
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "BoardFloatingToolbarBottomPadding",
        )
        val swipeZoneBottomInsetPx = with(density) { toolbarBaseBottomPadding.toPx() }
        val swipeZoneHeightPx = with(density) { BOARD_BOTTOM_SWIPE_ZONE_HEIGHT.toPx() }

        // --- Thread navigation helper ---
        val openThread: (BoardInfo, ThreadInfo) -> Unit = { boardInfo, threadInfo ->
            coroutineScope.launch {
                val route = tabSessionStore.normalizeThreadRouteForNavigation(
                    AppRoute.Thread(
                        threadKey = threadInfo.key,
                        boardUrl = boardInfo.url,
                        boardName = boardInfo.name,
                        boardId = boardInfo.boardId,
                        threadTitle = threadInfo.title,
                        resCount = threadInfo.resCount,
                    ),
                )
                val index = tabSessionStore.registerAndSelectThreadRoute(route)
                if (index >= 0) navController.navigateToThreadScreen(route)
            }
        }

        // --- Voice search ---
        val launchVoiceSearch = rememberVoiceSearchLauncher { recognized ->
            routeViewModel.updateSearchInput(
                settledTab.boardUrl,
                TextFieldValue(
                    text = recognized,
                    selection = TextRange(recognized.length),
                ),
            )
        }

        // --- Layout ---
        Box(
            modifier = Modifier
                .fillMaxSize()
                .boardBottomTabSwipe(
                    enabled = isTabSwipeActive,
                    isRtl = isRtl,
                    bottomInsetPx = swipeZoneBottomInsetPx,
                    zoneHeightPx = swipeZoneHeightPx,
                    scrollableState = controllerState,
                    overscrollEffect = pagerOverscrollEffect,
                    flingBehavior = flingBehavior,
                    scope = coroutineScope,
                ),
        ) {
            val listBottomPadding =
                effectiveNavigationBottomBarPadding + BOARD_BOTTOM_SWIPE_ZONE_HEIGHT

            Scaffold(
                contentWindowInsets = WindowInsets(0),
                topBar = {
                    BoardTopBar(
                        title = topBarTitle,
                        searchBarState = searchBarState,
                        isScrolled = isTopBarCollapsed,
                        isLoading = settledUiState.isLoading,
                        loadProgress = settledUiState.loadProgress,
                        onMenuClick = {
                            coroutineScope.launch { sidebarRailState.expand() }
                        },
                        onSearchBarClick = {
                            routeViewModel.setSearchMode(settledTab.boardUrl, true)
                        },
                        onInfoClick = {
                            routeViewModel.openBoardInfoSheet(settledTab.boardUrl)
                        },
                    )
                },
                floatingActionButton = {
                    // Scaffold の FAB スロットが標準 16.dp 余白を付与するため、追加分だけナビバー高を補正する。
                    AnimatedVisibility(
                        visible = !settledUiState.isSearchActive,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .windowInsetsPadding(
                                WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal),
                            )
                            .padding(bottom = toolbarBaseBottomPadding),
                    ) {
                        BoardFloatingToolbar(
                            onRefreshClick = { routeViewModel.refreshBoard(settledTab.boardUrl) },
                            onSortClick = {
                                routeViewModel.openSortBottomSheet(settledTab.boardUrl)
                            },
                            onPostClick = {
                                routeViewModel.postDialogActionsFor(settledTab.boardUrl)
                                    .showDialog()
                            },
                        )
                    }
                },
                floatingActionButtonPosition = FabPosition.End,
            ) { innerPadding ->
                // 2段展開時高さを下限に保つことで、1段合体時のリスト先頭ジャンプを防ぐ。
                val effectiveListTopPadding = maxOf(
                    innerPadding.calculateTopPadding(),
                    listTopPadding,
                )
                // --- Board pager ---
                HorizontalPager(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .graphicsLayer {
                            translationX = pagerOverscrollEffect.offsetPx
                        },
                    state = pagerState,
                    key = { page ->
                        tabs.getOrNull(page)?.let(getKey)
                            ?: PagerFallbackKey(pagerSnapshotRevision, page)
                    },
                    pageSpacing = 32.dp,
                    userScrollEnabled = false,
                ) { page ->
                    val tab = tabs.getOrNull(page) ?: return@HorizontalPager
                    val uiState by routeViewModel.uiStateFor(tab.boardUrl).collectAsState()
                    val tabKey = getKey(tab)
                    val listState = listStates.getOrPut(tabKey) {
                        LazyListState(
                            firstVisibleItemIndex = tab.firstVisibleItemIndex,
                            firstVisibleItemScrollOffset = tab.firstVisibleItemScrollOffset,
                        )
                    }
                    val isActive = pagerState.settledPage == page

                    ObserveScrollPositionPersistence(
                        tabKey = tabKey,
                        listState = listState,
                        isActive = isActive,
                        onSave = { index, offset ->
                            tabSessionStore.updateBoardScrollPosition(tab.boardUrl, index, offset)
                        },
                    )

                    val contentModifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (isActive) {
                                Modifier.nestedScroll(chromeScrollController.nestedScrollConnection)
                            } else {
                                Modifier
                            },
                        )

                    // --- Board content ---
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .shadow(
                                elevation = 4.dp,
                                shape = RectangleShape,
                                clip = false,
                            )
                            .background(MaterialTheme.colorScheme.surface),
                    ) {
                        LaunchedEffect(uiState.pendingToastResId) {
                            uiState.pendingToastResId?.let { resId ->
                                Toast.makeText(context, resId, Toast.LENGTH_SHORT).show()
                                routeViewModel.consumeToast(tab.boardUrl)
                            }
                        }
                        LaunchedEffect(uiState.resetScroll) {
                            if (uiState.resetScroll) {
                                listState.scrollToItem(0)
                                tabSessionStore.updateBoardScrollPosition(uiState.boardInfo.url, 0, 0)
                                routeViewModel.consumeResetScroll(tab.boardUrl)
                            }
                        }
                        BoardScreen(
                            modifier = contentModifier,
                            contentPadding = PaddingValues(
                                top = effectiveListTopPadding,
                                bottom = listBottomPadding,
                            ),
                            threads = uiState.threads ?: emptyList(),
                            onClick = { threadInfo -> openThread(uiState.boardInfo, threadInfo) },
                            onLongClick = { threadInfo ->
                                routeViewModel.openThreadInfoSheet(tab.boardUrl, threadInfo)
                            },
                            isRefreshing = uiState.isLoading,
                            onRefresh = { routeViewModel.refreshBoard(tab.boardUrl) },
                            listState = listState,
                            gestureSettings = uiState.gestureSettings,
                            onGestureAction = { action ->
                                dispatchCommonGestureAction(
                                    action = action,
                                    handlers = CommonGestureActionHandlers(
                                        onRefresh = { routeViewModel.refreshBoard(tab.boardUrl) },
                                        onPostOrCreateThread = {
                                            routeViewModel.postDialogActionsFor(tab.boardUrl)
                                                .showDialog()
                                        },
                                        onSearch = {
                                            routeViewModel.setSearchMode(tab.boardUrl, true)
                                        },
                                        onOpenTabList = { showTabListSheet = true },
                                        onOpenBookmarkList = {
                                            navController.navigate(AppRoute.BookmarkList)
                                        },
                                        onOpenBoardList = {
                                            navController.navigate(AppRoute.ServiceList)
                                        },
                                        onOpenHistory = {
                                            navController.navigate(AppRoute.HistoryList)
                                        },
                                        onOpenNewTab = { showUrlDialog = true },
                                        // タブ切替は下部横スワイプ帯へ集約し、本文の横ジェスチャーでは変更しない。
                                        onSwitchToNextTab = {},
                                        onSwitchToPreviousTab = {},
                                        onCloseTab = {
                                            if (uiState.boardInfo.url.isNotBlank()) {
                                                tabSessionStore.closeBoardTabByUrl(
                                                    uiState.boardInfo.url,
                                                )
                                            }
                                        },
                                    ),
                                )
                            },
                            searchQuery = "",
                        )
                        if (!isSearchOverlayOpen) {
                            ThreadInfoBottomSheet(
                                showThreadInfoSheet = uiState.showThreadInfoSheet,
                                onDismissRequest = { routeViewModel.closeThreadInfoSheet(tab.boardUrl) },
                                threadInfo = uiState.threadInfoSheetTarget,
                                boardInfo = uiState.boardInfo,
                                navController = navController,
                                tabSessionStore = tabSessionStore,
                                currentScreenRoute = boardRoute,
                                showBoardAction = false,
                                bookmarkStatus = uiState.threadInfoBookmarkStatusState,
                                onBookmarkClick = {
                                    routeViewModel.openThreadInfoBookmarkSheet(tab.boardUrl)
                                },
                            )
                        }
                        BoardInfoBottomSheet(
                            showBoardInfoSheet = uiState.showBoardInfoSheet,
                            onDismissRequest = { routeViewModel.closeBoardInfoSheet(tab.boardUrl) },
                            boardName = uiState.boardInfo.name,
                            serviceName = uiState.serviceName,
                            boardUrl = uiState.boardInfo.url,
                            bookmarkStatus = uiState.bookmarkStatusState,
                            onBookmarkClick = {
                                routeViewModel.openBookmarkSheet(tab.boardUrl)
                            },
                        )
                    }
                }
            }

            // --- Fullscreen search overlay ---
            BoardSearchOverlay(
                searchBarState = searchBarState,
                boardName = settledUiState.boardInfo.name,
                query = settledUiState.searchQuery,
                onQueryChange = { newQuery ->
                    if (newQuery != settledUiState.searchQuery) {
                        routeViewModel.updateSearchInput(
                            settledTab.boardUrl,
                            TextFieldValue(
                                text = newQuery,
                                selection = TextRange(newQuery.length),
                            ),
                        )
                    }
                },
                onCloseSearch = {
                    coroutineScope.launch { searchBarState.animateToCollapsed() }
                },
                onVoiceSearchClick = launchVoiceSearch,
            ) {
                BoardSearchResultContainer(
                    query = settledUiState.searchQuery,
                    hasMatches = settledUiState.searchResultThreads.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) {
                    BoardScreen(
                        modifier = Modifier.fillMaxSize(),
                        threads = settledUiState.searchResultThreads,
                        onClick = { threadInfo ->
                            routeViewModel.setSearchMode(settledTab.boardUrl, false)
                            openThread(settledUiState.boardInfo, threadInfo)
                        },
                        onLongClick = { threadInfo ->
                            routeViewModel.openThreadInfoSheet(settledTab.boardUrl, threadInfo)
                        },
                        isRefreshing = false,
                        onRefresh = {},
                        searchQuery = settledUiState.searchQuery,
                        contentPadding = PaddingValues(0.dp),
                    )
                }
                // フルスクリーン検索ダイアログ内から開くシートは同一ダイアログ階層へ配置して前面に表示する。
                ThreadInfoBottomSheet(
                    showThreadInfoSheet = settledUiState.showThreadInfoSheet,
                    onDismissRequest = { routeViewModel.closeThreadInfoSheet(settledTab.boardUrl) },
                    threadInfo = settledUiState.threadInfoSheetTarget,
                    boardInfo = settledUiState.boardInfo,
                    navController = navController,
                    tabSessionStore = tabSessionStore,
                    currentScreenRoute = boardRoute,
                    showBoardAction = false,
                    bookmarkStatus = settledUiState.threadInfoBookmarkStatusState,
                    onBookmarkClick = {
                        routeViewModel.openThreadInfoBookmarkSheet(settledTab.boardUrl)
                    },
                )
                BookmarkSheetHost(
                    sheetState = threadInfoBookmarkSheetState,
                    holder = routeViewModel.threadInfoBookmarkSheetHolderFor(settledTab.boardUrl),
                    uiState = settledUiState.threadInfoBookmarkSheetState,
                )
            }

            // --- Overlays ---
            BookmarkSheetHost(
                sheetState = bookmarkSheetState,
                holder = routeViewModel.bookmarkSheetHolderFor(settledTab.boardUrl),
                uiState = settledUiState.bookmarkSheetState,
            )
            if (!isSearchOverlayOpen) {
                BookmarkSheetHost(
                    sheetState = threadInfoBookmarkSheetState,
                    holder = routeViewModel.threadInfoBookmarkSheetHolderFor(settledTab.boardUrl),
                    uiState = settledUiState.threadInfoBookmarkSheetState,
                )
            }

            val sortSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            if (settledUiState.showSortSheet) {
                SortBottomSheet(
                    sheetState = sortSheetState,
                    onDismissRequest = { routeViewModel.closeSortBottomSheet(settledTab.boardUrl) },
                    sortKeys = settledUiState.sortKeys,
                    currentSortKey = settledUiState.currentSortKey,
                    isSortAscending = settledUiState.isSortAscending,
                    onSortKeySelected = { routeViewModel.setSortKey(settledTab.boardUrl, it) },
                    onToggleSortOrder = { routeViewModel.toggleSortOrder(settledTab.boardUrl) },
                )
            }

            val postDialogState = settledUiState.postDialogState
            if (postDialogState.isDialogVisible) {
                PostDialog(
                    uiState = postDialogState,
                    onDismissRequest = {
                        routeViewModel.postDialogActionsFor(settledTab.boardUrl).hideDialog()
                    },
                    onAction = { action ->
                        when (action) {
                            is PostDialogAction.ChangeName ->
                                routeViewModel.postDialogActionsFor(settledTab.boardUrl)
                                    .updateName(action.value)

                            is PostDialogAction.ChangeMail ->
                                routeViewModel.postDialogActionsFor(settledTab.boardUrl)
                                    .updateMail(action.value)

                            is PostDialogAction.ChangeTitle ->
                                routeViewModel.postDialogActionsFor(settledTab.boardUrl)
                                    .updateTitle(action.value)

                            is PostDialogAction.ChangeMessage ->
                                routeViewModel.postDialogActionsFor(settledTab.boardUrl)
                                    .updateMessage(action.value)

                            is PostDialogAction.SelectNameHistory ->
                                routeViewModel.postDialogActionsFor(settledTab.boardUrl)
                                    .selectNameHistory(action.value)

                            is PostDialogAction.SelectMailHistory ->
                                routeViewModel.postDialogActionsFor(settledTab.boardUrl)
                                    .selectMailHistory(action.value)

                            is PostDialogAction.DeleteNameHistory ->
                                routeViewModel.postDialogActionsFor(settledTab.boardUrl)
                                    .deleteNameHistory(action.value)

                            is PostDialogAction.DeleteMailHistory ->
                                routeViewModel.postDialogActionsFor(settledTab.boardUrl)
                                    .deleteMailHistory(action.value)

                            PostDialogAction.Post -> {
                                parseBoardUrl(settledUiState.boardInfo.url)?.let { (host, boardKey) ->
                                    routeViewModel.postDialogActionsFor(settledTab.boardUrl)
                                        .postFirstPhase(
                                            host,
                                            boardKey,
                                            threadKey = null,
                                            baseResCount = null,
                                        )
                                }
                            }
                        }
                    },
                    onImageUpload = { uri ->
                        routeViewModel.uploadPostDialogImage(settledTab.boardUrl, context, uri)
                    },
                    onImageUrlClick = { urls, tappedIndex, transitionNamespace ->
                        val route = buildImageViewerRoute(
                            imageUrls = urls,
                            tappedIndex = tappedIndex,
                            transitionNamespace = transitionNamespace,
                        )
                        route?.let(navController::navigate)
                    },
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    mode = PostDialogMode.NewThread,
                )
            }

            if (postDialogState.isConfirmationScreen) {
                postDialogState.postConfirmation?.let { confirmationData ->
                    ResponseWebViewDialog(
                        htmlContent = confirmationData.html,
                        onDismissRequest = {
                            routeViewModel.postDialogActionsFor(settledTab.boardUrl)
                                .hideConfirmationScreen()
                        },
                        onConfirm = {
                            parseBoardUrl(settledUiState.boardInfo.url)?.let { (host, boardKey) ->
                                routeViewModel.postDialogActionsFor(settledTab.boardUrl)
                                    .postSecondPhase(
                                        host,
                                        boardKey,
                                        threadKey = null,
                                        confirmationData = confirmationData,
                                        baseResCount = null,
                                    )
                            }
                        },
                        title = "書き込み確認",
                        confirmButtonText = "書き込む",
                    )
                }
            }

            if (postDialogState.showErrorWebView) {
                ResponseWebViewDialog(
                    htmlContent = postDialogState.errorHtmlContent,
                    onDismissRequest = {
                        routeViewModel.postDialogActionsFor(settledTab.boardUrl).hideErrorWebView()
                    },
                    title = "応答結果",
                    onConfirm = null,
                )
            }

            if (postDialogState.isPosting) {
                PostingDialog()
            }

            if (showTabListSheet) {
                TabsBottomSheet(
                    sheetState = tabListSheetState,
                    tabSessionStore = tabSessionStore,
                    navController = navController,
                    onDismissRequest = { showTabListSheet = false },
                    initialPage = 0,
                    currentScreenRoute = boardRoute,
                )
            }

            if (showUrlDialog) {
                BbsUrlOpenDialogHost(
                    currentScreenRoute = boardRoute,
                    tabSessionStore = tabSessionStore,
                    navController = navController,
                    onDismissRequest = { showUrlDialog = false },
                )
            }

            // サイドバーから非表示中タブの「詳細」を開いた場合の専用シートとブックマークホスト。
            val detailTargetUrl = sidebarDetailBoardUrl
            if (detailTargetUrl != null && tabs.any { it.boardUrl == detailTargetUrl }) {
                val detailUiState by routeViewModel.uiStateFor(detailTargetUrl).collectAsState()
                BoardInfoBottomSheet(
                    showBoardInfoSheet = true,
                    onDismissRequest = { sidebarDetailBoardUrl = null },
                    boardName = detailUiState.boardInfo.name,
                    serviceName = detailUiState.serviceName,
                    boardUrl = detailUiState.boardInfo.url,
                    bookmarkStatus = detailUiState.bookmarkStatusState,
                    onBookmarkClick = {
                        routeViewModel.openBookmarkSheet(detailTargetUrl)
                    },
                )
                BookmarkSheetHost(
                    sheetState = sidebarBookmarkSheetState,
                    holder = routeViewModel.bookmarkSheetHolderFor(detailTargetUrl),
                    uiState = detailUiState.bookmarkSheetState,
                )
            }

            BoardTabSidebar(
                railState = sidebarRailState,
                tabs = tabs,
                selectedBoardUrl = sidebarSelectedBoardUrl,
                onClose = {
                    coroutineScope.launch { sidebarRailState.collapse() }
                },
                // 新規板追加の遷移先は後続タスクで接続する。
                onOpenNewBoardClick = {},
                onSelectTab = { tab ->
                    tabSessionStore.selectBoardTab(tab.boardUrl)
                    coroutineScope.launch { sidebarRailState.collapse() }
                },
                onDetailClick = { tab ->
                    if (tab.boardUrl == settledTab.boardUrl) {
                        routeViewModel.openBoardInfoSheet(tab.boardUrl)
                    } else {
                        sidebarDetailBoardUrl = tab.boardUrl
                    }
                },
                onCloseTab = { tab ->
                    if (sidebarDetailBoardUrl == tab.boardUrl) {
                        sidebarDetailBoardUrl = null
                    }
                    tabSessionStore.closeBoardTab(tab)
                },
                onReorderTabs = { orderedBoardUrls ->
                    tabSessionStore.reorderBoardTabs(orderedBoardUrls)
                },
            )
        }
    }
}

/**
 * 画面下部の横スワイプ帯で開始された水平ドラッグだけを拾って板タブ Pager を操作する。
 *
 * タップや縦スクロールは消費せず子要素（スレッド一覧やツールバーボタン）へ通し、
 * 帯エリア内で横移動が touchSlop を先に超えた場合のみ Pager とラバーバンド効果へ委譲する。
 */
private fun Modifier.boardBottomTabSwipe(
    enabled: Boolean,
    isRtl: Boolean,
    bottomInsetPx: Float,
    zoneHeightPx: Float,
    scrollableState: ScrollableState,
    overscrollEffect: PagerRubberBandOverscrollEffect,
    flingBehavior: FlingBehavior,
    scope: CoroutineScope,
): Modifier = pointerInput(
    enabled,
    isRtl,
    bottomInsetPx,
    zoneHeightPx,
    scrollableState,
    overscrollEffect,
    flingBehavior,
) {
    if (!enabled) {
        return@pointerInput
    }
    val touchSlop = viewConfiguration.touchSlop
    val directionSign = if (isRtl) 1f else -1f

    awaitEachGesture {
        // --- Hit zone check ---
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val zoneBottomPx = size.height - bottomInsetPx
        val zoneTopPx = zoneBottomPx - zoneHeightPx
        if (down.position.y !in zoneTopPx..zoneBottomPx) {
            return@awaitEachGesture
        }

        // --- Direction lock ---
        val velocityTracker = VelocityTracker().apply {
            addPosition(down.uptimeMillis, down.position)
        }
        var totalDx = 0f
        var totalDy = 0f
        var isHorizontalDrag = false
        var activePointerId = down.id

        while (!isHorizontalDrag) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == activePointerId }
                ?: event.changes.firstOrNull { it.pressed }
                ?: return@awaitEachGesture
            activePointerId = change.id
            if (!change.pressed) {
                // touchSlop 未満で指が離れたため、タップとして子要素へそのまま通す。
                return@awaitEachGesture
            }
            val delta = change.positionChange()
            totalDx += delta.x
            totalDy += delta.y
            velocityTracker.addPosition(change.uptimeMillis, change.position)

            if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx)) {
                // 縦スクロール優先のため、横スワイプ判定を終了して LazyColumn へ委譲する。
                return@awaitEachGesture
            }
            if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy)) {
                isHorizontalDrag = true
                change.consume()
            }
        }

        // --- Horizontal pager drag & fling ---
        val dragDeltaChannel = Channel<Float>(Channel.UNLIMITED).apply {
            trySend(totalDx)
        }
        val dragJob = scope.launch {
            try {
                scrollableState.scroll(MutatePriority.UserInput) {
                    for (dx in dragDeltaChannel) {
                        overscrollEffect.applyToScroll(
                            delta = Offset(dx, 0f),
                            source = NestedScrollSource.UserInput,
                        ) { scrollDelta ->
                            val consumed = scrollBy(scrollDelta.x * directionSign)
                            Offset(consumed * directionSign, 0f)
                        }
                    }
                }
            } catch (_: CancellationException) {
                // ドラッグ中断時は後続の復帰処理へ進める。
            }
        }

        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == activePointerId }
                    ?: break
                if (!change.pressed) {
                    change.consume()
                    break
                }
                val delta = change.positionChange()
                if (delta.x != 0f) {
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    dragDeltaChannel.trySend(delta.x)
                    change.consume()
                }
            }
        } finally {
            dragDeltaChannel.close()
            val velocityX = velocityTracker.calculateVelocity().x
            scope.launch {
                dragJob.join()
                overscrollEffect.applyToFling(Velocity(velocityX, 0f)) { remaining ->
                    var remainingScrollVelocity = remaining.x * directionSign
                    scrollableState.scroll(MutatePriority.UserInput) {
                        with(flingBehavior) {
                            remainingScrollVelocity = performFling(remainingScrollVelocity)
                        }
                    }
                    Velocity(remainingScrollVelocity * directionSign, 0f)
                }
            }
        }
    }
}

private val BOARD_BOTTOM_SWIPE_ZONE_HEIGHT = 88.dp
private val PAGER_RUBBER_BAND_RESISTANCE = 64.dp
