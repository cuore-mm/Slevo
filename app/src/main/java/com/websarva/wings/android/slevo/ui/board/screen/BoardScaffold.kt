package com.websarva.wings.android.slevo.ui.board.screen

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.websarva.wings.android.slevo.R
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
import com.websarva.wings.android.slevo.ui.board.components.BoardTabTitleCard
import com.websarva.wings.android.slevo.ui.board.components.BoardToolBar
import com.websarva.wings.android.slevo.ui.board.dialog.BoardToolbarOverflowMenu
import com.websarva.wings.android.slevo.ui.board.viewmodel.BoardRouteViewModel
import com.websarva.wings.android.slevo.ui.common.PostDialog
import com.websarva.wings.android.slevo.ui.common.PostDialogMode
import com.websarva.wings.android.slevo.ui.common.PostingDialog
import com.websarva.wings.android.slevo.ui.common.SearchBottomBar
import com.websarva.wings.android.slevo.ui.common.bookmark.BookmarkSheetHost
import com.websarva.wings.android.slevo.ui.common.interaction.CommonGestureActionHandlers
import com.websarva.wings.android.slevo.ui.common.interaction.dispatchCommonGestureAction
import com.websarva.wings.android.slevo.ui.common.postdialog.PostDialogAction
import com.websarva.wings.android.slevo.ui.navigation.AppRoute
import com.websarva.wings.android.slevo.ui.navigation.buildImageViewerRoute
import com.websarva.wings.android.slevo.ui.navigation.navigateToThreadScreen
import com.websarva.wings.android.slevo.ui.tabs.TabsBottomSheet
import com.websarva.wings.android.slevo.ui.tabs.model.BoardTabInfo
import com.websarva.wings.android.slevo.ui.tabs.store.TabSessionStore
import com.websarva.wings.android.slevo.ui.thread.dialog.ResponseWebViewDialog
import com.websarva.wings.android.slevo.ui.thread.sheet.ThreadInfoBottomSheet
import com.websarva.wings.android.slevo.ui.util.parseBoardUrl
import com.websarva.wings.android.slevo.ui.util.rememberBottomBarActionVisibility
import kotlinx.coroutines.launch

/**
 * 板画面の表示とタブ解決をまとめて行う。
 *
 * URL検証に成功した場合のみタブを保存し、無効URLは保存せずに戻る。
 * 板画面固有の Scaffold とボトムバーを所有し、タブごとの Pager と画面内シートを構成する。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun BoardScaffold(
    boardRoute: AppRoute.Board,
    navController: NavHostController,
    tabSessionStore: TabSessionStore,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    // --- Tab/state ---
    val routeViewModel: BoardRouteViewModel = hiltViewModel()
    val boardPresentationState by tabSessionStore.boardPresentationState.collectAsState()
    val threadPresentationState by tabSessionStore.threadPresentationState.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val selectedThread = (threadPresentationState.selection as? TabSelectionResolution.Selected)
        ?.key
        ?.let { key -> threadPresentationState.tabs.firstOrNull { it.id.value == key } }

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
            boardName = boardRoute.boardName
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
                boardUrl = info.url
            )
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
    val selectedKey = (boardPresentationState.selection as? TabSelectionResolution.Selected)?.key

    if (tabs.isNotEmpty()) {
        // --- Pager state ---
        val pagerState = rememberPagerState(
            initialPage = selectedPage.takeIf { it in tabs.indices } ?: 0,
            pageCount = { tabs.size },
        )
        val pagerSnapshotRevision = remember(tabs) { Any() }
        val actionProgressStates = remember { mutableMapOf<String, MutableState<Float>>() }

        SideEffect {
            val currentKeys = tabs.map(getKey).toSet()
            actionProgressStates.keys.retainAll(currentKeys)
        }

        SyncBbsTabPager(
            pagerState = pagerState,
            tabs = tabs,
            displayDecision = displayDecision,
            selectedKey = selectedKey,
            getKey = getKey,
            animateAdjacentSelection = false,
            onTabSelected = { tabSessionStore.selectBoardTab(it.boardUrl) },
            animateToPageFlow = tabSessionStore.boardPageAnimation,
        )

        // --- Shared overlays and controller state ---
        val bookmarkSheetState = rememberModalBottomSheetState()
        val threadInfoBookmarkSheetState = rememberModalBottomSheetState()
        val tabListSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var showTabListSheet by rememberSaveable { mutableStateOf(false) }
        var showUrlDialog by rememberSaveable { mutableStateOf(false) }
        val coroutineScopeForPager = coroutineScope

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
        val settledProgress =
            actionProgressStates.getOrPut(settledTabKey) { mutableFloatStateOf(1f) }
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val rubberBandResistancePx = with(LocalDensity.current) {
            PAGER_RUBBER_BAND_RESISTANCE.toPx()
        }
        val pagerOverscrollEffect = remember(pagerState, rubberBandResistancePx, tabs.size) {
            PagerRubberBandOverscrollEffect(
                scope = coroutineScopeForPager,
                resistanceLimitPx = rubberBandResistancePx,
            )
        }
        LaunchedEffect(pagerOverscrollEffect, settledUiState.isTabSwipeEnabled) {
            if (!settledUiState.isTabSwipeEnabled) {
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
        val controllerModifier = Modifier
            .overscroll(pagerOverscrollEffect)
            .scrollable(
                state = controllerState,
                orientation = Orientation.Horizontal,
                overscrollEffect = pagerOverscrollEffect,
                enabled = settledUiState.isTabSwipeEnabled,
                reverseDirection = !isRtl,
                flingBehavior = PagerDefaults.flingBehavior(state = pagerState),
            )

        // --- Scaffold ---
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                bottomBar = {
                    BoardRouteBottomBar(
                        modifier = controllerModifier,
                        isSearchMode = settledUiState.isSearchActive,
                        onCloseSearch = { routeViewModel.setSearchMode(settledTab.boardUrl, false) },
                        searchContent = { modifier, closeSearch ->
                            SearchBottomBar(
                                modifier = modifier,
                                searchInputValue = settledUiState.searchInputValue,
                                onSearchInputChange = {
                                    routeViewModel.updateSearchInput(settledTab.boardUrl, it)
                                },
                                onCloseSearch = closeSearch,
                                placeholderResId = R.string.search_in_board,
                            )
                        },
                        defaultContent = { modifier ->
                            val openSelectedThread: () -> Unit = {
                                selectedThread?.let { thread ->
                                    coroutineScope.launch {
                                        val route = tabSessionStore.normalizeThreadRouteForNavigation(
                                            AppRoute.Thread(
                                                threadKey = thread.threadKey,
                                                boardUrl = thread.boardUrl,
                                                boardName = thread.boardName,
                                                boardId = thread.boardId,
                                                threadTitle = thread.title,
                                                resCount = thread.resCount,
                                            ),
                                        )
                                        val index = tabSessionStore.registerAndSelectThreadRoute(route)
                                        if (index >= 0) navController.navigateToThreadScreen(route)
                                    }
                                }
                                Unit
                            }
                            BoardToolBar(
                                modifier = modifier,
                                onSortClick = { routeViewModel.openSortBottomSheet(settledTab.boardUrl) },
                                onPostClick = {
                                    routeViewModel.postDialogActionsFor(settledTab.boardUrl).showDialog()
                                },
                                onSearchClick = {
                                    routeViewModel.setSearchMode(settledTab.boardUrl, true)
                                },
                                onMoreClick = { routeViewModel.openMoreSheet(settledTab.boardUrl) },
                                actionsProgress = if (settledUiState.isSearchActive) {
                                    0f
                                } else {
                                    settledProgress.value
                                },
                                canOpenThread = selectedThread != null,
                                onOpenThreadClick = openSelectedThread,
                                titleContent = { titleModifier ->
                                    BoardPagerTitleCards(
                                        modifier = titleModifier,
                                        pagerState = pagerState,
                                        tabs = tabs,
                                        getUiState = { tab -> routeViewModel.uiStateFor(tab.boardUrl) },
                                        getActionProgress = { tab ->
                                            actionProgressStates.getOrPut(tab.boardUrl) {
                                                mutableFloatStateOf(1f)
                                            }.value
                                        },
                                        overscrollOffsetPx = { pagerOverscrollEffect.offsetPx },
                                        titleCard = { tab, uiState, actionProgress, cardModifier, openTabListSheet ->
                                            BoardTabTitleCard(
                                                modifier = cardModifier,
                                                tab = tab,
                                                uiState = uiState,
                                                actionProgress = actionProgress,
                                                onTitleClick = {
                                                    openTabListSheet()
                                                },
                                                onTitleLongClick = { selectedTab ->
                                                    routeViewModel.openBoardInfoSheet(selectedTab.boardUrl)
                                                },
                                                onBookmarkClick = { selectedTab ->
                                                    routeViewModel.openBookmarkSheet(selectedTab.boardUrl)
                                                },
                                                onRefreshClick = { selectedTab ->
                                                    routeViewModel.refreshBoard(selectedTab.boardUrl)
                                                },
                                            )
                                        },
                                        openTabListSheet = { showTabListSheet = true },
                                    )
                                },
                            )
                        },
                    )
                },
            ) { innerPadding ->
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
                    val listState = remember(tabKey) {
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

                    val actionProgressState =
                        actionProgressStates.getOrPut(tabKey) { mutableFloatStateOf(1f) }
                    val actionVisibility = rememberBottomBarActionVisibility(
                        progress = actionProgressState,
                        scrollEnabled = true,
                    )
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(actionVisibility.nestedScrollConnection)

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
                            contentPadding = innerPadding,
                            threads = uiState.threads ?: emptyList(),
                            onClick = { threadInfo ->
                                coroutineScope.launch {
                                    val route = tabSessionStore.normalizeThreadRouteForNavigation(
                                        AppRoute.Thread(
                                            threadKey = threadInfo.key,
                                            boardUrl = uiState.boardInfo.url,
                                            boardName = uiState.boardInfo.name,
                                            boardId = uiState.boardInfo.boardId,
                                            threadTitle = threadInfo.title,
                                            resCount = threadInfo.resCount
                                        )
                                    )
                                    val index = tabSessionStore.registerAndSelectThreadRoute(route)
                                    if (index >= 0) navController.navigateToThreadScreen(route)
                                }
                            },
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
                                            routeViewModel.postDialogActionsFor(tab.boardUrl).showDialog()
                                        },
                                        onSearch = { routeViewModel.setSearchMode(tab.boardUrl, true) },
                                        onOpenTabList = { showTabListSheet = true },
                                        onOpenBookmarkList = { navController.navigate(AppRoute.BookmarkList) },
                                        onOpenBoardList = { navController.navigate(AppRoute.ServiceList) },
                                        onOpenHistory = { navController.navigate(AppRoute.HistoryList) },
                                        onOpenNewTab = { showUrlDialog = true },
                                        // タブ切替は下部コントローラーへ集約し、本文の横ジェスチャーでは変更しない。
                                        onSwitchToNextTab = {},
                                        onSwitchToPreviousTab = {},
                                        onCloseTab = {
                                            if (uiState.boardInfo.url.isNotBlank()) {
                                                tabSessionStore.closeBoardTabByUrl(uiState.boardInfo.url)
                                            }
                                        },
                                    ),
                                )
                            },
                            searchQuery = uiState.searchQuery,
                        )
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

            // --- Overlays ---
            BoardStatusBarProtection()
            BookmarkSheetHost(
                sheetState = bookmarkSheetState,
                holder = routeViewModel.bookmarkSheetHolderFor(settledTab.boardUrl),
                uiState = settledUiState.bookmarkSheetState,
            )
            BookmarkSheetHost(
                sheetState = threadInfoBookmarkSheetState,
                holder = routeViewModel.threadInfoBookmarkSheetHolderFor(settledTab.boardUrl),
                uiState = settledUiState.threadInfoBookmarkSheetState,
            )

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

            if (settledUiState.showMoreSheet) {
                BoardToolbarOverflowMenu(
                    onDismissRequest = { routeViewModel.closeMoreSheet(settledTab.boardUrl) },
                    onBookmarkClick = {
                        routeViewModel.closeMoreSheet(settledTab.boardUrl)
                        navController.navigate(AppRoute.BookmarkList)
                    },
                    onBoardListClick = {
                        routeViewModel.closeMoreSheet(settledTab.boardUrl)
                        navController.navigate(AppRoute.ServiceList)
                    },
                    onHistoryClick = {
                        routeViewModel.closeMoreSheet(settledTab.boardUrl)
                        navController.navigate(AppRoute.HistoryList)
                    },
                    onSettingsClick = {
                        routeViewModel.closeMoreSheet(settledTab.boardUrl)
                        navController.navigate(AppRoute.SettingsHome)
                    },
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
                    mode = PostDialogMode.NewThread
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
                        confirmButtonText = "書き込む"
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
                    onConfirm = null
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
        }
    } else if (displayDecision is TabDisplayDecision.Loading) {
        // 初回 canonical snapshot 前だけローディング表示を出す。
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) {
            androidx.compose.material3.CircularProgressIndicator()
        }
    } else {
        // Empty は onEmptyTabs の navigation に委譲し、tab content は構成しない。
        Box(modifier = Modifier.fillMaxSize())
    }
}

/**
 * ルート下部バーの占有領域を避けつつ板画面を配置する。
 *
 * 板画面のボトムバーが navigation bar インセットを二重に受けないよう、
 * ルート下部バー分の領域を消費してから内容を描画する。
 */
@Composable
internal fun BoardRouteChromeContainer(
    appChromePadding: PaddingValues,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(appChromePadding)
            .consumeWindowInsets(appChromePadding),
    ) {
        content()
    }
}

/**
 * 検索中と通常時の板画面下部コントローラーを切り替える。
 *
 * 受け取った modifier は通常表示と検索表示の両方へ適用し、外部 Pager のドラッグ領域を維持する。
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun BoardRouteBottomBar(
    modifier: Modifier = Modifier,
    isSearchMode: Boolean,
    onCloseSearch: () -> Unit,
    searchContent: @Composable (modifier: Modifier, closeSearch: () -> Unit) -> Unit,
    defaultContent: @Composable (modifier: Modifier) -> Unit,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    // Material 3 の BottomAppBar が navigation bar Insets を所有し、検索時だけ IME を追加する。
    val searchModifier = Modifier.imePadding()
    val defaultModifier = Modifier

    val closeSearch: () -> Unit = {
        keyboardController?.hide()
        focusManager.clearFocus()
        onCloseSearch()
    }

    BackHandler(enabled = isSearchMode) {
        closeSearch()
    }

    AnimatedContent(
        modifier = modifier,
        targetState = isSearchMode,
        transitionSpec = {
            slideInVertically { it } + fadeIn() togetherWith
                    slideOutVertically { it } + fadeOut()
        },
        label = "BoardBottomBarAnimation",
    ) { searchMode ->
        if (searchMode) {
            searchContent(searchModifier, closeSearch)
        } else {
            defaultContent(defaultModifier)
        }
    }
}

/**
 * 板画面のステータスバー領域に半透明の視認性保護背景を描画する。
 *
 * 背景とコンテンツの edge-to-edge 描画は維持し、ステータスバーのアイコンと時刻だけを
 * テーマ連動の surface 色で読みやすくする。
 */
@Composable
private fun BoardStatusBarProtection() {
    val surfaceColor = MaterialTheme.colorScheme.surface
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.statusBars)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        surfaceColor.copy(alpha = 0.92f),
                        surfaceColor.copy(alpha = 0.76f),
                    )
                )
            )
    )
}

private val PAGER_RUBBER_BAND_RESISTANCE = 64.dp
