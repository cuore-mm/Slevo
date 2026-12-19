package slevo.composeapp.board

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import slevo.board.BoardListItem
import slevo.composeapp.generated.resources.Res
import slevo.composeapp.generated.resources.back
import slevo.composeapp.generated.resources.board_empty
import slevo.composeapp.generated.resources.retry

/**
 * 板一覧の画面全体を描画する。
 *
 * ヘッダー、読み込み中、空、取得失敗と再試行、2列の板一覧を含む。板の選択と戻る操作は呼び出し元へ通知する。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardListScreen(
    state: BoardListUiState,
    onEvent: (BoardListEvent) -> Unit,
    onBoardClick: (BoardListItem) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(),
    listState: LazyListState = rememberLazyListState(),
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.title,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
                        }
                    }
                },
            )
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
                    CircularProgressIndicator(Modifier.testTag("board-loading"))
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
                    TextButton(onClick = { onEvent(BoardListEvent.Retry) }) {
                        Text(stringResource(Res.string.retry))
                    }
                }
                state.boards.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(Res.string.board_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("board-empty"),
                    )
                }
                else -> BoardGrid(
                    boards = state.boards,
                    onBoardClick = onBoardClick,
                    listState = listState,
                )
            }
        }
    }
}

/** 板を掲載順に2列へ並べる。奇数件の末尾は右側を操作できないセルにする。 */
@Composable
private fun BoardGrid(
    boards: List<BoardListItem>,
    onBoardClick: (BoardListItem) -> Unit,
    listState: LazyListState,
) {
    val rows = boards.chunked(2)
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("board-list"),
        state = listState,
        contentPadding = PaddingValues(8.dp),
    ) {
        items(rows, key = { row -> row.first().key }) { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                BoardItemRow(
                    board = row.first(),
                    modifier = Modifier.weight(1f),
                    onClick = onBoardClick,
                )
                VerticalDivider()
                BoardItemRow(
                    board = row.getOrNull(1),
                    modifier = Modifier.weight(1f),
                    onClick = onBoardClick,
                )
            }
            HorizontalDivider()
        }
    }
}

/** 板1件を名前だけで表示し、選択時は呼び出し元へ板を渡す。 */
@Composable
private fun BoardItemRow(
    board: BoardListItem?,
    modifier: Modifier,
    onClick: (BoardListItem) -> Unit,
) {
    Box(
        modifier = modifier.clickable(enabled = board != null) {
            board?.let(onClick)
        },
    ) {
        if (board != null) {
            Text(
                text = board.name,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 16.dp),
            )
        }
    }
}

@Preview
@Composable
private fun BoardListScreenPreview() {
    MaterialTheme(colorScheme = slevoLightColorScheme()) {
        BoardListScreen(
            state = BoardListUiState(
                title = "5ch.io > ニュース",
                boards = listOf(
                    BoardListItem("https://example.org/news/", "ニュース速報+", "https://example.org/news/"),
                    BoardListItem("https://example.org/news2/", "地域ニュース", "https://example.org/news2/"),
                ),
            ),
            onEvent = {},
            onBoardClick = {},
        )
    }
}
