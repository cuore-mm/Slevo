package slevo.composeapp

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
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

/** 選択済みの並び順とスクロール位置でスレッドを表示する。 */
@Composable
fun <T> ThreadRows(
    threads: List<T>,
    key: (T) -> String,
    state: LazyListState,
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(),
    content: @Composable (T) -> Unit,
) {
    LazyColumn(modifier, state = state, contentPadding = padding) {
        if (threads.isNotEmpty()) item { HorizontalDivider() }
        items(threads, key = key) { thread ->
            content(thread)
            HorizontalDivider()
        }
    }
}

/** スレタイとレス数を表示する。呼び出し元は既読・日時・勢いなどを追加できる。 */
@Composable
fun ThreadRow(
    title: AnnotatedString,
    resCount: Int,
    onSelect: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    visited: Boolean = false,
    enabled: Boolean = true,
    leading: @Composable RowScope.() -> Unit = {},
    beforeCount: @Composable RowScope.() -> Unit = {},
    afterCount: @Composable RowScope.() -> Unit = {},
) {
    Column(
        Modifier.fillMaxWidth().combinedClickable(
            enabled = enabled,
            onClick = onSelect,
            onLongClick = onLongPress,
        ).padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        val colors = MaterialTheme.colorScheme
        Text(title, color = if (visited) colors.primary else colors.onSurface)
        Spacer(Modifier.padding(4.dp))
        Row {
            leading()
            Spacer(Modifier.weight(1f))
            beforeCount()
            Text(
                resCount.toString().padStart(4),
                Modifier.alignByBaseline(),
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
            )
            afterCount()
        }
    }
}

@Preview
@Composable
private fun BoardGridPreview() {
    MaterialTheme { BoardGrid(listOf("ニュース", "雑談", "地域"), { it }, {}) }
}

@Preview
@Composable
private fun ThreadRowsPreview() {
    MaterialTheme {
        ThreadRows(listOf("テストスレッド"), { it }, rememberLazyListState()) {
            ThreadRow(AnnotatedString(it), 23, {})
        }
    }
}
