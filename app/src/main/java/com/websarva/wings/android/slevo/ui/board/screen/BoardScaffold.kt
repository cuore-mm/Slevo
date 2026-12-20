package com.websarva.wings.android.slevo.ui.board.screen

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.activity.compose.BackHandler
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.navigation.NavHostController
import com.websarva.wings.android.slevo.R
import com.websarva.wings.android.slevo.data.model.GestureAction
import com.websarva.wings.android.slevo.ui.bbsroute.BbsRouteScaffold
import com.websarva.wings.android.slevo.ui.bbsroute.TabSelectionResolution
import com.websarva.wings.android.slevo.ui.board.components.BoardTabTitleCard
import com.websarva.wings.android.slevo.ui.board.components.BoardToolBar
import com.websarva.wings.android.slevo.ui.board.dialog.BoardToolbarOverflowMenu
import com.websarva.wings.android.slevo.ui.common.GestureHintOverlay
import com.websarva.wings.android.slevo.ui.common.PostDialog
import com.websarva.wings.android.slevo.ui.common.PostDialogMode
import com.websarva.wings.android.slevo.ui.common.PostingDialog
import com.websarva.wings.android.slevo.ui.common.SlevoLazyColumnScrollbar
import com.websarva.wings.android.slevo.ui.common.VoiceSearchAction
import com.websarva.wings.android.slevo.ui.common.transition.BbsControllerSharedBoundsKey
import com.websarva.wings.android.slevo.ui.common.transition.bbsControllerActionsSharedBounds
import com.websarva.wings.android.slevo.ui.common.transition.bbsControllerSharedBounds
import com.websarva.wings.android.slevo.ui.common.interaction.CommonGestureActionHandlers
import com.websarva.wings.android.slevo.ui.common.interaction.ObserveGestureHintInvalidResetEffect
import com.websarva.wings.android.slevo.ui.common.interaction.dispatchCommonGestureAction
import com.websarva.wings.android.slevo.ui.common.interaction.executeGestureScrollAction
import com.websarva.wings.android.slevo.ui.navigation.AppRoute
import com.websarva.wings.android.slevo.ui.navigation.buildImageViewerRoute
import com.websarva.wings.android.slevo.ui.navigation.navigateToThreadScreen
import com.websarva.wings.android.slevo.ui.tabs.store.TabSessionStore
import com.websarva.wings.android.slevo.ui.thread.dialog.ResponseWebViewDialog
import com.websarva.wings.android.slevo.ui.thread.sheet.ThreadInfoBottomSheet
import com.websarva.wings.android.slevo.ui.common.postdialog.PostDialogAction
import com.websarva.wings.android.slevo.ui.util.GestureHint
import com.websarva.wings.android.slevo.ui.util.detectDirectionalGesture
import com.websarva.wings.android.slevo.ui.util.parseBoardUrl
import com.websarva.wings.android.slevo.ui.board.viewmodel.BoardRouteViewModel
import kotlinx.coroutines.launch
import slevo.composeapp.threadlist.ThreadListEvent
import slevo.composeapp.threadlist.ThreadListScreen

/**
 * 板画面の表示とタブ解決をまとめて行う。
 *
 * URL検証に成功した場合のみタブを保存し、無効URLは保存せずに戻る。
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
    val routeViewModel: BoardRouteViewModel = hiltViewModel()
    // --- Tab/state ---
    val boardPresentationState by tabSessionStore.boardPresentationState.collectAsState()
    val threadPresentationState by tabSessionStore.threadPresentationState.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val selectedThread = (threadPresentationState.selection as? TabSelectionResolution.Selected)
        ?.key
        ?.let { key -> threadPresentationState.tabs.firstOrNull { it.id.value == key } }

    LaunchedEffect(boardRoute, boardPresentationState) {
        if (boardPresentationState.selection is com.websarva.wings.android.slevo.ui.bbsroute.TabSelectionResolution.Loading ||
            boardPresentationState.selection is com.websarva.wings.android.slevo.ui.bbsroute.TabSelectionResolution.PendingMissing
        ) {
            return@LaunchedEffect
        }
        // route 引数は初期化入力・placeholder として扱い、既に有効な選択中タブがある場合は上書きしない。
        if (boardPresentationState.selection is com.websarva.wings.android.slevo.ui.bbsroute.TabSelectionResolution.Selected) {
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

    // --- Scaffold ---
    BbsRouteScaffold(
        route = boardRoute,
        tabSessionStore = tabSessionStore,
        navController = navController,
        presentationState = boardPresentationState,
        onEmptyTabs = { navController.navigateUp() },
        getUiState = { tab -> routeViewModel.uiStateFor(tab.boardUrl) },
        getBookmarkSheetHolder = { tab -> routeViewModel.bookmarkSheetHolderFor(tab.boardUrl) },
        getKey = { it.boardUrl },
        getScrollIndex = { it.firstVisibleItemIndex },
        getScrollOffset = { it.firstVisibleItemScrollOffset },
        updateScrollPosition = { tab, index, offset ->
            tabSessionStore.updateBoardScrollPosition(tab.boardUrl, index, offset)
        },
        onTabSelected = { tabSessionStore.selectBoardTab(it.boardUrl) },
        animateToPageFlow = tabSessionStore.boardPageAnimation,
        titleCard = { tab, uiState, actionProgress, isSharedTransitionCandidate, modifier, openTabListSheet ->
            BoardTabTitleCard(
                modifier = modifier.bbsControllerSharedBounds(
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    key = BbsControllerSharedBoundsKey.Board(tab.boardUrl),
                    enabled = isSharedTransitionCandidate,
                ),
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
        bottomBar = { tab, uiState, actionProgress, openTabListSheet, controllerModifier, titleContent ->
            // --- Search mode ---
            val focusManager = LocalFocusManager.current
            val keyboardController = LocalSoftwareKeyboardController.current
            val closeSearch: () -> Unit = {
                keyboardController?.hide()
                focusManager.clearFocus()
                routeViewModel.setSearchMode(tab.boardUrl, false)
            }
            BackHandler(enabled = uiState.isSearchActive) {
                closeSearch()
            }
            // --- Thread destination action ---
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
                modifier = controllerModifier,
                destinationModifier = selectedThread?.let { thread ->
                    Modifier.bbsControllerSharedBounds(
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        key = BbsControllerSharedBoundsKey.Thread(thread.id.value),
                        enabled = true,
                    )
                } ?: Modifier,
                actionsRowModifier = Modifier.bbsControllerActionsSharedBounds(
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                ),
                onSortClick = { routeViewModel.openSortBottomSheet(tab.boardUrl) },
                onPostClick = { routeViewModel.postDialogActionsFor(tab.boardUrl).showDialog() },
                onSearchClick = { routeViewModel.setSearchMode(tab.boardUrl, true) },
                onMoreClick = { routeViewModel.openMoreSheet(tab.boardUrl) },
                actionsProgress = if (uiState.isSearchActive) 0f else actionProgress,
                canOpenThread = selectedThread != null,
                onOpenThreadClick = openSelectedThread,
                titleContent = titleContent,
                isSearchActive = uiState.isSearchActive,
                searchQuery = uiState.searchQuery,
                onSearchQueryChange = { query ->
                    routeViewModel.updateSearchInput(
                        tab.boardUrl,
                        TextFieldValue(query, selection = TextRange(query.length)),
                    )
                },
                onCloseSearch = closeSearch,
                searchTrailingContent = {
                    VoiceSearchAction(
                        onRecognized = { recognized ->
                            routeViewModel.updateSearchInput(
                                tab.boardUrl,
                                TextFieldValue(recognized, selection = TextRange(recognized.length)),
                            )
                        },
                    )
                },
            )
        },
        content = { tab, uiState, listState, modifier, contentPadding, navController, openTabListSheet, openUrlDialog ->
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
            val threads = uiState.threads.orEmpty()
            var gestureHint by remember { mutableStateOf<GestureHint>(GestureHint.Hidden) }
            ObserveGestureHintInvalidResetEffect(
                isInvalid = gestureHint is GestureHint.Invalid,
                onReset = { gestureHint = GestureHint.Hidden },
            )
            val showScrollbar by remember(listState) {
                derivedStateOf { listState.canScrollForward || listState.canScrollBackward }
            }
            val gestureSettings = uiState.gestureSettings
            val listGestureModifier = Modifier.detectDirectionalGesture(
                enabled = gestureSettings.isEnabled,
                onGestureProgress = { direction ->
                    gestureHint = direction?.let { gesture ->
                        GestureHint.Direction(gesture, gestureSettings.assignments[gesture])
                    } ?: GestureHint.Hidden
                },
                onGestureInvalid = { gestureHint = GestureHint.Invalid },
            ) { direction ->
                val action = gestureSettings.assignments[direction]
                if (action == null) {
                    gestureHint = GestureHint.Direction(direction, null)
                    return@detectDirectionalGesture
                }
                gestureHint = GestureHint.Hidden
                if (action == GestureAction.ToTop || action == GestureAction.ToBottom) {
                    coroutineScope.launch {
                        executeGestureScrollAction(
                            action = action,
                            listState = listState,
                            fallbackItemCount = threads.size,
                        )
                    }
                } else {
                    dispatchCommonGestureAction(
                        action = action,
                        handlers = CommonGestureActionHandlers(
                            onRefresh = { routeViewModel.refreshBoard(tab.boardUrl) },
                            onPostOrCreateThread = { routeViewModel.postDialogActionsFor(tab.boardUrl).showDialog() },
                            onSearch = { routeViewModel.setSearchMode(tab.boardUrl, true) },
                            onOpenTabList = openTabListSheet,
                            onOpenBookmarkList = { navController.navigate(AppRoute.BookmarkList) },
                            onOpenBoardList = { navController.navigate(AppRoute.ServiceList) },
                            onOpenHistory = { navController.navigate(AppRoute.HistoryList) },
                            onOpenNewTab = openUrlDialog,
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
                }
            }
            /** 共有スレ一覧画面の操作を既存ViewModelへ接続する。 */
            fun onThreadListEvent(event: ThreadListEvent) {
                when (event) {
                    ThreadListEvent.Retry,
                    ThreadListEvent.Refresh,
                    -> routeViewModel.refreshBoard(tab.boardUrl)

                    ThreadListEvent.OpenSearch -> routeViewModel.setSearchMode(tab.boardUrl, true)
                    ThreadListEvent.CloseSearch -> routeViewModel.setSearchMode(tab.boardUrl, false)
                    is ThreadListEvent.SearchQueryChanged -> routeViewModel.updateSearchInput(
                        tab.boardUrl,
                        TextFieldValue(event.query, selection = TextRange(event.query.length)),
                    )

                    ThreadListEvent.OpenSortSheet -> routeViewModel.openSortBottomSheet(tab.boardUrl)
                    ThreadListEvent.CloseSortSheet -> routeViewModel.closeSortBottomSheet(tab.boardUrl)
                    is ThreadListEvent.SortKeySelected -> routeViewModel.setSortKey(tab.boardUrl, event.sortKey)
                    ThreadListEvent.ToggleSortOrder -> routeViewModel.toggleSortOrder(tab.boardUrl)
                }
            }
            val loadErrorMessage = stringResource(R.string.board_load_failed)
            ThreadListScreen(
                state = uiState.toThreadListUiState(loadErrorMessage),
                onEvent = ::onThreadListEvent,
                onThreadClick = { threadItem ->
                    coroutineScope.launch {
                        val route = tabSessionStore.normalizeThreadRouteForNavigation(
                            AppRoute.Thread(
                                threadKey = threadItem.key,
                                boardUrl = uiState.boardInfo.url,
                                boardName = uiState.boardInfo.name,
                                boardId = uiState.boardInfo.boardId,
                                threadTitle = threadItem.title,
                                resCount = threadItem.resCount,
                            ),
                        )
                        val index = tabSessionStore.registerAndSelectThreadRoute(route)
                        if (index >= 0) navController.navigateToThreadScreen(route)
                    }
                },
                onThreadLongClick = { threadItem ->
                    threads.firstOrNull { it.key == threadItem.key }?.let { threadInfo ->
                        routeViewModel.openThreadInfoSheet(tab.boardUrl, threadInfo)
                    }
                },
                modifier = modifier,
                showBottomBar = false,
                contentPadding = contentPadding,
                listState = listState,
                listModifier = listGestureModifier,
                listOverlay = { overlayState ->
                    val layoutDirection = LocalLayoutDirection.current
                    SlevoLazyColumnScrollbar(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = contentPadding.calculateTopPadding(),
                                bottom = contentPadding.calculateBottomPadding(),
                                end = contentPadding.calculateEndPadding(layoutDirection),
                            ),
                        state = overlayState,
                        enabled = showScrollbar,
                    ) {}
                    if (uiState.gestureSettings.showActionHints) {
                        GestureHintOverlay(state = gestureHint)
                    }
                },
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
             )
            BoardInfoBottomSheet(
                showBoardInfoSheet = uiState.showBoardInfoSheet,
                onDismissRequest = { routeViewModel.closeBoardInfoSheet(tab.boardUrl) },
                boardName = uiState.boardInfo.name,
                serviceName = uiState.serviceName,
                boardUrl = uiState.boardInfo.url,
            )
        },
        optionalSheetContent = { tab, uiState ->
            if (uiState.showMoreSheet) {
                BoardToolbarOverflowMenu(
                    onDismissRequest = { routeViewModel.closeMoreSheet(tab.boardUrl) },
                    onBookmarkClick = {
                        routeViewModel.closeMoreSheet(tab.boardUrl)
                        navController.navigate(AppRoute.BookmarkList)
                    },
                    onBoardListClick = {
                        routeViewModel.closeMoreSheet(tab.boardUrl)
                        navController.navigate(AppRoute.ServiceList)
                    },
                    onHistoryClick = {
                        routeViewModel.closeMoreSheet(tab.boardUrl)
                        navController.navigate(AppRoute.HistoryList)
                    },
                    onSettingsClick = {
                        routeViewModel.closeMoreSheet(tab.boardUrl)
                        navController.navigate(AppRoute.SettingsHome)
                    },
                )
            }

            val postDialogState = uiState.postDialogState
            if (postDialogState.isDialogVisible) {
                val context = LocalContext.current
                PostDialog(
                    uiState = postDialogState,
                    onDismissRequest = { routeViewModel.postDialogActionsFor(tab.boardUrl).hideDialog() },
                    onAction = { action ->
                        when (action) {
                            is PostDialogAction.ChangeName -> routeViewModel.postDialogActionsFor(tab.boardUrl).updateName(action.value)
                            is PostDialogAction.ChangeMail -> routeViewModel.postDialogActionsFor(tab.boardUrl).updateMail(action.value)
                            is PostDialogAction.ChangeTitle -> routeViewModel.postDialogActionsFor(tab.boardUrl).updateTitle(
                                action.value
                            )

                            is PostDialogAction.ChangeMessage -> routeViewModel.postDialogActionsFor(tab.boardUrl).updateMessage(
                                action.value
                            )

                            is PostDialogAction.SelectNameHistory -> routeViewModel.postDialogActionsFor(tab.boardUrl).selectNameHistory(
                                action.value
                            )

                            is PostDialogAction.SelectMailHistory -> routeViewModel.postDialogActionsFor(tab.boardUrl).selectMailHistory(
                                action.value
                            )

                            is PostDialogAction.DeleteNameHistory -> routeViewModel.postDialogActionsFor(tab.boardUrl).deleteNameHistory(
                                action.value
                            )

                            is PostDialogAction.DeleteMailHistory -> routeViewModel.postDialogActionsFor(tab.boardUrl).deleteMailHistory(
                                action.value
                            )

                            PostDialogAction.Post -> {
                                parseBoardUrl(uiState.boardInfo.url)?.let { (host, boardKey) ->
                                    routeViewModel.postDialogActionsFor(tab.boardUrl).postFirstPhase(
                                        host,
                                        boardKey,
                                        threadKey = null,
                                        baseResCount = null,
                                    )
                                }
                            }
                        }
                    },
                    onImageUpload = { uri -> routeViewModel.uploadPostDialogImage(tab.boardUrl, context, uri) },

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
                    onDismissRequest = { routeViewModel.postDialogActionsFor(tab.boardUrl).hideConfirmationScreen() },
                    onConfirm = {
                        parseBoardUrl(uiState.boardInfo.url)?.let { (host, boardKey) ->
                            routeViewModel.postDialogActionsFor(tab.boardUrl).postSecondPhase(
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
                    onDismissRequest = { routeViewModel.postDialogActionsFor(tab.boardUrl).hideErrorWebView() },
                    title = "応答結果",
                    onConfirm = null
                )
            }

            if (postDialogState.isPosting) {
                PostingDialog()
            }
        }
    )
}
