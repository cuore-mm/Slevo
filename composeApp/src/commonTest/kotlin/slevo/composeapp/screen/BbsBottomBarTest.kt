package slevo.composeapp.screen

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** 共通ボトムバーがタイトル、操作、縮退時操作、検索バーを共通の構造で扱うことを確認する。 */
@OptIn(ExperimentalTestApi::class)
class BbsBottomBarTest {
    @Test
    fun showsTitleAndActionsAndReportsCallbacks() = runComposeUiTest {
        var backClicks = 0
        var searchClicks = 0
        var refreshClicks = 0
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                BbsBottomBar(
                    title = "ニュース速報+",
                    onBack = { backClicks++ },
                    actions = listOf(
                        BbsScreenAction(
                            icon = Icons.Outlined.Search,
                            contentDescription = "検索",
                            onClick = { searchClicks++ },
                        ),
                        BbsScreenAction(
                            icon = Icons.Outlined.Refresh,
                            contentDescription = "更新",
                            onClick = { refreshClicks++ },
                        ),
                    ),
                )
            }
        }

        onNodeWithText("ニュース速報+").assertIsDisplayed()
        onNodeWithContentDescription("戻る").performClick()
        onNodeWithContentDescription("検索").performClick()
        onNodeWithContentDescription("更新").performClick()
        assertEquals(1, backClicks)
        assertEquals(1, searchClicks)
        assertEquals(1, refreshClicks)
    }

    @Test
    fun collapsedStateShowsCollapsedActionInsteadOfActionRow() = runComposeUiTest {
        var createClicks = 0
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                BbsBottomBar(
                    title = "板",
                    actions = listOf(
                        BbsScreenAction(
                            icon = Icons.Outlined.Search,
                            contentDescription = "検索",
                            onClick = {},
                        ),
                    ),
                    collapsedAction = BbsScreenAction(
                        icon = Icons.Outlined.Create,
                        contentDescription = "スレッド作成",
                        onClick = { createClicks++ },
                    ),
                    actionsProgress = 0f,
                )
            }
        }

        onNodeWithContentDescription("検索").assertDoesNotExist()
        onNodeWithContentDescription("スレッド作成").performClick()
        assertEquals(1, createClicks)
    }

    @Test
    fun searchModeShowsInputTrailingActionClearAndClose() = runComposeUiTest {
        val queries = mutableListOf<String>()
        var closeClicks = 0
        var query by mutableStateOf("")
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                BbsBottomBar(
                    actions = emptyList(),
                    title = "板",
                    isSearchActive = true,
                    searchQuery = query,
                    onSearchQueryChange = {
                        query = it
                        queries += it
                    },
                    onCloseSearch = { closeClicks++ },
                    searchTrailingContent = { Text("音声入力") },
                )
            }
        }

        onNodeWithText("音声入力").assertIsDisplayed()
        onNodeWithTag("bbs-search-field").performTextInput("ニュース")
        waitForIdle()
        onNodeWithContentDescription("検索語を消去").performClick()
        onNodeWithContentDescription("検索を閉じる").performClick()

        assertEquals("ニュース", queries.first())
        assertEquals("", query)
        assertEquals(1, closeClicks)
    }
}
