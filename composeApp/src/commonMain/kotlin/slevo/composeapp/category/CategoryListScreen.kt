package slevo.composeapp.category

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Folder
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
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import slevo.category.CategoryListItem
import slevo.composeapp.generated.resources.Res
import slevo.composeapp.generated.resources.back
import slevo.composeapp.generated.resources.category_empty
import slevo.composeapp.generated.resources.retry
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme

/**
 * カテゴリ一覧の画面全体を描画する。
 *
 * ヘッダー、読み込み中、空、取得失敗と再試行、2列のカテゴリ一覧を含む。画面遷移は呼び出し元へ通知する。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryListScreen(
    state: CategoryListUiState,
    onEvent: (CategoryListEvent) -> Unit,
    onCategoryClick: (CategoryListItem) -> Unit,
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
                    CircularProgressIndicator(Modifier.testTag("category-loading"))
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
                    TextButton(onClick = { onEvent(CategoryListEvent.Retry) }) {
                        Text(stringResource(Res.string.retry))
                    }
                }
                state.categories.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(Res.string.category_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("category-empty"),
                    )
                }
                else -> CategoryGrid(
                    categories = state.categories,
                    onCategoryClick = onCategoryClick,
                    listState = listState,
                )
            }
        }
    }
}

/** カテゴリに属する板数を2列の一覧へ並べる。 */
@Composable
private fun CategoryGrid(
    categories: List<CategoryListItem>,
    onCategoryClick: (CategoryListItem) -> Unit,
    listState: LazyListState,
) {
    val rows = categories.chunked(2)
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("category-list"),
        state = listState,
        contentPadding = PaddingValues(8.dp),
    ) {
        items(rows, key = { row -> row.first().key }) { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                CategoryItemRow(
                    category = row.first(),
                    modifier = Modifier.weight(1f),
                    onClick = onCategoryClick,
                )
                VerticalDivider()
                CategoryItemRow(
                    category = row.getOrNull(1),
                    modifier = Modifier.weight(1f),
                    onClick = onCategoryClick,
                )
            }
            HorizontalDivider()
        }
    }
}

/** カテゴリ1件をフォルダーアイコン、名前、板数で表示する。末尾が単数の場合は空のセルを置く。 */
@Composable
private fun CategoryItemRow(
    category: CategoryListItem?,
    modifier: Modifier,
    onClick: (CategoryListItem) -> Unit,
) {
    Box(
        modifier = modifier.clickable(enabled = category != null) {
            category?.let(onClick)
        },
    ) {
        if (category != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(imageVector = Icons.Outlined.Folder, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "(${category.boardCount})",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Preview
@Composable
private fun CategoryListScreenPreview() {
    MaterialTheme(colorScheme = slevoLightColorScheme()) {
        CategoryListScreen(
            state = CategoryListUiState(
                title = "5ch.io",
                categories = listOf(CategoryListItem("1", "ニュース", 12), CategoryListItem("2", "雑談", 4)),
            ),
            onEvent = {},
            onCategoryClick = {},
        )
    }
}
