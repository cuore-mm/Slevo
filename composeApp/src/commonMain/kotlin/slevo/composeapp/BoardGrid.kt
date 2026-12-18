package slevo.composeapp

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import slevo.composeapp.generated.resources.Res
import slevo.composeapp.generated.resources.board_list
import slevo.composeapp.generated.resources.board_search
import slevo.composeapp.generated.resources.no_boards

/** 共通の板一覧で表示する文言。端末のロケールから読み込む。 */
data class BoardListLabels(val title: String, val search: String, val empty: String)

/** 板一覧の見出し、検索欄、検索結果なしの文言を取得する。 */
@Composable
fun boardListLabels() = BoardListLabels(
    title = stringResource(Res.string.board_list),
    search = stringResource(Res.string.board_search),
    empty = stringResource(Res.string.no_boards),
)

/** 板を順番に2つずつ並べる。奇数件なら右下のセルは操作できない。 */
@Composable
fun <T> BoardGrid(
    boards: List<T>,
    name: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    padding: PaddingValues = PaddingValues(8.dp),
    enabled: Boolean = true,
) {
    val rows = remember(boards) { boards.chunked(2) }
    LazyColumn(modifier, state = state, contentPadding = padding) {
        itemsIndexed(rows) { index, row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                BoardCell(name(row[0]), enabled, { onSelect(row[0]) }, Modifier.weight(1f))
                VerticalDivider()
                val right = row.getOrNull(1)
                BoardCell(right?.let(name), enabled, { right?.let(onSelect) }, Modifier.weight(1f))
            }
            if (index != rows.lastIndex) HorizontalDivider()
        }
    }
}

/** 板名がない場合は空のセルを表示する。 */
@Composable
private fun BoardCell(name: String?, enabled: Boolean, onSelect: () -> Unit, modifier: Modifier) {
    Box(modifier.clickable(enabled = enabled && name != null, onClick = onSelect)) {
        if (name != null) {
            Text(
                name,
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Preview
@Composable
private fun BoardGridPreview() {
    MaterialTheme { BoardGrid(listOf("ニュース", "雑談", "地域"), { it }, {}) }
}
