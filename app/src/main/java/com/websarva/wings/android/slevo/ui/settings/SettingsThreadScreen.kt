package com.websarva.wings.android.slevo.ui.settings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.websarva.wings.android.slevo.R
import com.websarva.wings.android.slevo.ui.common.SelectionMenuOption
import com.websarva.wings.android.slevo.ui.common.SlevoTopAppBar
import com.websarva.wings.android.slevo.ui.theme.SlevoTheme

/**
 * スレッド表示設定画面と [SettingsThreadViewModel] を接続する。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsThreadScreen(
    onNavigateUp: () -> Unit,
    viewModel: SettingsThreadViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    SettingsThreadScreenContent(
        uiState = uiState,
        onNavigateUp = onNavigateUp,
        onSelectSort = { viewModel.updateSort(it) },
        onToggleMinimapScrollbar = { viewModel.updateMinimapScrollbar(it) },
        onToggleReplyTargetPreview = { viewModel.updateReplyTargetPreview(it) },
        onToggleReplySourcePreview = { viewModel.updateReplySourcePreview(it) },
    )
}

/**
 * スレッド設定画面のカードUIと選択メニューを描画する。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsThreadScreenContent(
    uiState: SettingsThreadUiState,
    onNavigateUp: () -> Unit,
    onSelectSort: (Boolean) -> Unit,
    onToggleMinimapScrollbar: (Boolean) -> Unit,
    onToggleReplyTargetPreview: (Boolean) -> Unit,
    onToggleReplySourcePreview: (Boolean) -> Unit,
) {
    val sortOptions = listOf(
        SelectionMenuOption(false, stringResource(R.string.number_order)),
        SelectionMenuOption(true, stringResource(R.string.tree_order)),
    )

    Scaffold(
        topBar = {
            SlevoTopAppBar(
                title = stringResource(R.string.settings_thread),
                onNavigateUp = onNavigateUp,
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding),
            contentPadding = innerPadding,
        ) {
            item {
                SettingsCardWithListItems(
                    items = listOf(
                        listItemSpecOfSelectionMenu(
                            headlineText = stringResource(R.string.default_thread_sort_order),
                            supportingText = if (uiState.isTreeSort) {
                                stringResource(R.string.tree_order)
                            } else {
                                stringResource(R.string.number_order)
                            },
                            selectedValue = uiState.isTreeSort,
                            options = sortOptions,
                            onSelect = onSelectSort,
                        ),
                        listItemSpecOfBasic(
                            headlineText = stringResource(R.string.show_minimap_scrollbar),
                            supportingText = stringResource(R.string.show_minimap_scrollbar_description),
                            switchSpec = SwitchSpec(
                                checked = uiState.showMinimapScrollbar,
                                onCheckedChange = onToggleMinimapScrollbar,
                            ),
                            onClick = {
                                onToggleMinimapScrollbar(!uiState.showMinimapScrollbar)
                            }
                        ),
                        listItemSpecOfBasic(
                            headlineText = stringResource(R.string.show_reply_target_preview),
                            supportingText = stringResource(R.string.show_reply_target_preview_description),
                            switchSpec = SwitchSpec(
                                checked = uiState.showReplyTargetPreview,
                                onCheckedChange = onToggleReplyTargetPreview,
                            ),
                            onClick = { onToggleReplyTargetPreview(!uiState.showReplyTargetPreview) },
                        ),
                        listItemSpecOfBasic(
                            headlineText = stringResource(R.string.show_reply_source_preview),
                            supportingText = stringResource(R.string.show_reply_source_preview_description),
                            switchSpec = SwitchSpec(
                                checked = uiState.showReplySourcePreview,
                                onCheckedChange = onToggleReplySourcePreview,
                            ),
                            onClick = { onToggleReplySourcePreview(!uiState.showReplySourcePreview) },
                        ),
                    )
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsThreadScreenContentPreview() {
    SlevoTheme {
        SettingsThreadScreenContent(
            uiState = SettingsThreadUiState(),
            onNavigateUp = {},
            onSelectSort = {},
            onToggleMinimapScrollbar = {},
            onToggleReplyTargetPreview = {},
            onToggleReplySourcePreview = {},
        )
    }
}
