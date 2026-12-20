package slevo.composeapp.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import slevo.composeapp.generated.resources.Res
import slevo.composeapp.generated.resources.search
import slevo.composeapp.generated.resources.search_in_board

/**
 * 板画面とスレ画面で共通になる画面枠。
 *
 * 画面本体と共有ボトムバーをまとめ、検索バー、更新、スクロール領域を扱う。
 * Androidのタブ画面のように外側のホストがボトムバーを所有する場合は `showBottomBar` を false にする。
 */
@Composable
fun BbsScreenFrame(
    title: String,
    modifier: Modifier = Modifier,
    showBottomBar: Boolean = true,
    onBack: (() -> Unit)? = null,
    onRefresh: (() -> Unit)? = null,
    isRefreshing: Boolean = false,
    titleTextAlign: TextAlign = TextAlign.Start,
    isSearchActive: Boolean = false,
    searchQuery: String = "",
    searchPlaceholder: String = stringResource(Res.string.search_in_board),
    onSearchQueryChange: (String) -> Unit = {},
    onSearchClick: (() -> Unit)? = null,
    onCloseSearch: (() -> Unit)? = null,
    searchTrailingContent: (@Composable () -> Unit)? = null,
    actions: List<BbsScreenAction> = emptyList(),
    contentPadding: PaddingValues = PaddingValues(),
    content: @Composable () -> Unit,
) {
    // --- Screen body ---
    val renderBody: @Composable (Modifier) -> Unit = { bodyModifier ->
        if (onRefresh != null) {
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = bodyModifier,
            ) {
                content()
            }
        } else {
            Box(bodyModifier) {
                content()
            }
        }
    }

    if (!showBottomBar) {
        renderBody(
            modifier
                .fillMaxSize()
                .padding(contentPadding),
        )
        return
    }

    // --- Bottom bar and body ---
    val bottomBarActions = buildList {
        addAll(actions)
        if (onSearchClick != null) {
            add(
                BbsScreenAction(
                    icon = Icons.Outlined.Search,
                    contentDescription = stringResource(Res.string.search),
                    onClick = onSearchClick,
                ),
            )
        }
    }
    Scaffold(
        modifier = modifier,
        bottomBar = {
            BbsBottomBar(
                actions = bottomBarActions,
                title = title,
                onBack = onBack,
                titleContent = { titleModifier ->
                    BbsBottomBarTitleCard(
                        title = title,
                        modifier = titleModifier,
                        onBack = onBack,
                        onRefreshClick = onRefresh,
                        isLoading = isRefreshing,
                        titleTextAlign = titleTextAlign,
                    )
                },
                isSearchActive = isSearchActive,
                searchQuery = searchQuery,
                searchPlaceholder = searchPlaceholder,
                onSearchQueryChange = onSearchQueryChange,
                onCloseSearch = onCloseSearch ?: {},
                searchTrailingContent = searchTrailingContent,
            )
        },
    ) { innerPadding ->
        renderBody(
            Modifier
                .fillMaxSize()
                .padding(combineScreenPadding(innerPadding, contentPadding)),
        )
    }
}

/** Scaffoldの余白と外側の画面余白を、上・左右・下の占有量として合成する。 */
private fun combineScreenPadding(
    innerPadding: PaddingValues,
    contentPadding: PaddingValues,
): PaddingValues {
    return object : PaddingValues {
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
}

@Preview
@Composable
private fun BbsScreenFramePreview() {
    MaterialTheme(colorScheme = slevoLightColorScheme()) {
        BbsScreenFrame(
            title = "ニュース速報+",
            onBack = {},
            onRefresh = {},
            onSearchClick = {},
        ) {
            Box(Modifier.fillMaxSize().padding(16.dp)) {
                Text("画面内容")
            }
        }
    }
}
