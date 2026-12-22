package slevo.composeapp.service

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import slevo.service.ServiceListItem
import kotlin.test.Test
import kotlin.test.assertEquals

/** サービス一覧のTopBar切り替えと追加・削除ダイアログの操作を確認する。 */
@OptIn(ExperimentalTestApi::class)
class ServiceListScaffoldTest {
    private val service = ServiceListItem("5ch.io", "5ch.io", 1072)

    /** 通常TopBarの追加ボタンと、選択TopBarの件数・戻る操作を確認する。 */
    @Test
    fun switchesBetweenNormalAndSelectionTopBars() = runComposeUiTest {
        var state by mutableStateOf(ServiceListUiState(services = listOf(service)))
        var addClicks = 0
        var exitClicks = 0
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ServiceListScaffold(
                    state = state,
                    onServiceClick = {},
                    onServiceLongClick = {},
                    onExitSelection = { exitClicks++ },
                    onAddClick = { addClicks++ },
                    onUrlChange = {},
                    onAddConfirm = {},
                    onAddDismiss = {},
                    onDeleteConfirm = {},
                    onDeleteDismiss = {},
                )
            }
        }

        onNodeWithContentDescription("板を追加").assertIsDisplayed().performClick()
        assertEquals(1, addClicks)

        state = state.copy(selectMode = true, selected = setOf(service.key))
        waitForIdle()
        onNodeWithText("1件選択").assertIsDisplayed()
        onNodeWithContentDescription("板を追加").assertDoesNotExist()
        onNodeWithContentDescription("戻る").performClick()
        assertEquals(1, exitClicks)
    }

    /** 追加ダイアログの表示、入力値、確定・キャンセルを通知する。 */
    @Test
    fun showsAddDialogAndReportsConfirmAndDismiss() = runComposeUiTest {
        var confirmClicks = 0
        var dismissClicks = 0
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ServiceListScaffold(
                    state = ServiceListUiState(
                        services = listOf(service),
                        showAddDialog = true,
                        enteredUrl = "https://menu.5ch.io/bbsmenu.html",
                    ),
                    onServiceClick = {},
                    onServiceLongClick = {},
                    onExitSelection = {},
                    onAddClick = {},
                    onUrlChange = {},
                    onAddConfirm = { confirmClicks++ },
                    onAddDismiss = { dismissClicks++ },
                    onDeleteConfirm = {},
                    onDeleteDismiss = {},
                )
            }
        }

        onNodeWithText("BBSMenuのURLを入力してください").assertIsDisplayed()
        onNodeWithText("追加").performClick()
        assertEquals(1, confirmClicks)
        onNodeWithText("キャンセル").performClick()
        assertEquals(1, dismissClicks)
    }

    /** 削除ダイアログに選択件数を表示し、確定・キャンセルを通知する。 */
    @Test
    fun showsDeleteDialogAndReportsConfirmAndDismiss() = runComposeUiTest {
        var confirmClicks = 0
        var dismissClicks = 0
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                ServiceListScaffold(
                    state = ServiceListUiState(
                        services = listOf(service),
                        showDeleteDialog = true,
                        selected = setOf("1", "2"),
                    ),
                    onServiceClick = {},
                    onServiceLongClick = {},
                    onExitSelection = {},
                    onAddClick = {},
                    onUrlChange = {},
                    onAddConfirm = {},
                    onAddDismiss = {},
                    onDeleteConfirm = { confirmClicks++ },
                    onDeleteDismiss = { dismissClicks++ },
                )
            }
        }

        onNodeWithText("2件の掲示板を削除しますか？").assertIsDisplayed()
        onNodeWithText("削除").performClick()
        assertEquals(1, confirmClicks)
        onNodeWithText("キャンセル").performClick()
        assertEquals(1, dismissClicks)
    }
}
