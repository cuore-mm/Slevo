package slevo.composeapp.service

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import slevo.service.ServiceListItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** サービス一覧のカード、空表示、スピナー表示を確認する。 */
@OptIn(ExperimentalTestApi::class)
class ServiceListScreenTest {
    private val service = ServiceListItem("1", "5ch.io", 1072)

    /** サービスカードのアイコン、名前、板数と通常タップ・長押しを通知する。 */
    @Test
    fun showsServiceCardAndReportsClicks() = runComposeUiTest {
        var clicked: ServiceListItem? = null
        var longClicked: ServiceListItem? = null
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ServiceListScreen(
                    uiState = ServiceListUiState(services = listOf(service)),
                    onClick = { clicked = it },
                    onLongClick = { longClicked = it },
                )
            }
        }

        onNodeWithText("5ch.io").assertIsDisplayed()
        onNodeWithText("(1072)").assertIsDisplayed()
        onNodeWithText("5ch.io").performClick()
        assertEquals(service, clicked)

        onNodeWithText("5ch.io").performTouchInput { longClick() }
        assertEquals(service, longClicked)
    }

    /** 選択モード中のタップは通常遷移ではなく選択切替のコールバックを呼ぶ。 */
    @Test
    fun selectionModeClickUsesLongClickCallback() = runComposeUiTest {
        var clicked: ServiceListItem? = null
        var longClicked: ServiceListItem? = null
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ServiceListScreen(
                    uiState = ServiceListUiState(
                        services = listOf(service),
                        selectMode = true,
                        selected = setOf(service.key),
                    ),
                    onClick = { clicked = it },
                    onLongClick = { longClicked = it },
                )
            }
        }

        onNodeWithText("5ch.io").performClick()
        assertEquals(null, clicked)
        assertEquals(service, longClicked)
    }

    /** サービスが空なら旧Androidと同じ空メッセージを表示する。 */
    @Test
    fun showsEmptyState() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ServiceListScreen(
                    uiState = ServiceListUiState(),
                    onClick = {},
                    onLongClick = {},
                )
            }
        }

        onNodeWithTag("service-empty").assertIsDisplayed()
    }

    /** エラー状態でも旧画面にない再試行ボタンは追加しない。 */
    @Test
    fun errorStateDoesNotAddRetryButton() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ServiceListScreen(
                    uiState = ServiceListUiState(errorMessage = "一覧を取得できません"),
                    onClick = {},
                    onLongClick = {},
                )
            }
        }

        onNodeWithText("再試行").assertDoesNotExist()
        onNodeWithTag("service-empty").assertIsDisplayed()
    }

    /** 渡したcontentPaddingは一覧本体の内側余白として使う。 */
    @Test
    fun appliesContentPaddingToList() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ServiceListScreen(
                    uiState = ServiceListUiState(services = listOf(service)),
                    contentPadding = PaddingValues(top = 60.dp),
                    onClick = {},
                    onLongClick = {},
                )
            }
        }

        val top = onNodeWithText("5ch.io").fetchSemanticsNode().boundsInRoot.top
        assertTrue(top >= 50f, "expected top content padding, but top was $top")
    }

    /** 読み込み中は300ms待ってスピナーを表示し、完了後も最低300msは表示する。 */
    @Test
    fun spinnerWaits300MsAndKeepsMinimumDisplayTime() = runComposeUiTest {
        mainClock.autoAdvance = false
        var isLoading by mutableStateOf(true)
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ServiceListScreen(
                    uiState = ServiceListUiState(
                        services = listOf(service),
                        isLoading = isLoading,
                    ),
                    onClick = {},
                    onLongClick = {},
                )
            }
        }
        // setContent advances the first frame while the producer starts, so keep total below 300ms here.
        mainClock.advanceTimeBy(280)
        onNodeWithTag("service-loading").assertDoesNotExist()

        mainClock.advanceTimeBy(30)
        onNodeWithTag("service-loading").assertIsDisplayed()

        isLoading = false
        mainClock.advanceTimeBy(1)
        onNodeWithTag("service-loading").assertIsDisplayed()

        mainClock.advanceTimeBy(300)
        onNodeWithTag("service-loading").assertDoesNotExist()
    }
}
