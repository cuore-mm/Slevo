package slevo.composeapp.service

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.websarva.wings.android.slevo.ui.bbslist.service.ServiceListTopBarScreen
import com.websarva.wings.android.slevo.ui.common.SelectedTopBarScreen
import com.websarva.wings.android.slevo.ui.common.mergeScaffoldPaddingValues
import slevo.service.ServiceListItem

/** サービス一覧のTopBar切り替え、一覧、追加・削除ダイアログを配置する画面ラッパー。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServiceListScaffold(
    state: ServiceListUiState,
    onServiceClick: (ServiceListItem) -> Unit,
    onServiceLongClick: (ServiceListItem) -> Unit,
    onExitSelection: () -> Unit,
    onAddClick: () -> Unit,
    onUrlChange: (String) -> Unit,
    onAddConfirm: () -> Unit,
    onAddDismiss: () -> Unit,
    onDeleteConfirm: () -> Unit,
    onDeleteDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    listState: LazyListState = rememberLazyListState(),
) {
    // --- Screen frame ---
    Scaffold(
        modifier = modifier,
        topBar = {
            Box {
                // 通常モードの AppBar
                AnimatedVisibility(
                    visible = !state.selectMode,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    ServiceListTopBarScreen(
                        onNavigationClick = {},
                        onAddClick = onAddClick,
                        onSearchClick = {},
                    )
                }
                // 編集モードの AppBar（上からスライドダウン）
                AnimatedVisibility(
                    visible = state.selectMode,
                    enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
                ) {
                    SelectedTopBarScreen(
                        onBack = onExitSelection,
                        selectedCount = state.selected.size,
                    )
                }
            }
        },
    ) { innerPadding ->
        val listPadding = mergeScaffoldPaddingValues(innerPadding, contentPadding)
        // --- Service list ---
        ServiceListScreen(
            uiState = state,
            modifier = Modifier.fillMaxSize(),
            contentPadding = listPadding,
            listState = listState,
            onClick = onServiceClick,
            onLongClick = onServiceLongClick,
        )

        // --- Dialogs ---
        if (state.showAddDialog) {
            AddBbsDialog(
                onDismissRequest = onAddDismiss,
                enteredUrl = state.enteredUrl,
                onUrlChange = onUrlChange,
                onCancel = onAddDismiss,
                onAdd = onAddConfirm,
            )
        }

        if (state.showDeleteDialog) {
            DeleteBbsDialog(
                onDismissRequest = onDeleteDismiss,
                onDelete = onDeleteConfirm,
                selectedCount = state.selected.size,
            )
        }
    }
}
