package com.websarva.wings.android.slevo.ui.common

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.websarva.wings.android.slevo.ui.icon.ArrowBackIosCentered
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import slevo.composeapp.generated.resources.Res
import slevo.composeapp.generated.resources.back
import slevo.composeapp.generated.resources.selected_count_label

/** 選択モードの件数と選択解除用の戻るボタンを表示するTopBar。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectedTopBarScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    selectedCount: Int
) {
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = ArrowBackIosCentered,
                    contentDescription = stringResource(Res.string.back)
                )
            }
        },
        title = {
            Text(
                text = "$selectedCount" + stringResource(Res.string.selected_count_label),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        },
        modifier = modifier
    )
}

// EditableBBSListTopBarScreenのプレビュー
@Preview(showBackground = true)
@Composable
fun SelectedTopBarScreenPreview() {
    SelectedTopBarScreen(
        onBack = { /* doSomething() */ },
        selectedCount = 3
    )
}
