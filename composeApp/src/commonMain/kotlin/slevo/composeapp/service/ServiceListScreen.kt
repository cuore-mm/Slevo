package slevo.composeapp.service

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import slevo.composeapp.generated.resources.Res
import slevo.composeapp.generated.resources.add_board
import slevo.composeapp.generated.resources.back
import slevo.composeapp.generated.resources.retry
import slevo.composeapp.generated.resources.selected_count_label
import slevo.composeapp.generated.resources.service_empty
import slevo.service.ServiceListItem

/** サービス一覧画面の表示状態。選択モードと選択中の項目はAndroidの既存管理操作でも使う。 */
data class ServiceListUiState(
    val title: String = "",
    val services: List<ServiceListItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val selectionMode: Boolean = false,
    val selectedKeys: Set<String> = emptySet(),
)

/**
 * サービス一覧の画面全体を描画する。
 *
 * ヘッダー、読み込み中、空、取得失敗と再試行、サービス一覧と選択表示を含む。
 * 追加・削除・選択はハンドラを渡したプラットフォームだけで表示する。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServiceListScreen(
    state: ServiceListUiState,
    onServiceClick: (ServiceListItem) -> Unit,
    modifier: Modifier = Modifier,
    onServiceLongClick: ((ServiceListItem) -> Unit)? = null,
    onSelectionToggle: ((ServiceListItem) -> Unit)? = null,
    onExitSelection: (() -> Unit)? = null,
    onAddClick: (() -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(),
    listState: LazyListState = rememberLazyListState(),
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            if (state.selectionMode) {
                TopAppBar(
                    title = {
                        Text(
                            text = "${state.selectedKeys.size}" + stringResource(Res.string.selected_count_label),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    },
                    navigationIcon = {
                        if (onExitSelection != null) {
                            IconButton(onClick = onExitSelection) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
                            }
                        }
                    },
                )
            } else {
                CenterAlignedTopAppBar(
                    title = {
                        if (state.title.isNotEmpty()) {
                            Text(
                                text = state.title,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    },
                    actions = {
                        if (onAddClick != null) {
                            IconButton(onClick = onAddClick) {
                                Icon(Icons.Default.Add, contentDescription = stringResource(Res.string.add_board))
                            }
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        val pagePadding = object : PaddingValues {
            override fun calculateTopPadding() = innerPadding.calculateTopPadding()

            override fun calculateLeftPadding(layoutDirection: androidx.compose.ui.unit.LayoutDirection) =
                innerPadding.calculateLeftPadding(layoutDirection)

            override fun calculateRightPadding(layoutDirection: androidx.compose.ui.unit.LayoutDirection) =
                innerPadding.calculateRightPadding(layoutDirection)

            override fun calculateBottomPadding() = maxOf(
                innerPadding.calculateBottomPadding().value,
                contentPadding.calculateBottomPadding().value,
            ).dp
        }
        Box(Modifier.fillMaxSize().padding(pagePadding)) {
            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.testTag("service-loading"))
                }
                state.errorMessage != null -> Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = state.errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (onRetry != null) {
                        TextButton(onClick = onRetry) {
                            Text(stringResource(Res.string.retry))
                        }
                    }
                }
                state.services.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(Res.string.service_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("service-empty"),
                    )
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("service-list"),
                    state = listState,
                ) {
                    itemsIndexed(state.services, key = { _, service -> service.key }) { index, service ->
                        ServiceRow(
                            service = service,
                            selected = service.key in state.selectedKeys,
                            selectionMode = state.selectionMode,
                            onClick = onServiceClick,
                            onLongClick = onServiceLongClick,
                            onSelectionToggle = onSelectionToggle,
                        )
                        if (index < state.services.lastIndex) HorizontalDivider()
                    }
                }
            }
        }
    }
}

/** サービス1件を一覧の行として表示し、通常時と選択モードの操作を呼び出し元へ渡す。 */
@Composable
private fun ServiceRow(
    service: ServiceListItem,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: (ServiceListItem) -> Unit,
    onLongClick: ((ServiceListItem) -> Unit)?,
    onSelectionToggle: ((ServiceListItem) -> Unit)?,
) {
    val startEnabled = !selectionMode || onSelectionToggle != null
    ListItem(
        modifier = Modifier.combinedClickable(
            enabled = startEnabled,
            onClick = {
                if (selectionMode) onSelectionToggle?.invoke(service) else onClick(service)
            },
            onLongClick = if (!selectionMode) {
                onLongClick?.let { handler -> { handler(service) } }
            } else {
                null
            },
        ),
        leadingContent = {
            Icon(imageVector = Icons.Outlined.Folder, contentDescription = null)
        },
        headlineContent = {
            Text(
                text = service.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        trailingContent = {
            Text(
                text = "(${service.boardCount})",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        colors = ListItemDefaults.colors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    )
}

@Preview
@Composable
private fun ServiceListScreenPreview() {
    MaterialTheme(colorScheme = slevoLightColorScheme()) {
        ServiceListScreen(
            state = ServiceListUiState(
                title = "板一覧",
                services = listOf(ServiceListItem("1", "5ch.io", 1072)),
            ),
            onServiceClick = {},
            onAddClick = {},
        )
    }
}
