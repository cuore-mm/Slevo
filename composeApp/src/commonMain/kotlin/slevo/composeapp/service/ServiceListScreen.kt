package slevo.composeapp.service

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import slevo.composeapp.generated.resources.Res
import slevo.composeapp.generated.resources.add
import slevo.composeapp.generated.resources.cancel
import slevo.composeapp.generated.resources.delete
import slevo.composeapp.generated.resources.dialog_confirm_delete_bbs
import slevo.composeapp.generated.resources.message_no_registered_bbs
import slevo.composeapp.generated.resources.prompt_enter_bbs_menu_or_board_url
import slevo.composeapp.generated.resources.url
import slevo.service.ServiceListItem
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** 登録済みサービスを表示する LazyColumn と読み込み・空状態を構成する。 */
@Composable
fun ServiceListScreen(
    uiState: ServiceListUiState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    listState: LazyListState = rememberLazyListState(),
    onClick: (ServiceListItem) -> Unit,
    onLongClick: (ServiceListItem) -> Unit,
) {
    // --- Spinner visibility ---
    // スピナーをいつ表示／非表示にするかを管理する状態
    val spinnerState by produceState<SpinnerState>(
        initialValue = SpinnerState.Idle,
        uiState.isLoading
    ) {
        if (uiState.isLoading) {
            // 読み込み開始 → 300ms 後に表示
            delay(300.milliseconds)
            value = SpinnerState.Showing(startedAt = TimeSource.Monotonic.markNow())
        } else {
            // 読み込み完了 → 最低表示時間を確保してから非表示
            when (val prev = value) {
                is SpinnerState.Showing -> {
                    val elapsed = prev.startedAt.elapsedNow()
                    if (elapsed < 300.milliseconds) delay(300.milliseconds - elapsed)
                }

                else -> { /* Idle ならそのまま */
                }
            }
            value = SpinnerState.Idle
        }
    }

    // --- List content ---
    Box(
        modifier = modifier
            .fillMaxSize()
    ) {
        if (spinnerState is SpinnerState.Showing) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .testTag("service-loading")
            )
        } else if (!uiState.isLoading && uiState.services.isEmpty()) {
            // 空ならセンターにメッセージを表示
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(Res.string.message_no_registered_bbs),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("service-empty"),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .consumeWindowInsets(contentPadding),
                contentPadding = contentPadding,
                state = listState,
            ) {
                itemsIndexed(
                    items = uiState.services,
                    key = { _, service -> service.key }
                ) { index, service ->
                    val isSelected = service.key in uiState.selected

                    ServiceCard(
                        service = service,
                        selected = isSelected,
                        selectMode = uiState.selectMode,
                        onClick = { onClick(service) },
                        onLongClick = { onLongClick(service) },
                    )

                    // 最後のアイテムじゃなければ Divider を入れる
                    if (index < uiState.services.lastIndex) {
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

/** スピナーの表示状態と、表示を開始した時刻を保持する。 */
private sealed class SpinnerState {
    /** スピナーを表示していない状態。 */
    object Idle : SpinnerState()

    /** スピナー表示中で、最低表示時間の計測に使う開始時刻を持つ状態。 */
    data class Showing(val startedAt: TimeMark) : SpinnerState()
}

/** サービス1件をカードとして表示し、通常タップ・長押し・選択モードの操作を通知する。 */
@Composable
fun ServiceCard(
    service: ServiceListItem,
    selected: Boolean,
    selectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ListItem(
        modifier = modifier
            .combinedClickable(
                onClick = {
                    if (!selectMode) {
                        onClick()
                    } else {
                        onLongClick()
                    }
                },
                onLongClick = { if (!selectMode) onLongClick() }
            ),
        leadingContent = {
            Icon(
                imageVector = Icons.Outlined.Folder,
                contentDescription = null,
            )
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
                style = MaterialTheme.typography.bodyMedium
            )
        },
        colors = ListItemDefaults.colors(
            containerColor = if (selected) {
                // 選択中の背景
                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            } else {
                // 通常時の背景
                MaterialTheme.colorScheme.surface
            },
        )
    )
}

/** BBSMenuのURLを入力してサービスを追加するダイアログを表示する。 */
@Composable
fun AddBbsDialog(
    enteredUrl: String,
    onUrlChange: (String) -> Unit,
    onDismissRequest: () -> Unit,
    onCancel: () -> Unit,
    onAdd: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = stringResource(Res.string.prompt_enter_bbs_menu_or_board_url),
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column {
                TextField(
                    value = enteredUrl,
                    onValueChange = onUrlChange,
                    singleLine = true,
                    label = { Text(stringResource(Res.string.url)) },
                    placeholder = { Text("https://…") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onAdd,
                enabled = enteredUrl.isNotBlank()
            ) {
                Text(text = stringResource(Res.string.add))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancel
            ) {
                Text(text = stringResource(Res.string.cancel))
            }
        }
    )
}

/** 選択中のサービスを削除するか確認するダイアログを表示する。 */
@Composable
fun DeleteBbsDialog(
    onDismissRequest: () -> Unit,
    onDelete: () -> Unit,
    selectedCount: Int
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        text = {
            Text(text = "$selectedCount" + stringResource(Res.string.dialog_confirm_delete_bbs))
        },
        confirmButton = {
            TextButton(
                onClick = onDelete
            ) {
                Text(text = stringResource(Res.string.delete))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismissRequest
            ) {
                Text(text = stringResource(Res.string.cancel))
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
fun ServiceCardPreview() {
    MaterialTheme(colorScheme = slevoLightColorScheme()) {
        ServiceCard(
            service = ServiceListItem(
                key = "1",
                name = "5ch.net",
                boardCount = 100,
            ),
            onClick = {},
            onLongClick = {},
            selected = false,
            selectMode = false,
        )
    }
}

@Preview(showBackground = true)
@Composable
fun AddBBSDialogPreview() {
    MaterialTheme(colorScheme = slevoLightColorScheme()) {
        AddBbsDialog(
            onDismissRequest = {},
            enteredUrl = "",
            onUrlChange = {},
            onCancel = {},
            onAdd = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun DeleteBBSDialogPreview() {
    MaterialTheme(colorScheme = slevoLightColorScheme()) {
        DeleteBbsDialog(
            onDismissRequest = {},
            onDelete = {},
            selectedCount = 1
        )
    }
}
