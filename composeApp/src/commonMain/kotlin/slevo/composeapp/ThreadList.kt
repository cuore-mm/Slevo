package slevo.composeapp

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.ui.tooling.preview.Preview

/** 表示用に整形した作成日時と勢い。特殊なスレッドには付けない。 */
data class ThreadRowMetadata(val date: String, val momentum: String, val intensity: Float = 0f)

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

/** 両OSでスレタイ、日時、勢い、レス数を同じ配置に描画する。 */
@Composable
fun ThreadRow(
    title: AnnotatedString,
    resCount: Int,
    onSelect: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    visited: Boolean = false,
    enabled: Boolean = true,
    metadata: ThreadRowMetadata? = null,
    leading: @Composable RowScope.() -> Unit = {},
    afterCount: @Composable RowScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val label = MaterialTheme.typography.labelMedium
    Column(
        Modifier.fillMaxWidth().combinedClickable(
            enabled = enabled,
            onClick = onSelect,
            onLongClick = onLongPress,
        ).padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Text(title, color = if (visited) colors.primary else colors.onSurface)
        Spacer(Modifier.padding(4.dp))
        Row {
            leading()
            if (metadata != null) Text(metadata.date, Modifier.alignByBaseline(), style = label)
            Spacer(Modifier.weight(1f))
            if (metadata != null) {
                Text(
                    metadata.momentum,
                    Modifier.alignByBaseline(),
                    style = label,
                    color = lerp(colors.onSurface, colors.error, metadata.intensity.coerceIn(0f, 3f) / 3f),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                resCount.toString().padStart(4),
                Modifier.alignByBaseline(),
                style = label,
                fontFamily = FontFamily.Monospace,
            )
            afterCount()
        }
    }
}

@Preview
@Composable
private fun ThreadRowsPreview() {
    MaterialTheme {
        ThreadRows(listOf("テストスレッド"), { it }, rememberLazyListState()) {
            ThreadRow(AnnotatedString(it), 23, {}, metadata = ThreadRowMetadata("12/18 10:00", "23.0"))
        }
    }
}
