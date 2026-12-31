package com.websarva.wings.android.slevo.ui.board.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberContainedSearchBarState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.websarva.wings.android.slevo.ui.theme.SlevoTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * [BoardTopBar]・[BoardSearchResultContainer]・[BoardFloatingToolbar] の表示切替とコールバックを検証する。
 */
@OptIn(ExperimentalMaterial3Api::class)
class BoardTopBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun boardTopBar_switchesPlaceholderAndHidesTitleWhenScrolled() {
        var isScrolled by mutableStateOf(false)
        var searchClicks = 0
        var infoClicks = 0

        composeRule.setContent {
            SlevoTheme {
                val searchBarState = rememberContainedSearchBarState()
                BoardTopBar(
                    title = "スマートフォンアプリ",
                    searchBarState = searchBarState,
                    isScrolled = isScrolled,
                    onMenuClick = {},
                    onSearchBarClick = { searchClicks++ },
                    onInfoClick = { infoClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("スマートフォンアプリ").assertIsDisplayed()
        composeRule.onNodeWithText("検索").assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription("詳細を表示").performClick()
        assertEquals(1, searchClicks)
        assertEquals(1, infoClicks)

        composeRule.runOnIdle { isScrolled = true }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("スマートフォンアプリ").assertDoesNotExist()
        composeRule.onNodeWithText("スマートフォンアプリを検索").assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription("メニュー").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("詳細を表示").performClick()
        assertEquals(2, searchClicks)
        assertEquals(2, infoClicks)
    }

    @Test
    fun boardSearchResultContainer_hidesContentWhenBlankAndShowsEmptyOrResultsWhenTyped() {
        var query by mutableStateOf("")
        var hasMatches by mutableStateOf(false)

        composeRule.setContent {
            SlevoTheme {
                BoardSearchResultContainer(
                    query = query,
                    hasMatches = hasMatches,
                    resultsContent = { Text("一致スレッド") },
                )
            }
        }

        composeRule.onNodeWithText("一致スレッド").assertDoesNotExist()
        composeRule.onNodeWithText("一致するスレッドがありません").assertDoesNotExist()

        composeRule.runOnIdle {
            query = "存在しない"
            hasMatches = false
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("一致するスレッドがありません").assertIsDisplayed()
        composeRule.onNodeWithText("一致スレッド").assertDoesNotExist()

        composeRule.runOnIdle {
            query = "Compose"
            hasMatches = true
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("一致スレッド").assertIsDisplayed()
        composeRule.onNodeWithText("一致するスレッドがありません").assertDoesNotExist()
    }

    @Test
    fun boardFloatingToolbar_invokesRefreshSortAndPostCallbacks() {
        var refreshClicks = 0
        var sortClicks = 0
        var postClicks = 0

        composeRule.setContent {
            SlevoTheme {
                BoardFloatingToolbar(
                    onRefreshClick = { refreshClicks++ },
                    onSortClick = { sortClicks++ },
                    onPostClick = { postClicks++ },
                )
            }
        }

        composeRule.onNodeWithContentDescription("更新").performClick()
        composeRule.onNodeWithContentDescription("並び替え").performClick()
        composeRule.onNodeWithContentDescription("スレッド作成").performClick()

        assertEquals(1, refreshClicks)
        assertEquals(1, sortClicks)
        assertEquals(1, postClicks)
    }
}
