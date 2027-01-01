package com.websarva.wings.android.slevo.ui.board.viewmodel

import android.content.Context
import android.net.Uri
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.websarva.wings.android.slevo.R
import com.websarva.wings.android.slevo.core.log.AppLogger
import com.websarva.wings.android.slevo.data.model.BoardInfo
import com.websarva.wings.android.slevo.data.model.ThreadInfo
import com.websarva.wings.android.slevo.data.repository.BoardRepository
import com.websarva.wings.android.slevo.data.repository.BookmarkBoardRepository
import com.websarva.wings.android.slevo.data.repository.NgRepository
import com.websarva.wings.android.slevo.data.repository.SettingsRepository
import com.websarva.wings.android.slevo.data.repository.ThreadBookmarkRepository
import com.websarva.wings.android.slevo.data.repository.ThreadHistoryRepository
import com.websarva.wings.android.slevo.data.repository.ThreadStateRepository
import com.websarva.wings.android.slevo.ui.board.state.BoardUiState
import com.websarva.wings.android.slevo.ui.board.state.ThreadSortKey
import com.websarva.wings.android.slevo.ui.common.bookmark.BoardTarget
import com.websarva.wings.android.slevo.ui.common.bookmark.BookmarkBottomSheetStateHolder
import com.websarva.wings.android.slevo.ui.common.bookmark.BookmarkSheetUiState
import com.websarva.wings.android.slevo.ui.common.bookmark.BookmarkStatusState
import com.websarva.wings.android.slevo.ui.common.bookmark.ThreadTarget
import com.websarva.wings.android.slevo.ui.common.postdialog.PostDialogController
import com.websarva.wings.android.slevo.ui.tabs.model.BoardTabInfo
import com.websarva.wings.android.slevo.ui.tabs.session.BoardSessionState
import com.websarva.wings.android.slevo.ui.tabs.store.TabSessionStore
import com.websarva.wings.android.slevo.ui.util.parseServiceName
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

/**
 * 板画面 route 単位で `BoardUiState` を直接合成する ViewModel。
 *
 * 板タブ情報、SessionState、Repository Flow、ブックマーク、設定、NG を結合し、
 * route レベルでタブ key ごとの `BoardUiState` を遅延生成する。
 */
@HiltViewModel
class BoardRouteViewModel @Inject constructor(
    private val tabSessionStore: TabSessionStore,
    private val boardRepository: BoardRepository,
    private val bookmarkBoardRepository: BookmarkBoardRepository,
    private val threadBookmarkRepository: ThreadBookmarkRepository,
    private val ngRepository: NgRepository,
    private val settingsRepository: SettingsRepository,
    private val historyRepository: ThreadHistoryRepository,
    private val threadStateRepository: ThreadStateRepository,
    private val boardThreadListTransformUseCase: BoardThreadListTransformUseCase,
    private val logger: AppLogger,
) : ViewModel() {

    private companion object {
        const val UI_STATE_STOP_TIMEOUT_MILLIS = 5_000L
    }

    private val uiStateCache = mutableMapOf<String, StateFlow<BoardUiState>>()
    private val initializationJobs = mutableMapOf<String, Job>()
    private val postSuccessCollectJobs = mutableMapOf<String, Job>()
    private val boardRefreshJobs = mutableMapOf<String, Job>()
    private val boardIdCache = mutableMapOf<String, Long>()

    init {
        viewModelScope.launch {
            tabSessionStore.openBoardTabs.collect { tabs ->
                evictClosedTabs(tabs.map { it.boardUrl }.toSet())
                attachPostSuccessCollectors(tabs)
            }
        }
    }

    /** 指定タブ key の `UiState` Flow を返す。 */
    fun uiStateFor(tabKey: String): StateFlow<BoardUiState> {
        return uiStateCache.getOrPut(tabKey) { createUiStateFlow(tabKey) }
    }

    /** 指定板タブのブックマークシート holder を返す。 */
    fun bookmarkSheetHolderFor(tabKey: String): BookmarkBottomSheetStateHolder =
        tabSessionStore.boardBookmarkSheetHolder(tabKey)

    /** 指定板タブで長押し中のスレッド用ブックマークシート holder を返す。 */
    fun threadInfoBookmarkSheetHolderFor(tabKey: String): BookmarkBottomSheetStateHolder? {
        val threadKey = uiStateFor(tabKey).value.threadInfoSheetTarget.key
        if (threadKey.isBlank()) return null
        return tabSessionStore.threadBookmarkSheetHolder(threadKey)
    }

    /** 指定板タブの投稿ダイアログコントローラを返す。 */
    fun postDialogActionsFor(tabKey: String): PostDialogController =
        tabSessionStore.boardPostDialogController(tabKey)

    /** 指定板タブの投稿ダイアログに画像をアップロードする。 */
    fun uploadPostDialogImage(tabKey: String, context: Context, uri: Uri) {
        tabSessionStore.boardUploadPostDialogImage(tabKey, context, uri)
    }

    /** 指定板タブのブックマークシートを開く。 */
    fun openBookmarkSheet(tabKey: String) {
        val state = uiStateFor(tabKey).value
        val boardInfo = state.boardInfo
        if (boardInfo.url.isBlank()) return
        tabSessionStore.boardBookmarkSheetHolder(tabKey).open(
            listOf(
                BoardTarget(
                    boardInfo = boardInfo,
                    currentGroupId = state.bookmarkStatusState.selectedGroup?.id,
                )
            )
        )
    }

    /** 指定板タブで長押し中のスレッドのブックマークシートを開く。 */
    fun openThreadInfoBookmarkSheet(tabKey: String) {
        val state = uiStateFor(tabKey).value
        val boardInfo = state.boardInfo
        val threadInfo = state.threadInfoSheetTarget
        if (boardInfo.url.isBlank() || threadInfo.key.isBlank()) return
        tabSessionStore.threadBookmarkSheetHolder(threadInfo.key).open(
            listOf(
                ThreadTarget(
                    boardInfo = boardInfo,
                    threadInfo = threadInfo,
                    currentGroupId = state.threadInfoBookmarkStatusState.selectedGroup?.id,
                )
            )
        )
    }

    /** 指定板タブのスレッド一覧を更新する。 */
    fun refreshBoard(tabKey: String) {
        val tab = tabSessionStore.openBoardTabs.value.find { it.boardUrl == tabKey } ?: return
        launchBoardRefresh(tab, isManual = true)
    }

    /** 検索入力状態を更新する。 */
    fun updateSearchInput(tabKey: String, inputValue: TextFieldValue) {
        updateBoardSessionState(tabKey) { it.copy(searchInputValue = inputValue) }
    }

    /** 検索モードの ON/OFF を切り替える。 */
    fun setSearchMode(tabKey: String, isActive: Boolean) {
        updateBoardSessionState(tabKey) {
            if (isActive) {
                it.copy(isSearchActive = true, isTabSwipeEnabled = false)
            } else {
                it.copy(
                    isSearchActive = false,
                    isTabSwipeEnabled = true,
                    searchInputValue = TextFieldValue(""),
                )
            }
        }
    }

    /** ソートキーを更新する。 */
    fun setSortKey(tabKey: String, sortKey: ThreadSortKey) {
        updateBoardSessionState(tabKey) { it.copy(currentSortKey = sortKey) }
    }

    /** 昇順/降順を切り替える。 */
    fun toggleSortOrder(tabKey: String) {
        val session = tabSessionStore.getBoardSessionState(tabKey)
        if (session.currentSortKey == ThreadSortKey.DEFAULT) return
        updateBoardSessionState(tabKey) { it.copy(isSortAscending = !it.isSortAscending) }
    }

    /** ソートシートを開く。 */
    fun openSortBottomSheet(tabKey: String) {
        updateBoardSessionState(tabKey) { it.copy(showSortSheet = true) }
    }

    /** ソートシートを閉じる。 */
    fun closeSortBottomSheet(tabKey: String) {
        updateBoardSessionState(tabKey) { it.copy(showSortSheet = false) }
    }

    /** スレッド情報シートを開く。 */
    fun openThreadInfoSheet(tabKey: String, threadInfo: ThreadInfo) {
        val boardUrl = uiStateFor(tabKey).value.boardInfo.url
        if (boardUrl.isBlank()) return
        updateBoardSessionState(tabKey) {
            it.copy(
                showThreadInfoSheet = true,
                threadInfoSheetTarget = threadInfo.copy(url = boardUrl)
            )
        }
    }

    /** スレッド情報シートを閉じる。 */
    fun closeThreadInfoSheet(tabKey: String) {
        updateBoardSessionState(tabKey) { it.copy(showThreadInfoSheet = false) }
    }

    /** 板情報シートを開く。 */
    fun openBoardInfoSheet(tabKey: String) {
        updateBoardSessionState(tabKey) { it.copy(showBoardInfoSheet = true) }
    }

    /** 板情報シートを閉じる。 */
    fun closeBoardInfoSheet(tabKey: String) {
        updateBoardSessionState(tabKey) { it.copy(showBoardInfoSheet = false) }
    }

    /** スクロールリセットを消費する。 */
    fun consumeResetScroll(tabKey: String) {
        updateBoardSessionState(tabKey) { it.copy(resetScroll = false) }
    }

    /** Toast を消費する。 */
    fun consumeToast(tabKey: String) {
        updateBoardSessionState(tabKey) { it.copy(pendingToastResId = null) }
    }

    /** タブごとの共有 `UiState` Flow を組み立てる。 */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun createUiStateFlow(tabKey: String): StateFlow<BoardUiState> {
        val tabFlow =
            tabSessionStore.openBoardTabs.map { tabs -> tabs.find { it.boardUrl == tabKey } }
        val sessionFlow = tabSessionStore.boardSessionStates.map { states ->
            states[tabKey] ?: BoardSessionState()
        }
        val bookmarkSheetStateFlow = tabSessionStore.boardBookmarkSheetHolder(tabKey).uiState
        val bookmarkStatusFlow = tabFlow.flatMapLatest { tab ->
            if (tab == null) {
                flowOf(BookmarkStatusState())
            } else {
                bookmarkBoardRepository.getBoardWithBookmarkAndGroupByUrlFlow(tab.boardUrl)
                    .map { boardWithBookmark ->
                        val group = boardWithBookmark?.bookmarkWithGroup?.group
                        BookmarkStatusState(isBookmarked = group != null, selectedGroup = group)
                    }
            }
        }
        // スレ情報シート対象のブックマーク状態と、そのスレッド用ブックマークシート状態を購読する。
        val threadInfoBookmarkStatusFlow = combine(tabFlow, sessionFlow) { tab, session ->
            tab?.boardUrl.orEmpty() to session.threadInfoSheetTarget.key
        }
            .distinctUntilChanged()
            .flatMapLatest { (boardUrl, threadKey) ->
                if (boardUrl.isBlank() || threadKey.isBlank()) {
                    flowOf(BookmarkStatusState())
                } else {
                    threadBookmarkRepository.getBookmarkWithGroup(threadKey, boardUrl)
                        .map { threadWithBookmark ->
                            val group = threadWithBookmark?.group
                            BookmarkStatusState(isBookmarked = group != null, selectedGroup = group)
                        }
                }
            }
        val threadInfoBookmarkSheetStateFlow = sessionFlow
            .map { it.threadInfoSheetTarget.key }
            .distinctUntilChanged()
            .flatMapLatest { threadKey ->
                if (threadKey.isBlank()) {
                    flowOf(BookmarkSheetUiState())
                } else {
                    tabSessionStore.threadBookmarkSheetHolder(threadKey).uiState
                }
            }
        val settingsFlow = settingsRepository.observeGestureSettings()
        val threadsFlow = tabFlow.flatMapLatest { tab ->
            if (tab == null) {
                flowOf(emptyList<ThreadInfo>() to emptyList())
            } else {
                combine(
                    boardRepository.observeThreads(tab.boardId),
                    historyRepository.observeHistoryReadStateMap(tab.boardUrl),
                    threadStateRepository.observeThreadStateMapByBoard(tab.boardId),
                    ngRepository.observeNgs(),
                    sessionFlow,
                ) { baseThreads, historyMap, stateMap, ngList, session ->
                    val mergedStateThreads = baseThreads.map { thread ->
                        val state = stateMap[thread.key]
                        if (state != null) {
                            // thread_states の客観状態を一覧表示へ合成する。
                            thread.copy(title = state.title, resCount = state.latestResCount)
                        } else {
                            thread
                        }
                    }
                    val historyMerged =
                        boardThreadListTransformUseCase.mergeHistory(mergedStateThreads, historyMap)
                    val titleNg =
                        ngList.filter { it.type == com.websarva.wings.android.slevo.data.model.NgType.THREAD_TITLE }
                            .mapNotNull { ng ->
                                runCatching {
                                    val regex =
                                        if (ng.isRegex) Regex(ng.pattern) else Regex(Regex.escape(ng.pattern))
                                    ng.boardId to regex
                                }.getOrNull()
                            }
                    val normalThreads = boardThreadListTransformUseCase.filterAndSort(
                        allThreads = historyMerged,
                        searchQuery = "",
                        threadTitleNg = titleNg,
                        boardId = tab.boardId,
                        sortKey = session.currentSortKey,
                        ascending = session.isSortAscending,
                    )
                    // フルスクリーン検索では空入力時にスレッドを表示せず、入力時のみ絞り込み結果を生成する。
                    val searchResults = if (session.searchQuery.isBlank()) {
                        emptyList()
                    } else {
                        boardThreadListTransformUseCase.filterAndSort(
                            allThreads = historyMerged,
                            searchQuery = session.searchQuery,
                            threadTitleNg = titleNg,
                            boardId = tab.boardId,
                            sortKey = session.currentSortKey,
                            ascending = session.isSortAscending,
                        )
                    }
                    normalThreads to searchResults
                }
            }
        }

        val bookmarkStatusesFlow = combine(
            bookmarkStatusFlow,
            threadInfoBookmarkStatusFlow,
        ) { boardStatus, threadInfoStatus ->
            boardStatus to threadInfoStatus
        }
        val baseUiStateFlow = combine(
            tabFlow,
            sessionFlow,
            bookmarkStatusesFlow,
            settingsFlow,
            threadsFlow,
        ) { tab, session, bookmarkStatuses, gestureSettings, threadLists ->
            BoardRouteBaseUiStateInput(
                tab = tab,
                session = session,
                bookmarkStatus = bookmarkStatuses.first,
                threadInfoBookmarkStatus = bookmarkStatuses.second,
                gestureSettings = gestureSettings,
                threads = threadLists.first,
                searchResultThreads = threadLists.second,
            )
        }

        return combine(
            baseUiStateFlow,
            bookmarkSheetStateFlow,
            threadInfoBookmarkSheetStateFlow,
        ) { baseInput, bookmarkSheetState, threadInfoBookmarkSheetState ->
            val tab = baseInput.tab ?: return@combine BoardUiState()
            val session = baseInput.session
            val boardInfo =
                BoardInfo(boardId = tab.boardId, name = tab.boardName, url = tab.boardUrl)
            BoardUiState(
                threads = baseInput.threads,
                searchResultThreads = baseInput.searchResultThreads,
                boardInfo = boardInfo,
                bookmarkStatusState = baseInput.bookmarkStatus,
                bookmarkSheetState = bookmarkSheetState,
                showSortSheet = session.showSortSheet,
                showThreadInfoSheet = session.showThreadInfoSheet,
                threadInfoSheetTarget = session.threadInfoSheetTarget,
                threadInfoBookmarkStatusState = baseInput.threadInfoBookmarkStatus,
                threadInfoBookmarkSheetState = threadInfoBookmarkSheetState,
                serviceName = tab.serviceName.ifBlank { parseServiceName(tab.boardUrl) },
                showBoardInfoSheet = session.showBoardInfoSheet,
                currentSortKey = session.currentSortKey,
                isSortAscending = session.isSortAscending,
                isSearchActive = session.isSearchActive,
                searchInputValue = session.searchInputValue,
                postDialogState = session.postDialogState,
                resetScroll = session.resetScroll,
                pendingToastResId = session.pendingToastResId,
                loadProgress = session.loadProgress,
                gestureSettings = baseInput.gestureSettings,
                isLoading = session.isLoading,
                isTabSwipeEnabled = session.isTabSwipeEnabled,
            )
        }
            .onStart {
                ensureBoardInitialized(tabKey)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(UI_STATE_STOP_TIMEOUT_MILLIS),
                initialValue = BoardUiState(),
            )
    }

    /** 指定タブの metadata 補完と初回ロードを必要時だけ開始する。 */
    private fun ensureBoardInitialized(tabKey: String) {
        val tab = tabSessionStore.openBoardTabs.value.find { it.boardUrl == tabKey } ?: return
        if (initializationJobs.containsKey(tabKey)) return
        initializationJobs[tabKey] = viewModelScope.launch {
            val ensuredId =
                boardRepository.ensureBoard(BoardInfo(tab.boardId, tab.boardName, tab.boardUrl))
            boardIdCache[tabKey] = ensuredId
            tabSessionStore.updateBoardResolvedInfo(
                boardUrl = tabKey,
                boardId = ensuredId,
                boardName = tab.boardName,
            )
            boardRepository.fetchBoardNoname("${tab.boardUrl}SETTING.TXT")?.let { noname ->
                updateBoardSessionState(tabKey) { state ->
                    state.copy(postDialogState = state.postDialogState.copy(namePlaceholder = noname))
                }
            }
            tabSessionStore.boardPostDialogController(tabKey).prepareIdentityHistory(ensuredId)
            val sessionState = tabSessionStore.getBoardSessionState(tabKey)
            val hasCachedThreads = boardRepository.hasCachedThreads(ensuredId)
            // キャッシュ未取得の初回オープン時のみ自動取得し、取得済みの板は手動更新までキャッシュとスクロール位置を維持する。
            if (!hasCachedThreads && sessionState.loadProgress == 0f && !sessionState.isLoading) {
                launchBoardRefresh(tab.copy(boardId = ensuredId), isManual = false)
            }
        }
    }

    /** 指定板タブの更新ジョブを 1 本だけ動かす。 */
    private fun launchBoardRefresh(tab: BoardTabInfo, isManual: Boolean) {
        val tabKey = tab.boardUrl
        boardRefreshJobs.remove(tabKey)?.cancel()
        updateBoardSessionState(tabKey) { it.copy(isLoading = true, loadProgress = 0f) }
        val job = viewModelScope.launch {
            try {
                refreshBoardInternal(tab, isManual)
            } finally {
                if (boardRefreshJobs[tabKey] === this.coroutineContext[Job]) {
                    boardRefreshJobs.remove(tabKey)
                }
            }
        }
        boardRefreshJobs[tabKey] = job
    }

    /** subject.txt を取得して一覧更新を反映する。 */
    private suspend fun refreshBoardInternal(tab: BoardTabInfo, isManual: Boolean) {
        // --- Guard ---
        if (!isBoardTabOpen(tab.boardUrl)) return

        // --- Refresh ---
        val boardUrl = tab.boardUrl.trimEnd('/')
        val refreshStartAt = System.currentTimeMillis()
        try {
            val success = boardRepository.refreshThreadList(
                boardId = tab.boardId,
                subjectUrl = "$boardUrl/subject.txt",
                refreshStartAt = refreshStartAt,
                isManual = isManual,
            ) { progress ->
                updateBoardSessionState(tab.boardUrl) { state -> state.copy(loadProgress = progress) }
            }
            if (!success) {
                updateBoardSessionState(tab.boardUrl) { it.copy(pendingToastResId = R.string.board_load_failed) }
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            logger.e(
                message = "Failed to refresh board threads: ${tab.boardUrl}",
                throwable = error
            )
            updateBoardSessionState(tab.boardUrl) { it.copy(pendingToastResId = R.string.board_load_failed) }
        } finally {
            // --- UI state update ---
            if (isBoardTabOpen(tab.boardUrl)) {
                updateBoardSessionState(tab.boardUrl) {
                    it.copy(
                        isLoading = false,
                        loadProgress = 1f,
                        resetScroll = true
                    )
                }
            }
        }
    }

    /** 投稿成功イベントを監視し、対象板の一覧を更新する。 */
    private fun attachPostSuccessCollectors(tabs: List<BoardTabInfo>) {
        val currentKeys = tabs.map { it.boardUrl }.toSet()
        postSuccessCollectJobs.keys.filterNot { it in currentKeys }.forEach { key ->
            postSuccessCollectJobs.remove(key)?.cancel()
        }
        tabs.forEach { tab ->
            if (postSuccessCollectJobs.containsKey(tab.boardUrl)) return@forEach
            postSuccessCollectJobs[tab.boardUrl] = viewModelScope.launch {
                tabSessionStore.boardPostDialogSuccessEvents(tab.boardUrl).collect {
                    refreshBoard(tab.boardUrl)
                }
            }
        }
    }

    /** 指定板タブの SessionState を更新する。 */
    private fun updateBoardSessionState(
        tabKey: String,
        transform: (BoardSessionState) -> BoardSessionState
    ) {
        tabSessionStore.updateBoardSessionState(tabKey, transform)
    }

    /** 指定 key の板タブが現在も開いているかを返す。 */
    private fun isBoardTabOpen(tabKey: String): Boolean {
        return tabSessionStore.openBoardTabs.value.any { it.boardUrl == tabKey }
    }

    /** baseline 保存対象の boardId 一覧を集約する。 */
    private fun currentBoardIdsForBaselineSync(): Set<Long> {
        return buildSet {
            addAll(boardIdCache.values)
            addAll(tabSessionStore.openBoardTabs.value.map { it.boardId })
        }.filter { it != 0L }.toSet()
    }

    /** route 終了時の baseline 同期を同期的に完了させる。 */
    private fun syncBoardBaselinesOnClear() {
        val boardIds = currentBoardIdsForBaselineSync()
        if (boardIds.isEmpty()) return
        val timestamp = System.currentTimeMillis()
        runBlocking {
            boardIds.forEach { boardId -> boardRepository.updateBaseline(boardId, timestamp) }
        }
    }

    /** 閉じたタブのキャッシュと baseline 同期を行う。 */
    private fun evictClosedTabs(openKeys: Set<String>) {
        val trackedKeys = buildSet {
            addAll(uiStateCache.keys)
            addAll(initializationJobs.keys)
            addAll(boardRefreshJobs.keys)
            addAll(postSuccessCollectJobs.keys)
            addAll(boardIdCache.keys)
        }
        val removedKeys = trackedKeys.filterNot(openKeys::contains)
        removedKeys.forEach { key ->
            val boardId = boardIdCache.remove(key)
            if (boardId != null && boardId != 0L) {
                viewModelScope.launch {
                    boardRepository.updateBaseline(
                        boardId,
                        System.currentTimeMillis()
                    )
                }
            }
            initializationJobs.remove(key)?.cancel()
            boardRefreshJobs.remove(key)?.cancel()
            postSuccessCollectJobs.remove(key)?.cancel()
            uiStateCache.remove(key)
        }
    }

    /** route ViewModel 終了時に内部ジョブを解放する。 */
    override fun onCleared() {
        syncBoardBaselinesOnClear()
        initializationJobs.values.forEach(Job::cancel)
        boardRefreshJobs.values.forEach(Job::cancel)
        postSuccessCollectJobs.values.forEach(Job::cancel)
        initializationJobs.clear()
        boardRefreshJobs.clear()
        postSuccessCollectJobs.clear()
        boardIdCache.clear()
        uiStateCache.clear()
        super.onCleared()
    }
}

/**
 * BoardUiState 合成前の結合済み入力。
 */
private data class BoardRouteBaseUiStateInput(
    val tab: BoardTabInfo?,
    val session: BoardSessionState,
    val bookmarkStatus: BookmarkStatusState,
    val threadInfoBookmarkStatus: BookmarkStatusState,
    val gestureSettings: com.websarva.wings.android.slevo.data.model.GestureSettings,
    val threads: List<ThreadInfo>,
    val searchResultThreads: List<ThreadInfo>,
)
