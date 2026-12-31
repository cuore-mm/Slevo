package com.websarva.wings.android.slevo.ui.board.components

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
 * [BoardTopBar]・[BoardSearchAppBar]・[BoardFloatingToolbar] の表示切替とコールバックを検証する。
 */
class BoardTopBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun boardTopBar_displaysTitleWhenNormalAndHidesTitleWhenScrolled() {
        var isScrolled by mutableStateOf(false)
        var sortClicks = 0
        var infoClicks = 0

        composeRule.setContent {
            SlevoTheme {
                BoardTopBar(
                    title = "スマートフォンアプリ",
                    isScrolled = isScrolled,
                    onMenuClick = {},
                    onSortClick = { sortClicks++ },
                    onInfoClick = { infoClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("スマートフォンアプリ").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("並び替え").performClick()
        composeRule.onNodeWithContentDescription("詳細を表示").performClick()
        assertEquals(1, sortClicks)
        assertEquals(1, infoClicks)

        composeRule.runOnIdle { isScrolled = true }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("スマートフォンアプリ").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("メニュー").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("並び替え").performClick()
        composeRule.onNodeWithContentDescription("詳細を表示").performClick()
        assertEquals(2, sortClicks)
        assertEquals(2, infoClicks)
    }

    @Test
    fun boardSearchAppBar_switchesTrailingActionBetweenVoiceAndClear() {
        var query by mutableStateOf("")
        var voiceClicks = 0
        var closeClicks = 0

        composeRule.setContent {
            SlevoTheme {
                BoardSearchAppBar(
                    query = query,
                    onQueryChange = { query = it },
                    onCloseSearch = { closeClicks++ },
                    onVoiceSearchClick = { voiceClicks++ },
                    autoFocus = false,
                )
            }
        }

        composeRule.onNodeWithContentDescription("音声入力").performClick()
        assertEquals(1, voiceClicks)

        composeRule.runOnIdle { query = "Compose" }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("検索をクリア").performClick()
        assertEquals("", query)

        composeRule.onNodeWithContentDescription("戻る").performClick()
        assertEquals(1, closeClicks)
    }

    @Test
    fun boardFloatingToolbar_invokesRefreshSearchAndPostCallbacks() {
        var refreshClicks = 0
        var searchClicks = 0
        var postClicks = 0

        composeRule.setContent {
            SlevoTheme {
                BoardFloatingToolbar(
                    onRefreshClick = { refreshClicks++ },
                    onSearchClick = { searchClicks++ },
                    onPostClick = { postClicks++ },
                )
            }
        }

        composeRule.onNodeWithContentDescription("更新").performClick()
        composeRule.onNodeWithContentDescription("検索").performClick()
        composeRule.onNodeWithContentDescription("スレッド作成").performClick()

        assertEquals(1, refreshClicks)
        assertEquals(1, searchClicks)
        assertEquals(1, postClicks)
    }
}
