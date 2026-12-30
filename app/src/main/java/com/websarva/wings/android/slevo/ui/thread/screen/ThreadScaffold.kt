package com.websarva.wings.android.slevo.ui.thread.screen

import android.content.ClipData
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.websarva.wings.android.slevo.R
import com.websarva.wings.android.slevo.data.model.NgType
import com.websarva.wings.android.slevo.data.model.TextDisplaySettingsConstraints
import com.websarva.wings.android.slevo.data.model.ThreadId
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
import com.websarva.wings.android.slevo.ui.common.ImageMenuActionRunner
import com.websarva.wings.android.slevo.ui.common.ImageMenuActionRunnerParams
import com.websarva.wings.android.slevo.ui.common.PostDialog
import com.websarva.wings.android.slevo.ui.common.PostDialogMode
import com.websarva.wings.android.slevo.ui.common.PostingDialog
import com.websarva.wings.android.slevo.ui.common.SearchBottomBar
import com.websarva.wings.android.slevo.ui.common.bookmark.BookmarkSheetHost
import com.websarva.wings.android.slevo.ui.common.imagesave.ImageSaveUiEvent
import com.websarva.wings.android.slevo.ui.common.interaction.CommonGestureActionHandlers
import com.websarva.wings.android.slevo.ui.common.interaction.dispatchCommonGestureAction
import com.websarva.wings.android.slevo.ui.common.postdialog.PostDialogAction
import com.websarva.wings.android.slevo.ui.navigation.AppRoute
import com.websarva.wings.android.slevo.ui.navigation.buildImageViewerRoute
import com.websarva.wings.android.slevo.ui.navigation.showBoardScreenForTabSelection
import com.websarva.wings.android.slevo.ui.tabs.TabsBottomSheet
import com.websarva.wings.android.slevo.ui.tabs.model.ThreadTabInfo
import com.websarva.wings.android.slevo.ui.tabs.store.TabSessionStore
import com.websarva.wings.android.slevo.ui.thread.components.ThreadTabTitleCard
import com.websarva.wings.android.slevo.ui.thread.components.ThreadToolBar
import com.websarva.wings.android.slevo.ui.thread.dialog.NgDialogRoute
import com.websarva.wings.android.slevo.ui.thread.dialog.ResponseWebViewDialog
import com.websarva.wings.android.slevo.ui.thread.dialog.ThreadToolbarOverflowMenu
import com.websarva.wings.android.slevo.ui.thread.res.PostDialogTarget
import com.websarva.wings.android.slevo.ui.thread.res.ReplyPopup
import com.websarva.wings.android.slevo.ui.thread.res.rememberPostItemDialogState
import com.websarva.wings.android.slevo.ui.thread.sheet.DisplaySettingsBottomSheet
import com.websarva.wings.android.slevo.ui.thread.sheet.ImageMenuSheet
import com.websarva.wings.android.slevo.ui.thread.sheet.ThreadInfoBottomSheet
import com.websarva.wings.android.slevo.ui.thread.state.ThreadSortType
import com.websarva.wings.android.slevo.ui.thread.viewmodel.ThreadRouteViewModel
import com.websarva.wings.android.slevo.ui.util.parseBoardUrl
import com.websarva.wings.android.slevo.ui.util.rememberBottomBarActionVisibility
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * スレッド画面の主要UIを構築する。
 *
 * タブ状態とボトムシートを統合して表示し、操作イベントを各 ViewModel へ委譲する。
 * スレッド画面固有の Scaffold とボトムバーを所有し、タブごとの Pager と画面内シートを構成する。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun ThreadScaffold(
    threadRoute: AppRoute.Thread,
    navController: NavHostController,
    tabSessionStore: TabSessionStore,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    // --- Tab/state ---
    val routeViewModel: ThreadRouteViewModel = hiltViewModel()
    val threadPresentationState by tabSessionStore.threadPresentationState.collectAsState()
    val boardPresentationState by tabSessionStore.boardPresentationState.collectAsState()
    val openThreadTabs = threadPresentationState.tabs
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isPopupVisible by remember { mutableStateOf(false) }
    val popupDialogState = rememberPostItemDialogState()
    var popupMenuTarget by remember { mutableStateOf<PostDialogTarget?>(null) }
    var popupDialogTarget by remember { mutableStateOf<PostDialogTarget?>(null) }
    val selectedBoard = (boardPresentationState.selection as? TabSelectionResolution.Selected)
        ?.key
        ?.let { key -> boardPresentationState.tabs.firstOrNull { it.boardUrl == key } }

    val routeThreadId = parseBoardUrl(threadRoute.boardUrl)?.let { (host, board) ->
        ThreadId.of(host, board, threadRoute.threadKey)
    }

    LaunchedEffect(threadRoute, threadPresentationState) {
        if (threadPresentationState.selection is TabSelectionResolution.Loading ||
            threadPresentationState.selection is TabSelectionResolution.PendingMissing
        ) {
            return@LaunchedEffect
        }
        // route 引数は初期化入力・placeholder として扱い、既に有効な選択中タブがある場合は上書きしない。
        if (threadPresentationState.selection is TabSelectionResolution.Selected) {
            return@LaunchedEffect
        }
        val info = tabSessionStore.resolveBoardInfo(
            boardId = threadRoute.boardId,
            boardUrl = threadRoute.boardUrl,
            boardName = threadRoute.boardName
        )
        if (info == null || routeThreadId == null) {
            Toast.makeText(context, R.string.invalid_url, Toast.LENGTH_SHORT).show()
            navController.navigateUp()
            return@LaunchedEffect
        }
        val index = try {
            tabSessionStore.ensureThreadTab(
                threadRoute.copy(
                    boardId = info.boardId,
                    boardName = info.name
                )
            )
        } catch (cancellationException: CancellationException) {
            throw cancellationException
        } catch (_: Throwable) {
            return@LaunchedEffect
        }
        if (index >= 0 && tabSessionStore.isCanonicalThreadTab(routeThreadId)) {
            tabSessionStore.selectThreadTab(routeThreadId)
        }
    }

    // --- Tab display decision ---
    val getKey = { tab: ThreadTabInfo -> tab.id.value }
    val displayDecision = remember(threadPresentationState) {
        deriveTabDisplayDecision(threadPresentationState, getKey)
    }
    LaunchedEffect(displayDecision) {
        if (displayDecision is TabDisplayDecision.Empty) {
            navController.navigateUp()
        }
    }
    val renderState = rememberCachedTabPresentationState(threadPresentationState)
    val tabs = renderState.tabs
    val selectedPage = (displayDecision as? TabDisplayDecision.Selected)?.index ?: -1
    val selectedKey = (threadPresentationState.selection as? TabSelectionResolution.Selected)?.key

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
            animateAdjacentSelection = true,
            onTabSelected = { tabSessionStore.selectThreadTab(it.id) },
            animateToPageFlow = tabSessionStore.threadPageAnimation,
        )

        // --- Shared overlays and controller state ---
        val bookmarkSheetState = rememberModalBottomSheetState()
        val tabListSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var showTabListSheet by rememberSaveable { mutableStateOf(false) }
        var showUrlDialog by rememberSaveable { mutableStateOf(false) }

        // PendingMissingではsettled pageを優先し、selection keyを直接表示に使わない。
        val settledPage = pagerState.settledPage
        val settledTab = tabs.getOrNull(settledPage)
        if (settledTab == null) {
            // タブ削除・並べ替え中の範囲外pageでは、別タブを暗黙に表示しない。
            Box(modifier = Modifier.fillMaxSize())
            return
        }
        val settledUiState by routeViewModel.uiStateFor(settledTab.id.value).collectAsState()
        val settledTabKey = getKey(settledTab)
        val settledProgress =
            actionProgressStates.getOrPut(settledTabKey) { mutableFloatStateOf(1f) }
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val rubberBandResistancePx = with(LocalDensity.current) {
            PAGER_RUBBER_BAND_RESISTANCE.toPx()
        }
        val pagerOverscrollEffect = remember(pagerState, rubberBandResistancePx, tabs.size) {
            PagerRubberBandOverscrollEffect(
                scope = coroutineScope,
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
                    ThreadRouteBottomBar(
                        modifier = controllerModifier,
                        isSearchMode = settledUiState.isSearchMode,
                        onCloseSearch = { routeViewModel.closeSearch(settledTab.id.value) },
                        searchContent = { modifier, closeSearch ->
                            SearchBottomBar(
                                modifier = modifier,
                                searchInputValue = settledUiState.searchInputValue,
                                onSearchInputChange = {
                                    routeViewModel.updateSearchInput(settledTab.id.value, it)
                                },
                                onCloseSearch = closeSearch,
                                placeholderResId = R.string.search_in_thread,
                            )
                        },
                        defaultContent = { modifier ->
                            val openSelectedBoard: () -> Unit = {
                                selectedBoard?.let { board ->
                                    coroutineScope.launch {
                                        val route = tabSessionStore.normalizeBoardRouteForNavigation(
                                            AppRoute.Board(
                                                boardId = board.boardId,
                                                boardName = board.boardName,
                                                boardUrl = board.boardUrl,
                                            ),
                                        )
                                        val index = tabSessionStore.registerAndSelectBoardRoute(route)
                                        if (index >= 0) {
                                            navController.showBoardScreenForTabSelection(
                                                currentScreenRoute = threadRoute,
                                                route = route,
                                            )
                                        }
                                    }
                                }
                                Unit
                            }
                            ThreadToolBar(
                                modifier = modifier,
                                uiState = settledUiState,
                                isTreeSort = settledUiState.sortType == ThreadSortType.TREE,
                                onSortClick = { routeViewModel.toggleSortType(settledTab.id.value) },
                                onPostClick = {
                                    routeViewModel.postDialogActionsFor(settledTab.id.value).showDialog()
                                },
                                onSearchClick = { routeViewModel.startSearch(settledTab.id.value) },
                                onMoreClick = { routeViewModel.openMoreSheet(settledTab.id.value) },
                                onAutoScrollClick = {
                                    routeViewModel.toggleAutoScroll(settledTab.id.value)
                                },
                                actionsProgress = if (settledUiState.isSearchMode) {
                                    0f
                                } else {
                                    settledProgress.value
                                },
                                canOpenBoard = selectedBoard != null,
                                onOpenBoardClick = openSelectedBoard,
                                titleContent = { titleModifier ->
                                    ThreadPagerTitleCards(
                                        modifier = titleModifier,
                                        pagerState = pagerState,
                                        tabs = tabs,
                                        getUiState = { tab ->
                                            routeViewModel.uiStateFor(tab.id.value)
                                        },
                                        getActionProgress = { tab ->
                                            actionProgressStates.getOrPut(tab.id.value) {
                                                mutableFloatStateOf(1f)
                                            }.value
                                        },
                                        overscrollOffsetPx = { pagerOverscrollEffect.offsetPx },
                                        titleCard = { tab, uiState, actionProgress, cardModifier, openTabListSheet ->
                                            ThreadTabTitleCard(
                                                modifier = cardModifier,
                                                tab = tab,
                                                uiState = uiState,
                                                actionProgress = actionProgress,
                                                onTitleClick = {
                                                    openTabListSheet()
                                                },
                                                onTitleLongClick = { selectedTab ->
                                                    routeViewModel.openThreadInfoSheet(selectedTab.id.value)
                                                },
                                                onBookmarkClick = { selectedTab ->
                                                    routeViewModel.openBookmarkSheet(selectedTab.id.value)
                                                },
                                                onRefreshClick = { selectedTab ->
                                                    routeViewModel.reloadThread(selectedTab.id.value)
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
                    val uiState by routeViewModel.uiStateFor(tab.id.value).collectAsState()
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
                            routeViewModel.updateThreadScrollPosition(tab.id, index, offset)
                        },
                    )

                    val actionProgressState =
                        actionProgressStates.getOrPut(tabKey) { mutableFloatStateOf(1f) }
                    val actionVisibility = rememberBottomBarActionVisibility(
                        progress = actionProgressState,
                        scrollEnabled = !isPopupVisible,
                    )
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(actionVisibility.nestedScrollConnection)

                    // --- Thread content ---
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
                        LaunchedEffect(uiState.threadInfo.key, uiState.isLoading) {
                            // スレッドタイトルが空でなく、投稿リストが取得済みの場合にタブ情報を更新
                            val posts = uiState.posts
                            if (
                                !uiState.isLoading &&
                                uiState.threadInfo.title.isNotEmpty() &&
                                posts != null &&
                                uiState.threadInfo.key.isNotEmpty()
                            ) {
                                parseBoardUrl(uiState.boardInfo.url)?.let { (host, board) ->
                                    routeViewModel.updateThreadTabInfo(
                                        threadId = ThreadId.of(host, board, uiState.threadInfo.key),
                                        title = uiState.threadInfo.title,
                                        resCount = posts.size
                                    )
                                }
                            }
                        }

                        val tabInfo = openThreadTabs.find {
                            it.threadKey == uiState.threadInfo.key &&
                                    it.boardUrl == uiState.boardInfo.url
                        }
                        LaunchedEffect(tabInfo?.firstNewResNo, tabInfo?.prevResCount) {
                            tabInfo?.let {
                                routeViewModel.setNewArrivalInfo(
                                    tab.id.value,
                                    it.firstNewResNo,
                                    it.prevResCount,
                                )
                            }
                        }
                        ThreadScreen(
                            modifier = contentModifier,
                            contentPadding = innerPadding,
                            uiState = uiState,
                            listState = listState,
                            navController = navController,
                            tabSessionStore = tabSessionStore,
                            currentThreadId = tab.id,
                            onAutoScrollBottom = {
                                routeViewModel.onAutoScrollReachedBottom(tab.id.value)
                            },
                            onBottomRefresh = {
                                routeViewModel.reloadThreadFromBottomPull(tab.id.value)
                            },
                            onLastRead = { resNum ->
                                routeViewModel.updateThreadLastRead(tab.id, resNum)
                            },
                            gestureSettings = uiState.gestureSettings,
                            onPopupVisibilityChange = { isPopupVisible = it },
                            onRequestPostMenu = { target -> popupMenuTarget = target },
                            onRequestTextMenu = { text, type ->
                                popupDialogState.showTextMenu(text, type)
                            },
                            onImageLongPress = { url, urls ->
                                routeViewModel.openImageMenu(tab.id.value, url, urls)
                            },
                            onImageLoadStart = { url ->
                                routeViewModel.onThreadImageLoadStart(tab.id.value, url)
                            },
                            onImageLoadError = { url, failureType ->
                                routeViewModel.onThreadImageLoadError(tab.id.value, url, failureType)
                            },
                            onImageLoadSuccess = { url ->
                                routeViewModel.onThreadImageLoadSuccess(tab.id.value, url)
                            },
                            onImageRetry = { url ->
                                routeViewModel.onThreadImageRetry(tab.id.value, url)
                            },
                            onRequestTreePopup = { postNum, baseOffset ->
                                routeViewModel.addPopupForTree(tab.id.value, baseOffset, postNum)
                            },
                            onAddPopupForReplyFrom = { replyNumbers, baseOffset ->
                                routeViewModel.addPopupForReplyFrom(
                                    tab.id.value,
                                    baseOffset,
                                    replyNumbers,
                                )
                            },
                            onAddPopupForReplyNumber = { postNumber, baseOffset ->
                                routeViewModel.addPopupForReplyNumber(
                                    tab.id.value,
                                    baseOffset,
                                    postNumber,
                                )
                            },
                            onAddPopupForReplyTargetNumbers = { replyNumbers, baseOffset ->
                                routeViewModel.addPopupForReplyTargetNumbers(
                                    tab.id.value,
                                    baseOffset,
                                    replyNumbers,
                                )
                            },
                            onReplyTargetDisclosureChange = { postNumber, revealed ->
                                routeViewModel.setReplyTargetDisclosure(
                                    tab.id.value,
                                    postNumber,
                                    revealed,
                                )
                            },
                            onAddPopupForId = { id, baseOffset ->
                                routeViewModel.addPopupForId(tab.id.value, baseOffset, id)
                            },
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            onGestureAction = { action ->
                                dispatchCommonGestureAction(
                                    action = action,
                                    handlers = CommonGestureActionHandlers(
                                        onRefresh = { routeViewModel.reloadThread(tab.id.value) },
                                        onPostOrCreateThread = {
                                            routeViewModel.postDialogActionsFor(tab.id.value)
                                                .showDialog()
                                        },
                                        onSearch = { routeViewModel.startSearch(tab.id.value) },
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
                                        // タブ切替は下部コントローラーへ集約し、本文の横ジェスチャーでは変更しない。
                                        onSwitchToNextTab = {},
                                        onSwitchToPreviousTab = {},
                                        onCloseTab = {
                                            if (
                                                uiState.threadInfo.key.isNotBlank() &&
                                                uiState.boardInfo.url.isNotBlank()
                                            ) {
                                                tabSessionStore.requestCloseThreadTab(
                                                    uiState.threadInfo.key,
                                                    uiState.boardInfo.url,
                                                )
                                            }
                                        },
                                    ),
                                )
                            }
                        )
                    }
                }
            }

            // --- Overlays ---
            ThreadStatusBarProtection()
            BookmarkSheetHost(
                sheetState = bookmarkSheetState,
                holder = routeViewModel.bookmarkSheetHolderFor(settledTab.id.value),
                uiState = settledUiState.bookmarkSheetState,
            )

            val clipboard = LocalClipboard.current
            val uriHandler = LocalUriHandler.current
            val imageSavePermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                routeViewModel.onImageSavePermissionResult(settledTab.id.value, context, granted)
            }

            // --- Image save event ---
            val imageSaveEvents =
                remember(settledTab.id.value) { routeViewModel.imageSaveEventsFor(settledTab.id.value) }
            LaunchedEffect(imageSaveEvents) {
                imageSaveEvents.collect { event ->
                    when (event) {
                        is ImageSaveUiEvent.RequestPermission -> {
                            imageSavePermissionLauncher.launch(event.permission)
                        }

                        is ImageSaveUiEvent.ShowToast -> {
                            Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }

            // --- Load error event ---
            LaunchedEffect(settledUiState.pendingToastResId) {
                settledUiState.pendingToastResId?.let { resId ->
                    Toast.makeText(context, resId, Toast.LENGTH_SHORT).show()
                    routeViewModel.consumeToast(settledTab.id.value)
                }
            }

            ReplyPopup(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
                popupStack = settledUiState.popupStack,
                posts = settledUiState.posts ?: emptyList(),
                replySourceMap = settledUiState.visibleReplySourceMap,
                idCountMap = settledUiState.idCountMap,
                idIndexList = settledUiState.idIndexList,
                ngPostNumbers = settledUiState.ngPostNumbers,
                myPostNumbers = settledUiState.myPostNumbers,
                revealedReplyTargetNumbers = settledUiState.revealedReplyTargetNumbers,
                headerTextScale = if (settledUiState.isIndividualTextScale) {
                    settledUiState.headerTextScale
                } else {
                    settledUiState.textScale * 0.85f
                },
                bodyTextScale = if (settledUiState.isIndividualTextScale) {
                    settledUiState.bodyTextScale
                } else {
                    settledUiState.textScale
                },
                lineHeight = if (settledUiState.isIndividualTextScale) {
                    settledUiState.lineHeight
                } else {
                    TextDisplaySettingsConstraints.DEFAULT_LINE_HEIGHT
                },
                searchQuery = settledUiState.searchQuery,
                onUrlClick = { url -> uriHandler.openUri(url) },
                onThreadUrlClick = { route ->
                    val anchorThreadId = settledTab.id
                    coroutineScope.launch {
                        val normalizedRoute = tabSessionStore.normalizeThreadRouteForNavigation(route)
                        tabSessionStore.registerAndSelectThreadRoute(
                            route = normalizedRoute,
                            anchorThreadId = anchorThreadId,
                        )
                    }
                },
                onImageClick = { _, imageUrls, tappedIndex, transitionNamespace ->
                    val route = buildImageViewerRoute(
                        imageUrls = imageUrls,
                        tappedIndex = tappedIndex,
                        transitionNamespace = transitionNamespace,
                    )
                    route?.let(navController::navigate)
                },
                onImageLongPress = { url, urls ->
                    routeViewModel.openImageMenu(settledTab.id.value, url, urls)
                },
                imageLoadFailureByUrl = settledUiState.imageLoadFailureByUrl,
                onImageLoadStart = { url ->
                    routeViewModel.onThreadImageLoadStart(settledTab.id.value, url)
                },
                onImageLoadError = { url, failureType ->
                    routeViewModel.onThreadImageLoadError(settledTab.id.value, url, failureType)
                },
                onImageLoadSuccess = { url ->
                    routeViewModel.onThreadImageLoadSuccess(settledTab.id.value, url)
                },
                onImageRetry = { url ->
                    routeViewModel.onThreadImageRetry(settledTab.id.value, url)
                },
                onRequestMenu = { target -> popupMenuTarget = target },
                onShowTextMenu = { text, type -> popupDialogState.showTextMenu(text, type) },
                onRequestTreePopup = { postNum, baseOffset ->
                    routeViewModel.addPopupForTree(settledTab.id.value, baseOffset, postNum)
                },
                onAddPopupForReplyFrom = { replyNumbers, baseOffset ->
                    routeViewModel.addPopupForReplyFrom(
                        settledTab.id.value,
                        baseOffset,
                        replyNumbers,
                    )
                },
                onAddPopupForReplyNumber = { postNumber, baseOffset ->
                    routeViewModel.addPopupForReplyNumber(
                        settledTab.id.value,
                        baseOffset,
                        postNumber,
                    )
                },
                onReplyTargetDisclosureChange = { postNumber, revealed ->
                    routeViewModel.setReplyTargetDisclosure(
                        settledTab.id.value,
                        postNumber,
                        revealed,
                    )
                },
                onAddPopupForId = { id, baseOffset ->
                    routeViewModel.addPopupForId(settledTab.id.value, baseOffset, id)
                },
                onPopupSizeChange = { index, size ->
                    routeViewModel.updatePopupSize(settledTab.id.value, index, size)
                },
                onClose = { routeViewModel.removeTopPopup(settledTab.id.value) },
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
            )

            ReplyActionOverlayHost(
                menuTarget = popupMenuTarget,
                dialogTarget = popupDialogTarget,
                boardName = settledUiState.boardInfo.name,
                boardId = settledUiState.boardInfo.boardId,
                scope = coroutineScope,
                dialogState = popupDialogState,
                onClearMenuTarget = { popupMenuTarget = null },
                onReply = { target ->
                    routeViewModel.postDialogActionsFor(settledTab.id.value)
                        .showReplyDialog(target.postNum)
                },
                onCopy = { target ->
                    popupDialogTarget = target
                    popupDialogState.showCopyDialog()
                },
                onNg = { target ->
                    popupDialogTarget = target
                    popupDialogState.showNgSelectDialog()
                },
            )

            ThreadInfoBottomSheet(
                showThreadInfoSheet = settledUiState.showThreadInfoSheet,
                onDismissRequest = {
                    routeViewModel.closeThreadInfoSheet(settledTab.id.value)
                },
                threadInfo = settledUiState.threadInfo,
                boardInfo = settledUiState.boardInfo,
                navController = navController,
                tabSessionStore = tabSessionStore,
                currentScreenRoute = threadRoute,
                bookmarkStatus = settledUiState.bookmarkStatusState,
                onBookmarkClick = {
                    routeViewModel.openBookmarkSheet(settledTab.id.value)
                },
            )

            // --- Image menu state ---
            val loadingImageUrls = settledUiState.imageLoadingUrls
            ImageMenuSheet(
                show = settledUiState.showImageMenuSheet,
                imageUrl = settledUiState.imageMenuTargetUrl,
                imageUrls = settledUiState.imageMenuTargetUrls,
                imageLoadFailureByUrl = settledUiState.imageLoadFailureByUrl,
                loadingImageUrls = loadingImageUrls,
                onActionSelected = { action ->
                    val targetUrl = settledUiState.imageMenuTargetUrl.orEmpty()
                    ImageMenuActionRunner.run(
                        action = action,
                        params = ImageMenuActionRunnerParams(
                            context = context,
                            coroutineScope = coroutineScope,
                            currentImageUrl = targetUrl,
                            imageUrls = settledUiState.imageMenuTargetUrls,
                            onOpenNgDialog = { url ->
                                routeViewModel.openImageNgDialog(settledTab.id.value, url)
                            },
                            onRequestSaveSingle = { url ->
                                routeViewModel.requestImageSave(
                                    settledTab.id.value,
                                    context,
                                    listOf(url),
                                )
                            },
                            onRequestSaveAll = { urls ->
                                // レス内画像が2件以上ある場合のみ処理する。
                                if (urls.size >= 2) {
                                    routeViewModel.requestImageSave(
                                        settledTab.id.value,
                                        context,
                                        urls,
                                    )
                                }
                            },
                            onActionHandled = {
                                routeViewModel.closeImageMenu(settledTab.id.value)
                            },
                            onSetClipboardText = { text ->
                                val clip = ClipData.newPlainText("", text).toClipEntry()
                                clipboard.setClipEntry(clip)
                            },
                            onSetClipboardImageUri = { uri ->
                                val clip = ClipData.newUri(
                                    context.contentResolver,
                                    "",
                                    uri
                                ).toClipEntry()
                                clipboard.setClipEntry(clip)
                            },
                        ),
                    )
                },
                onDismissRequest = { routeViewModel.closeImageMenu(settledTab.id.value) },
            )

            if (settledUiState.showImageNgDialog) {
                settledUiState.imageNgTargetUrl?.takeIf { it.isNotBlank() }?.let { url ->
                    NgDialogRoute(
                        text = url,
                        type = NgType.WORD,
                        boardName = settledUiState.boardInfo.name,
                        boardId = settledUiState.boardInfo.boardId.takeIf { it != 0L },
                        onDismiss = { routeViewModel.closeImageNgDialog(settledTab.id.value) }
                    )
                }
            }

            if (settledUiState.showMoreSheet) {
                ThreadToolbarOverflowMenu(
                    onDismissRequest = { routeViewModel.closeMoreSheet(settledTab.id.value) },
                    onBookmarkClick = {
                        routeViewModel.closeMoreSheet(settledTab.id.value)
                        navController.navigate(AppRoute.BookmarkList)
                    },
                    onBoardListClick = {
                        routeViewModel.closeMoreSheet(settledTab.id.value)
                        navController.navigate(AppRoute.ServiceList)
                    },
                    onHistoryClick = {
                        routeViewModel.closeMoreSheet(settledTab.id.value)
                        navController.navigate(AppRoute.HistoryList)
                    },
                    onSettingsClick = {
                        routeViewModel.closeMoreSheet(settledTab.id.value)
                        navController.navigate(AppRoute.SettingsHome)
                    },
                    onDisplaySettingsClick = {
                        routeViewModel.closeMoreSheet(settledTab.id.value)
                        routeViewModel.openDisplaySettingsSheet(settledTab.id.value)
                    }
                )
            }

            DisplaySettingsBottomSheet(
                show = settledUiState.showDisplaySettingsSheet,
                textScale = settledUiState.textScale,
                isIndividual = settledUiState.isIndividualTextScale,
                headerTextScale = settledUiState.headerTextScale,
                bodyTextScale = settledUiState.bodyTextScale,
                lineHeight = settledUiState.lineHeight,
                onDismissRequest = {
                    routeViewModel.closeDisplaySettingsSheet(settledTab.id.value)
                },
                onTextScaleChange = { routeViewModel.updateTextScale(it) },
                onIndividualChange = { routeViewModel.updateIndividualTextScale(it) },
                onHeaderTextScaleChange = { routeViewModel.updateHeaderTextScale(it) },
                onBodyTextScaleChange = { routeViewModel.updateBodyTextScale(it) },
                onLineHeightChange = { routeViewModel.updateLineHeight(it) }
            )

            val postDialogState = settledUiState.postDialogState
            if (postDialogState.isDialogVisible) {
                PostDialog(
                    uiState = postDialogState,
                    onDismissRequest = {
                        routeViewModel.postDialogActionsFor(settledTab.id.value).hideDialog()
                    },
                    onAction = { action ->
                        when (action) {
                            is PostDialogAction.ChangeName ->
                                routeViewModel.postDialogActionsFor(settledTab.id.value)
                                    .updateName(action.value)

                            is PostDialogAction.ChangeMail ->
                                routeViewModel.postDialogActionsFor(settledTab.id.value)
                                    .updateMail(action.value)

                            is PostDialogAction.ChangeMessage ->
                                routeViewModel.postDialogActionsFor(settledTab.id.value)
                                    .updateMessage(action.value)

                            is PostDialogAction.SelectNameHistory ->
                                routeViewModel.postDialogActionsFor(settledTab.id.value)
                                    .selectNameHistory(action.value)

                            is PostDialogAction.SelectMailHistory ->
                                routeViewModel.postDialogActionsFor(settledTab.id.value)
                                    .selectMailHistory(action.value)

                            is PostDialogAction.DeleteNameHistory ->
                                routeViewModel.postDialogActionsFor(settledTab.id.value)
                                    .deleteNameHistory(action.value)

                            is PostDialogAction.DeleteMailHistory ->
                                routeViewModel.postDialogActionsFor(settledTab.id.value)
                                    .deleteMailHistory(action.value)

                            PostDialogAction.Post -> {
                                parseBoardUrl(settledUiState.boardInfo.url)?.let { (host, boardKey) ->
                                    routeViewModel.postDialogActionsFor(settledTab.id.value)
                                        .postFirstPhase(
                                            host,
                                            boardKey,
                                            threadKey = settledUiState.threadInfo.key,
                                            baseResCount = settledUiState.posts?.size
                                                ?: settledUiState.threadInfo.resCount,
                                        )
                                }
                            }

                            is PostDialogAction.ChangeTitle -> Unit
                        }
                    },
                    onImageUpload = { uri ->
                        routeViewModel.uploadPostDialogImage(settledTab.id.value, context, uri)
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
                    mode = PostDialogMode.Reply
                )
            }

            if (postDialogState.isConfirmationScreen) {
                postDialogState.postConfirmation?.let { confirmationData ->
                    ResponseWebViewDialog(
                        htmlContent = confirmationData.html,
                        onDismissRequest = {
                            routeViewModel.postDialogActionsFor(settledTab.id.value)
                                .hideConfirmationScreen()
                        },
                        onConfirm = {
                            parseBoardUrl(settledUiState.boardInfo.url)?.let { (host, boardKey) ->
                                routeViewModel.postDialogActionsFor(settledTab.id.value)
                                    .postSecondPhase(
                                        host,
                                        boardKey,
                                        threadKey = settledUiState.threadInfo.key,
                                        confirmationData = confirmationData,
                                        baseResCount = settledUiState.posts?.size
                                            ?: settledUiState.threadInfo.resCount,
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
                        routeViewModel.postDialogActionsFor(settledTab.id.value)
                            .hideErrorWebView()
                    },
                    title = "応答結果",
                    onConfirm = null // 確認ボタンは不要なのでnull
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
                    initialPage = 1,
                    currentScreenRoute = threadRoute,
                )
            }

            if (showUrlDialog) {
                BbsUrlOpenDialogHost(
                    currentScreenRoute = threadRoute,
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
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
    } else {
        // Empty は onEmptyTabs の navigation に委譲し、tab content は構成しない。
        Box(modifier = Modifier.fillMaxSize())
    }
}

/**
 * 検索中と通常時のスレ画面下部コントローラーを切り替える。
 *
 * 受け取った modifier は通常表示と検索表示の両方へ適用し、外部 Pager のドラッグ領域を維持する。
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun ThreadRouteBottomBar(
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
        label = "ThreadBottomBarAnimation",
    ) { searchMode ->
        if (searchMode) {
            searchContent(searchModifier, closeSearch)
        } else {
            defaultContent(defaultModifier)
        }
    }
}

/**
 * スレ画面のステータスバー領域に半透明の視認性保護背景を描画する。
 *
 * 背景とコンテンツの edge-to-edge 描画は維持し、ステータスバーのアイコンと時刻だけを
 * テーマ連動の surface 色で読みやすくする。
 */
@Composable
private fun ThreadStatusBarProtection() {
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
