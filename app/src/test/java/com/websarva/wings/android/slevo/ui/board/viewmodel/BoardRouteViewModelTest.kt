package com.websarva.wings.android.slevo.ui.board.viewmodel

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.websarva.wings.android.slevo.data.datasource.local.entity.bookmark.BookmarkThreadEntity
import com.websarva.wings.android.slevo.data.datasource.local.entity.bookmark.ThreadBookmarkGroupEntity
import com.websarva.wings.android.slevo.data.datasource.local.entity.bookmark.ThreadBookmarkWithGroup
import com.websarva.wings.android.slevo.data.model.BoardInfo
import com.websarva.wings.android.slevo.data.model.ThreadInfo
import com.websarva.wings.android.slevo.data.repository.BoardRepository
import com.websarva.wings.android.slevo.data.repository.BookmarkBoardRepository
import com.websarva.wings.android.slevo.data.repository.NgRepository
import com.websarva.wings.android.slevo.data.repository.ThreadBookmarkRepository
import com.websarva.wings.android.slevo.data.repository.SettingsRepository
import com.websarva.wings.android.slevo.data.repository.ThreadHistoryRepository
import com.websarva.wings.android.slevo.data.repository.ThreadStateRepository
import com.websarva.wings.android.slevo.core.log.AppLogger
import com.websarva.wings.android.slevo.testutil.MainDispatcherRule
import com.websarva.wings.android.slevo.ui.tabs.model.BoardTabInfo
import com.websarva.wings.android.slevo.ui.tabs.session.BoardSessionState
import com.websarva.wings.android.slevo.ui.tabs.store.TabSessionStore
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * [BoardRouteViewModel] の軽量回帰テスト。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BoardRouteViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun uiStateFor_sameKeyReusesCachedFlow() {
        val tab = boardTab("https://example.com/test/", "board")
        val dependencies = mockDependencies(listOf(tab), tab.boardUrl)
        val viewModel = dependencies.createViewModel()

        val first = viewModel.uiStateFor(tab.boardUrl)
        val second = viewModel.uiStateFor(tab.boardUrl)

        assertSame(first, second)
    }

    @Test
    fun refreshBoard_callsRepositoryRefresh() = runTest {
        val tab = boardTab("https://example.com/test/", "board")
        val dependencies = mockDependencies(listOf(tab), tab.boardUrl)
        val viewModel = dependencies.createViewModel()

        viewModel.refreshBoard(tab.boardUrl)
        advanceUntilIdle()

        coVerify(atLeast = 1) {
            dependencies.boardRepository.refreshThreadList(
                boardId = tab.boardId,
                subjectUrl = "https://example.com/test/subject.txt",
                refreshStartAt = any(),
                isManual = true,
                onProgress = any(),
            )
        }
    }

    @Test
    fun refreshBoard_closedTabCancelsInFlightRefresh() = runTest {
        val tab = boardTab("https://example.com/test/", "board")
        val dependencies = mockDependencies(listOf(tab), tab.boardUrl, suspendRefresh = true)
        val viewModel = dependencies.createViewModel()

        viewModel.refreshBoard(tab.boardUrl)
        advanceUntilIdle()
        dependencies.openTabs.value = emptyList()
        advanceUntilIdle()

        assertTrue(dependencies.boardRefreshCancelled.value)
    }

    @Test
    fun onCleared_syncsBoardBaseline() = runTest {
        val tab = boardTab("https://example.com/test/", "board")
        val dependencies = mockDependencies(listOf(tab), tab.boardUrl)
        val viewModel = dependencies.createViewModel()

        val collectJob = backgroundScope.launch { viewModel.uiStateFor(tab.boardUrl).collect() }
        advanceUntilIdle()
        invokeOnCleared(viewModel)
        advanceUntilIdle()

        coVerify(atLeast = 1) { dependencies.boardRepository.updateBaseline(tab.boardId, any()) }
        assertEquals(1, dependencies.sessionStates.value.size)
        collectJob.cancelAndJoin()
    }

    @Test
    fun refreshBoard_failure_setsPendingToast() = runTest {
        val tab = boardTab("https://example.com/test/", "board")
        val dependencies = mockDependencies(listOf(tab), tab.boardUrl, refreshReturnsFalse = true)
        val viewModel = dependencies.createViewModel()

        viewModel.refreshBoard(tab.boardUrl)
        advanceUntilIdle()

        assertEquals(com.websarva.wings.android.slevo.R.string.board_load_failed, dependencies.sessionStates.value[tab.boardUrl]?.pendingToastResId)
    }

    @Test
    fun updateSearchInput_preservesComposition() {
        val tab = boardTab("https://example.com/test/", "board")
        val dependencies = mockDependencies(listOf(tab), tab.boardUrl)
        val viewModel = dependencies.createViewModel()
        val input = TextFieldValue(text = "かな", selection = TextRange(2), composition = TextRange(0, 2))

        viewModel.updateSearchInput(tab.boardUrl, input)

        assertEquals(input, dependencies.sessionStates.value[tab.boardUrl]?.searchInputValue)
        assertEquals("かな", dependencies.sessionStates.value[tab.boardUrl]?.searchQuery)
    }

    @Test
    fun searchResultThreads_emptyWhenQueryBlankAndFiltersWithoutMutatingNormalThreads() = runTest {
        val tab = boardTab("https://example.com/test/", "board")
        val dependencies = mockDependencies(listOf(tab), tab.boardUrl)
        every { dependencies.boardRepository.observeThreads(tab.boardId) } returns flowOf(
            listOf(
                ThreadInfo(title = "Compose入門", key = "1"),
                ThreadInfo(title = "Kotlin入門", key = "2"),
            ),
        )
        val viewModel = dependencies.createViewModel()
        val uiState = viewModel.uiStateFor(tab.boardUrl)
        val collectJob = backgroundScope.launch { uiState.collect() }
        advanceUntilIdle()

        assertEquals(2, uiState.value.threads?.size)
        assertTrue(uiState.value.searchResultThreads.isEmpty())

        viewModel.setSearchMode(tab.boardUrl, true)
        viewModel.updateSearchInput(tab.boardUrl, TextFieldValue("Compose"))
        advanceUntilIdle()

        assertEquals(2, uiState.value.threads?.size)
        assertEquals(listOf("Compose入門"), uiState.value.searchResultThreads.map { it.title })

        viewModel.setSearchMode(tab.boardUrl, false)
        advanceUntilIdle()

        assertTrue(uiState.value.searchResultThreads.isEmpty())
        collectJob.cancelAndJoin()
    }

    @Test
    fun boardInfoSheet_openAndClose_updatesSessionState() {
        val tab = boardTab("https://example.com/test/", "board")
        val dependencies = mockDependencies(listOf(tab), tab.boardUrl)
        val viewModel = dependencies.createViewModel()

        viewModel.openBoardInfoSheet(tab.boardUrl)
        assertEquals(true, dependencies.sessionStates.value[tab.boardUrl]?.showBoardInfoSheet)

        viewModel.closeBoardInfoSheet(tab.boardUrl)
        assertEquals(false, dependencies.sessionStates.value[tab.boardUrl]?.showBoardInfoSheet)
    }

    @Test
    fun openThreadInfoSheet_reflectsThreadBookmarkStatus() = runTest {
        val tab = boardTab("https://example.com/test/", "board")
        val dependencies = mockDependencies(listOf(tab), tab.boardUrl)
        val group = ThreadBookmarkGroupEntity(groupId = 4, name = "fav", colorName = "blue", sortOrder = 0)
        every {
            dependencies.threadBookmarkRepository.getBookmarkWithGroup("123", tab.boardUrl)
        } returns flowOf(
            ThreadBookmarkWithGroup(
                bookmark = BookmarkThreadEntity(
                    threadKey = "123",
                    boardUrl = tab.boardUrl,
                    boardId = tab.boardId,
                    groupId = 4,
                    title = "thread",
                    boardName = tab.boardName,
                    resCount = 10,
                ),
                group = group,
            )
        )
        val viewModel = dependencies.createViewModel()
        val uiState = viewModel.uiStateFor(tab.boardUrl)
        val collectJob = backgroundScope.launch { uiState.collect() }
        advanceUntilIdle()

        viewModel.openThreadInfoSheet(
            tab.boardUrl,
            ThreadInfo(title = "thread", key = "123", resCount = 10),
        )
        advanceUntilIdle()

        assertTrue(uiState.value.threadInfoBookmarkStatusState.isBookmarked)
        assertEquals(group, uiState.value.threadInfoBookmarkStatusState.selectedGroup)
        collectJob.cancelAndJoin()
    }

    @Test
    fun boardInfoSheet_openAndClose_updatesOnlyTargetTab() {
        val firstTab = boardTab("https://example.com/first/", "first")
        val secondTab = boardTab("https://example.com/second/", "second")
        val dependencies = mockDependencies(
            tabs = listOf(firstTab, secondTab),
            selectedTabKey = firstTab.boardUrl,
        )
        val viewModel = dependencies.createViewModel()

        viewModel.openBoardInfoSheet(firstTab.boardUrl)

        assertTrue(dependencies.sessionStates.value[firstTab.boardUrl]?.showBoardInfoSheet == true)
        assertTrue(dependencies.sessionStates.value[secondTab.boardUrl]?.showBoardInfoSheet == false)

        viewModel.closeBoardInfoSheet(firstTab.boardUrl)

        assertEquals(false, dependencies.sessionStates.value[firstTab.boardUrl]?.showBoardInfoSheet)
        assertEquals(false, dependencies.sessionStates.value[secondTab.boardUrl]?.showBoardInfoSheet)
    }

    @Test
    fun uiStateFor_placeholderBoardId_updatesResolvedBoardIdAndObservesResolvedSources() = runTest {
        val placeholderTab = boardTab("https://example.com/test/", "board", boardId = 0L)
        val dependencies = mockDependencies(
            tabs = listOf(placeholderTab),
            selectedTabKey = placeholderTab.boardUrl,
            ensuredBoardId = 42L,
        )
        val viewModel = dependencies.createViewModel()

        val uiState = viewModel.uiStateFor(placeholderTab.boardUrl)
        val collectJob = backgroundScope.launch { uiState.collect() }
        advanceUntilIdle()

        assertEquals(42L, dependencies.openTabs.value.first().boardId)
        assertEquals(42L, uiState.value.boardInfo.boardId)
        assertTrue(dependencies.ensuredBoards.any { board ->
            board.boardId == 0L && board.url == placeholderTab.boardUrl
        })
        verify(atLeast = 1) { dependencies.boardRepository.observeThreads(42L) }
        verify(atLeast = 1) { dependencies.threadStateRepository.observeThreadStateMapByBoard(42L) }
        coVerify(atLeast = 1) {
            dependencies.boardRepository.refreshThreadList(
                boardId = 42L,
                subjectUrl = "https://example.com/test/subject.txt",
                refreshStartAt = any(),
                isManual = false,
                onProgress = any(),
            )
        }
        collectJob.cancelAndJoin()
    }

    @Test
    fun uiStateFor_withCachedThreads_skipsInitialAutoRefresh() = runTest {
        val tab = boardTab("https://example.com/test/", "board", boardId = 1L)
        val dependencies = mockDependencies(
            tabs = listOf(tab),
            selectedTabKey = tab.boardUrl,
            hasCachedThreads = true,
        )
        val viewModel = dependencies.createViewModel()

        val uiState = viewModel.uiStateFor(tab.boardUrl)
        val collectJob = backgroundScope.launch { uiState.collect() }
        advanceUntilIdle()

        coVerify(exactly = 0) {
            dependencies.boardRepository.refreshThreadList(
                boardId = any(),
                subjectUrl = any(),
                refreshStartAt = any(),
                isManual = any(),
                onProgress = any(),
            )
        }
        assertFalse(uiState.value.resetScroll)
        assertFalse(uiState.value.isLoading)
        collectJob.cancelAndJoin()
    }

    private fun mockDependencies(
        tabs: List<BoardTabInfo>,
        selectedTabKey: String?,
        suspendRefresh: Boolean = false,
        refreshReturnsFalse: Boolean = false,
        ensuredBoardId: Long = 1L,
        hasCachedThreads: Boolean = false,
    ): RouteDependencies {
        val openTabs = MutableStateFlow(tabs)
        val selectedKey = MutableStateFlow<String?>(selectedTabKey)
        val sessionStates = MutableStateFlow(tabs.associate { it.boardUrl to BoardSessionState() })
        val store = mockk<TabSessionStore>(relaxed = true)
        every { store.openBoardTabs } returns openTabs
        every { store.selectedBoardTabKey } returns selectedKey
        every { store.boardSessionStates } returns sessionStates
        every { store.boardBookmarkSheetHolder(any()).uiState } returns MutableStateFlow(com.websarva.wings.android.slevo.ui.common.bookmark.BookmarkSheetUiState())
        every { store.threadBookmarkSheetHolder(any()).uiState } returns MutableStateFlow(com.websarva.wings.android.slevo.ui.common.bookmark.BookmarkSheetUiState())
        every { store.boardPostDialogController(any()) } returns mockk(relaxed = true)
        every { store.boardPostDialogSuccessEvents(any()) } returns MutableSharedFlow()
        every { store.getBoardSessionState(any()) } answers { sessionStates.value[firstArg<String>()] ?: BoardSessionState() }
        every { store.updateBoardSessionState(any(), any()) } answers {
            val key = firstArg<String>()
            val transform = secondArg<(BoardSessionState) -> BoardSessionState>()
            sessionStates.value = sessionStates.value + (key to transform(sessionStates.value[key] ?: BoardSessionState()))
        }
        every { store.updateBoardResolvedInfo(any(), any(), any()) } answers {
            val boardUrl = firstArg<String>()
            val boardId = secondArg<Long>()
            val boardName = thirdArg<String?>()
            openTabs.value = openTabs.value.map { tab ->
                if (tab.boardUrl == boardUrl) {
                    tab.copy(
                        boardId = boardId,
                        boardName = boardName?.takeIf(String::isNotBlank) ?: tab.boardName,
                    )
                } else {
                    tab
                }
            }
        }

        val boardRepository = mockk<BoardRepository>()
        val ensuredBoards = mutableListOf<BoardInfo>()
        val boardRefreshCancelled = MutableStateFlow(false)
        every { boardRepository.observeThreads(any()) } answers {
            val boardId = firstArg<Long>()
            val boardName = openTabs.value.find { it.boardId == boardId }?.boardName ?: "board-$boardId"
            flowOf(listOf(ThreadInfo(title = boardName, key = "1")))
        }
        coEvery {
            boardRepository.refreshThreadList(
                boardId = any(),
                subjectUrl = any(),
                refreshStartAt = any(),
                isManual = any(),
                onProgress = any(),
            )
        } coAnswers {
            if (suspendRefresh) {
                suspendCancellableCoroutine { continuation ->
                    continuation.invokeOnCancellation { boardRefreshCancelled.value = true }
                }
            } else if (refreshReturnsFalse) {
                false
            } else {
                true
            }
        }
        coEvery { boardRepository.ensureBoard(any()) } answers {
            firstArg<BoardInfo>().also(ensuredBoards::add).boardId.takeIf { it != 0L } ?: ensuredBoardId
        }
        coEvery { boardRepository.hasCachedThreads(any()) } returns hasCachedThreads
        coEvery { boardRepository.fetchBoardNoname(any()) } returns null
        coEvery { boardRepository.updateBaseline(any(), any()) } returns Unit

        val bookmarkBoardRepository = mockk<BookmarkBoardRepository>()
        every { bookmarkBoardRepository.getBoardWithBookmarkAndGroupByUrlFlow(any()) } returns flowOf(null)
        val threadBookmarkRepository = mockk<ThreadBookmarkRepository>()
        every { threadBookmarkRepository.getBookmarkWithGroup(any(), any()) } returns flowOf(null)

        val ngRepository = mockk<NgRepository>()
        every { ngRepository.observeNgs() } returns flowOf(emptyList())

        val settingsRepository = mockk<SettingsRepository>()
        every { settingsRepository.observeGestureSettings() } returns flowOf(com.websarva.wings.android.slevo.data.model.GestureSettings.DEFAULT)

        val historyRepository = mockk<ThreadHistoryRepository>()
        every { historyRepository.observeHistoryReadStateMap(any()) } returns flowOf(emptyMap())

        val threadStateRepository = mockk<ThreadStateRepository>()
        every { threadStateRepository.observeThreadStateMapByBoard(any()) } returns flowOf(emptyMap())

        return RouteDependencies(
            store = store,
            openTabs = openTabs,
            sessionStates = sessionStates,
            ensuredBoards = ensuredBoards,
            boardRefreshCancelled = boardRefreshCancelled,
            boardRepository = boardRepository,
            bookmarkBoardRepository = bookmarkBoardRepository,
            threadBookmarkRepository = threadBookmarkRepository,
            ngRepository = ngRepository,
            settingsRepository = settingsRepository,
            historyRepository = historyRepository,
            threadStateRepository = threadStateRepository,
            boardThreadListTransformUseCase = BoardThreadListTransformUseCase(),
            logger = mockk(relaxed = true),
        )
    }

    private data class RouteDependencies(
        val store: TabSessionStore,
        val openTabs: MutableStateFlow<List<BoardTabInfo>>,
        val sessionStates: MutableStateFlow<Map<String, BoardSessionState>>,
        val ensuredBoards: MutableList<BoardInfo>,
        val boardRefreshCancelled: MutableStateFlow<Boolean>,
        val boardRepository: BoardRepository,
        val bookmarkBoardRepository: BookmarkBoardRepository,
        val threadBookmarkRepository: ThreadBookmarkRepository,
        val ngRepository: NgRepository,
        val settingsRepository: SettingsRepository,
        val historyRepository: ThreadHistoryRepository,
        val threadStateRepository: ThreadStateRepository,
        val boardThreadListTransformUseCase: BoardThreadListTransformUseCase,
        val logger: AppLogger,
    ) {
        fun createViewModel(): BoardRouteViewModel {
            return BoardRouteViewModel(
                tabSessionStore = store,
                boardRepository = boardRepository,
                bookmarkBoardRepository = bookmarkBoardRepository,
                threadBookmarkRepository = threadBookmarkRepository,
                ngRepository = ngRepository,
                settingsRepository = settingsRepository,
                historyRepository = historyRepository,
                threadStateRepository = threadStateRepository,
                boardThreadListTransformUseCase = boardThreadListTransformUseCase,
                logger = logger,
            )
        }
    }

    private fun boardTab(url: String, name: String, boardId: Long = 1L): BoardTabInfo {
        return BoardTabInfo(
            boardId = boardId,
            boardName = name,
            boardUrl = url,
            serviceName = "5ch",
        )
    }

    /** protected onCleared をテストから呼び出す。 */
    private fun invokeOnCleared(viewModel: BoardRouteViewModel) {
        val method = BoardRouteViewModel::class.java.getDeclaredMethod("onCleared")
        method.isAccessible = true
        method.invoke(viewModel)
    }
}
