package com.websarva.wings.android.slevo.ui.bbslist.service

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import com.websarva.wings.android.slevo.R

/** BBSMenuのURLを入力してサービスを追加するダイアログ。 */
@Composable
fun AddBbsDialog(
    enteredUrl: String,
    onUrlChange: (String) -> Unit,
    onDismissRequest: () -> Unit,
    onCancel: () -> Unit,
    onAdd: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = stringResource(R.string.prompt_enter_bbs_menu_or_board_url),
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Column {
                TextField(
                    value = enteredUrl,
                    onValueChange = onUrlChange,
                    singleLine = true,
                    label = { Text(stringResource(R.string.url)) },
                    placeholder = { Text("https://…") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onAdd,
                enabled = enteredUrl.isNotBlank(),
            ) {
                Text(text = stringResource(R.string.add))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text(text = stringResource(R.string.cancel))
            }
        },
    )
}

/** 選択したサービスを削除する確認ダイアログ。 */
@Composable
fun DeleteBbsDialog(
    onDismissRequest: () -> Unit,
    onDelete: () -> Unit,
    selectedCount: Int,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        text = {
            Text(text = "$selectedCount" + stringResource(R.string.dialog_confirm_delete_bbs))
        },
        confirmButton = {
            TextButton(onClick = onDelete) {
                Text(text = stringResource(R.string.delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(R.string.cancel))
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun AddBbsDialogPreview() {
    AddBbsDialog(
        onDismissRequest = {},
        enteredUrl = "",
        onUrlChange = {},
        onCancel = {},
        onAdd = {},
    )
}

@Preview(showBackground = true)
@Composable
private fun DeleteBbsDialogPreview() {
    DeleteBbsDialog(
        onDismissRequest = {},
        onDelete = {},
        selectedCount = 2,
    )
}
