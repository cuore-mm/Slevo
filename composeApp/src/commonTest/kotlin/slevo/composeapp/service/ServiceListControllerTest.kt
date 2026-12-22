package slevo.composeapp.service

import slevo.service.ServiceListItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** サービス一覧の読み込み状態、ダイアログ、選択モードの状態遷移を確認する。 */
class ServiceListControllerTest {
    private val service = ServiceListItem("5ch.io", "5ch.io", 1072)

    /** 読み込み開始・成功・失敗で状態とエラーが切り替わる。 */
    @Test
    fun updatesLoadingAndServices() {
        val controller = ServiceListController()

        controller.onLoadStarted()
        assertTrue(controller.state.value.isLoading)
        assertNull(controller.state.value.errorMessage)

        controller.onServicesLoaded(listOf(service))
        assertEquals(listOf(service), controller.state.value.services)
        assertFalse(controller.state.value.isLoading)
        assertNull(controller.state.value.errorMessage)

        controller.onLoadFailed("通信に失敗しました")
        assertEquals("通信に失敗しました", controller.state.value.errorMessage)
        assertFalse(controller.state.value.isLoading)
    }

    /** 追加ダイアログの開閉、URL入力、確定後のクリアを確認する。 */
    @Test
    fun addDialogKeepsUrlAndClearsAfterConfirm() {
        val controller = ServiceListController()

        controller.toggleAddDialog(true)
        controller.updateEnteredUrl("https://menu.5ch.io/bbsmenu.html")
        assertTrue(controller.state.value.showAddDialog)
        assertEquals("https://menu.5ch.io/bbsmenu.html", controller.state.value.enteredUrl)

        controller.onAddConfirmed()
        assertFalse(controller.state.value.showAddDialog)
        assertEquals("", controller.state.value.enteredUrl)
    }

    /** 選択モード、選択項目、削除確定後の解除を確認する。 */
    @Test
    fun selectionModeAndDeleteConfirmClearSelection() {
        val controller = ServiceListController()

        controller.toggleSelectMode(true)
        controller.toggleSelect("1")
        controller.toggleSelect("2")
        controller.toggleSelect("1")
        assertEquals(setOf("2"), controller.state.value.selected)
        assertTrue(controller.state.value.selectMode)

        controller.toggleDeleteDialog(true)
        controller.onDeleteConfirmed()
        assertFalse(controller.state.value.showDeleteDialog)
        assertFalse(controller.state.value.selectMode)
        assertTrue(controller.state.value.selected.isEmpty())
    }
}
