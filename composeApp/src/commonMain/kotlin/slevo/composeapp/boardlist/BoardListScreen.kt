package slevo.composeapp.boardlist

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.ui.bbslist.BbsListTopBarScreen
import com.websarva.wings.android.slevo.ui.common.mergeScaffoldPaddingValues
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import slevo.board.BoardListItem
import slevo.composeapp.generated.resources.Res
import slevo.composeapp.generated.resources.board_empty

/** 板一覧のタイトル、戻る操作、読み込み・空・エラー表示、2列の板一覧を配置する画面ラッパー。 */
@Composable
fun BoardListScreen(
    state: BoardListUiState,
    onBoardClick: (BoardListItem) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(),
    listState: LazyListState = rememberLazyListState(),
) {
    // --- Screen frame ---
    Scaffold(
        modifier = modifier,
        topBar = {
            BbsListTopBarScreen(
                title = state.title,
                onNavigationClick = {},
                onSearchClick = {},
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        val listPadding = mergeScaffoldPaddingValues(innerPadding, contentPadding)
        // --- Content state ---
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(listPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(Modifier.testTag("board-loading"))
                    }
                }

                state.errorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(listPadding)
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = state.errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                state.boards.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(listPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(Res.string.board_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("board-empty"),
                        )
                    }
                }

                else -> {
                    CategorisedBoardListScreen(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = listPadding,
                        boards = state.boards,
                        onBoardClick = onBoardClick,
                        listState = listState,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BoardListScreenPreview() {
    MaterialTheme(colorScheme = slevoLightColorScheme()) {
        BoardListScreen(
            state = BoardListUiState(
                title = "5ch.io > ニュース",
                boards = listOf(
                    BoardListItem(
                        key = "1",
                        name = "ニュース速報+",
                        url = "https://example.org/news/",
                    ),
                    BoardListItem(
                        key = "2",
                        name = "地域ニュース",
                        url = "https://example.org/local/",
                    ),
                ),
            ),
            onBoardClick = {},
            onBack = {},
        )
    }
}
