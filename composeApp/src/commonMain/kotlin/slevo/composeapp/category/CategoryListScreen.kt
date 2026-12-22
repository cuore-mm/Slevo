package slevo.composeapp.category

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
import com.websarva.wings.android.slevo.ui.bbslist.BbsListTopBarScreen
import com.websarva.wings.android.slevo.ui.common.mergeScaffoldPaddingValues
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import slevo.category.CategoryListItem
import slevo.composeapp.generated.resources.Res
import slevo.composeapp.generated.resources.category_empty

/** カテゴリ一覧のタイトル、戻る操作、読み込み・空・エラー表示、一覧本体を配置する画面ラッパー。 */
@Composable
fun CategoryListScreen(
    state: CategoryListUiState,
    onCategoryClick: (CategoryListItem) -> Unit,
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
                        CircularProgressIndicator(Modifier.testTag("category-loading"))
                    }
                }

                state.errorMessage == null && state.categories.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(listPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(Res.string.category_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("category-empty"),
                        )
                    }
                }

                else -> {
                    BoardCategoryListScreen(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = listPadding,
                        uiState = state,
                        onCategoryClick = onCategoryClick,
                        listState = listState,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CategoryListScreenPreview() {
    MaterialTheme(colorScheme = slevoLightColorScheme()) {
        CategoryListScreen(
            state = CategoryListUiState(
                title = "5ch.io",
                categories = listOf(
                    CategoryListItem("0:ニュース", "ニュース", 12),
                    CategoryListItem("1:雑談", "雑談", 4),
                ),
            ),
            onCategoryClick = {},
            onBack = {},
        )
    }
}
