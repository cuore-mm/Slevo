package com.websarva.wings.android.slevo.ui.bbslist.board

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.data.model.BoardInfo
import com.websarva.wings.android.slevo.ui.common.addPaddingValues
import slevo.composeapp.BoardGrid

/** 共通の板一覧にAndroidのナビゲーション余白と選択処理を渡す。 */
@Composable
fun CategorisedBoardListScreen(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    boards: List<BoardInfo>,
    onBoardClick: (BoardInfo) -> Unit,
) {
    BoardGrid(
        boards = boards,
        name = BoardInfo::name,
        onSelect = onBoardClick,
        modifier = modifier.consumeWindowInsets(contentPadding),
        padding = addPaddingValues(PaddingValues(8.dp), contentPadding),
    )
}

@Preview(showBackground = true)
@Composable
private fun CategorisedBoardListPreview() {
    CategorisedBoardListScreen(
        boards = listOf(BoardInfo(name = "ニュース", url = "https://example.org/news/", boardId = 10)),
        onBoardClick = {},
    )
}
