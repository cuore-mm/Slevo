package slevo.composeapp.service

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import slevo.service.ServiceListItem
import kotlin.test.Test
import kotlin.test.assertEquals

/** サービス一覧の画面全体が、表示とプラットフォーム別の操作提供を切り替えることを確認する。 */
@OptIn(ExperimentalTestApi::class)
class ServiceListScreenTest {
    private val service = ServiceListItem("5ch.io", "5ch.io", 1072)

    @Test
    fun showsServiceWithoutMissingPlatformActions() = runComposeUiTest {
        var clicked: ServiceListItem? = null
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ServiceListScreen(
                    state = ServiceListUiState(title = "板一覧", services = listOf(service)),
                    onServiceClick = { clicked = it },
                )
            }
        }
        onNodeWithText("板一覧").assertIsDisplayed()
        onNodeWithText("5ch.io").assertIsDisplayed()
        onNodeWithText("(1072)").assertIsDisplayed()
        onNodeWithContentDescription("板を追加").assertDoesNotExist()
        onNodeWithText("5ch.io").performClick()
        assertEquals(service, clicked)
    }

    @Test
    fun showsAddAndSelectionOperationsOnlyWhenProvided() = runComposeUiTest {
        var addClicks = 0
        var exitClicks = 0
        var toggled: ServiceListItem? = null
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ServiceListScreen(
                    state = ServiceListUiState(
                        services = listOf(service),
                        selectionMode = true,
                        selectedKeys = setOf(service.key),
                    ),
                    onServiceClick = {},
                    onSelectionToggle = { toggled = it },
                    onExitSelection = { exitClicks++ },
                    onAddClick = { addClicks++ },
                )
            }
        }
        onNodeWithText("1件選択").assertIsDisplayed()
        onNodeWithContentDescription("板を追加").assertDoesNotExist()
        onNodeWithContentDescription("戻る").performClick()
        assertEquals(1, exitClicks)
        onNodeWithText("5ch.io").performClick()
        assertEquals(service, toggled)
        assertEquals(0, addClicks)
    }

    @Test
    fun showsErrorAndInvokesRetry() = runComposeUiTest {
        var retries = 0
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ServiceListScreen(
                    state = ServiceListUiState(errorMessage = "一覧を取得できません"),
                    onServiceClick = {},
                    onRetry = { retries++ },
                )
            }
        }
        onNodeWithText("一覧を取得できません").assertIsDisplayed()
        onNodeWithText("再試行").performClick()
        assertEquals(1, retries)
    }

    @Test
    fun showsEmptyAndLoadingStates() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ServiceListScreen(
                    state = ServiceListUiState(isLoading = true),
                    onServiceClick = {},
                )
            }
        }
        onNodeWithTag("service-loading").assertIsDisplayed()
    }

    @Test
    fun showsEmptyMessageWhenNoServices() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ServiceListScreen(
                    state = ServiceListUiState(),
                    onServiceClick = {},
                )
            }
        }
        onNodeWithTag("service-empty").assertIsDisplayed()
    }
}
