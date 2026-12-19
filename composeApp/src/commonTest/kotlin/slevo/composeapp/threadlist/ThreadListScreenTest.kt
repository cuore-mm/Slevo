package slevo.composeapp.threadlist

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import com.websarva.wings.android.slevo.data.model.ThreadDate
import com.websarva.wings.android.slevo.ui.board.state.ThreadSortKey
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import slevo.thread.ThreadListItem
import kotlin.test.Test
import kotlin.test.assertEquals

/** スレ一覧画面が、行の表示、検索、並び替え、読み込み・空・エラー状態を扱うことを確認する。 */
@OptIn(ExperimentalTestApi::class)
class ThreadListScreenTest {
    private val first = ThreadListItem(
        key = "1700000001",
        title = "ニュース速報のスレ",
        resCount = 23,
        date = ThreadDate(2023, 11, 15, 7, 13, "水"),
        momentum = 3.5,
    )
    private val second = ThreadListItem(
        key = "1700000002",
        title = "雑談スレ",
        resCount = 12,
        date = ThreadDate(2023, 11, 16, 8, 5, "木"),
        momentum = 1.2,
    )

    @Test
    fun showsThreadsAndReportsSelectionAndBack() = runComposeUiTest {
        var clicked: ThreadListItem? = null
        var backClicks = 0
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ThreadListScreen(
                    state = ThreadListUiState(title = "ニュース速報+", threads = listOf(first, second)),
                    onEvent = {},
                    onThreadClick = { clicked = it },
                    onBack = { backClicks++ },
                )
            }
        }

        onNodeWithText("ニュース速報+").assertIsDisplayed()
        onNodeWithText("ニュース速報のスレ").assertIsDisplayed()
        onNodeWithText("  23").assertIsDisplayed()
        onNodeWithText("new").assertDoesNotExist()
        onNodeWithText("ニュース速報のスレ").performClick()
        assertEquals(first, clicked)
        onNodeWithContentDescription("戻る").performClick()
        assertEquals(1, backClicks)
    }

    @Test
    fun headerActionsEmitEventsAndSearchChangesQuery() = runComposeUiTest {
        val events = mutableListOf<ThreadListEvent>()
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ThreadListScreen(
                    state = ThreadListUiState(title = "ニュース速報+", threads = listOf(first)),
                    onEvent = { events += it },
                    onThreadClick = {},
                )
            }
        }

        onNodeWithContentDescription("並び替え").performClick()
        onNodeWithContentDescription("更新").performClick()
        onNodeWithContentDescription("検索").performClick()
        assertEquals(
            listOf(
                ThreadListEvent.OpenSortSheet,
                ThreadListEvent.Refresh,
                ThreadListEvent.OpenSearch,
            ),
            events,
        )
    }

    @Test
    fun activeSearchShowsFieldAndEmitsQueryAndClose() = runComposeUiTest {
        val events = mutableListOf<ThreadListEvent>()
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ThreadListScreen(
                    state = ThreadListUiState(
                        title = "ニュース速報+",
                        threads = listOf(first),
                        isSearchActive = true,
                    ),
                    onEvent = { events += it },
                    onThreadClick = {},
                )
            }
        }

        onNodeWithTag("bbs-search-field").performTextInput("ニュース")
        onNodeWithContentDescription("検索を閉じる").performClick()

        assertEquals(ThreadListEvent.SearchQueryChanged("ニュース"), events.first())
        assertEquals(ThreadListEvent.CloseSearch, events.last())
    }

    @Test
    fun sortSheetSelectsKeyAndDisablesOrderForDefault() = runComposeUiTest {
        val events = mutableListOf<ThreadListEvent>()
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ThreadListScreen(
                    state = ThreadListUiState(
                        title = "ニュース速報+",
                        threads = listOf(first, second),
                        showSortSheet = true,
                        sortKey = ThreadSortKey.DEFAULT,
                        isSortAscending = false,
                    ),
                    onEvent = { events += it },
                    onThreadClick = {},
                )
            }
        }

        onNodeWithContentDescription("降順").assertIsNotEnabled()
        onNodeWithText("勢い").performClick()
        assertEquals(listOf<ThreadListEvent>(ThreadListEvent.SortKeySelected(ThreadSortKey.MOMENTUM)), events)
    }

    @Test
    fun sortSheetTogglesOrderForNonDefaultSort() = runComposeUiTest {
        val events = mutableListOf<ThreadListEvent>()
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ThreadListScreen(
                    state = ThreadListUiState(
                        title = "ニュース速報+",
                        threads = listOf(first, second),
                        showSortSheet = true,
                        sortKey = ThreadSortKey.MOMENTUM,
                        isSortAscending = true,
                    ),
                    onEvent = { events += it },
                    onThreadClick = {},
                )
            }
        }

        onNodeWithContentDescription("昇順").performClick()
        assertEquals(listOf<ThreadListEvent>(ThreadListEvent.ToggleSortOrder), events)
    }

    @Test
    fun showsLoadingEmptyAndErrorStates() = runComposeUiTest {
        var state by mutableStateOf(
            ThreadListUiState(title = "板", isLoading = true),
        )
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ThreadListScreen(
                    state = state,
                    onEvent = {},
                    onThreadClick = {},
                )
            }
        }
        onNodeWithTag("thread-list-loading").assertIsDisplayed()

        state = ThreadListUiState(title = "板")
        waitForIdle()
        onNodeWithTag("thread-list-empty").assertIsDisplayed()

        state = ThreadListUiState(title = "板", errorMessage = "一覧を取得できません")
        waitForIdle()
        onNodeWithText("一覧を取得できません").assertIsDisplayed()
        onNodeWithText("再試行").assertIsDisplayed()
    }

    @Test
    fun keepsThreadsWhenRefreshFailsAndReportsRetry() = runComposeUiTest {
        val events = mutableListOf<ThreadListEvent>()
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ThreadListScreen(
                    state = ThreadListUiState(
                        title = "板",
                        threads = listOf(first),
                        errorMessage = "更新に失敗しました",
                    ),
                    onEvent = { events += it },
                    onThreadClick = {},
                )
            }
        }

        onNodeWithText("ニュース速報のスレ").assertIsDisplayed()
        onNodeWithText("更新に失敗しました").assertIsDisplayed()
        onNodeWithText("再試行").performClick()
        assertEquals(listOf<ThreadListEvent>(ThreadListEvent.Refresh), events)
    }

    @Test
    fun showsExistingReadAndNewInformationWhenProvided() = runComposeUiTest {
        val visited = first.copy(isVisited = true, newResCount = 2)
        val newThread = second.copy(isNew = true)
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ThreadListScreen(
                    state = ThreadListUiState(title = "板", threads = listOf(visited, newThread)),
                    onEvent = {},
                    onThreadClick = {},
                )
            }
        }

        onNodeWithText("new").assertIsDisplayed()
        onNodeWithText("2").assertIsDisplayed()
    }
}
