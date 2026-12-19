package slevo.composeapp.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.ui.icon.ArrowBackIosCentered
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import slevo.composeapp.generated.resources.Res
import slevo.composeapp.generated.resources.back
import slevo.composeapp.generated.resources.close_search
import slevo.composeapp.generated.resources.refresh
import slevo.composeapp.generated.resources.search
import slevo.composeapp.generated.resources.search_in_board

/** 共有画面枠のヘッダーに置く操作ボタン。アイコンとアクセシビリティ文言、実行処理をまとめる。 */
data class BbsScreenAction(
    val icon: ImageVector,
    val contentDescription: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
)

/**
 * 板画面とスレ画面で共通になる画面枠。
 *
 * ヘッダー、戻る、ツールバー操作、検索モードと検索バー、更新、スクロール領域をまとめる。
 * 画面固有の内容は `content` に置き、ヘッダーが不要なプラットフォームの外枠では `showTopBar` を false にする。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BbsScreenFrame(
    title: String,
    modifier: Modifier = Modifier,
    showTopBar: Boolean = true,
    onBack: (() -> Unit)? = null,
    onRefresh: (() -> Unit)? = null,
    isRefreshing: Boolean = false,
    isSearchActive: Boolean = false,
    searchQuery: String = "",
    searchPlaceholder: String = stringResource(Res.string.search_in_board),
    onSearchQueryChange: (String) -> Unit = {},
    onSearchClick: (() -> Unit)? = null,
    onCloseSearch: (() -> Unit)? = null,
    actions: List<BbsScreenAction> = emptyList(),
    contentPadding: PaddingValues = PaddingValues(),
    content: @Composable () -> Unit,
) {
    // --- Frame body ---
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

    if (!showTopBar) {
        renderBody(
            modifier
                .fillMaxSize()
                .padding(contentPadding),
        )
        return
    }

    // --- Screen layout ---
    Scaffold(
        modifier = modifier,
        topBar = {
            // --- Header and search mode ---
            TopAppBar(
                title = {
                    if (isSearchActive) {
                        TextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bbs-search-field"),
                            placeholder = { Text(searchPlaceholder) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                        )
                    } else {
                        Text(
                            text = title,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                },
                navigationIcon = {
                    if (isSearchActive) {
                        if (onCloseSearch != null) {
                            IconButton(onClick = onCloseSearch) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(Res.string.close_search),
                                )
                            }
                        }
                    } else if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = ArrowBackIosCentered,
                                contentDescription = stringResource(Res.string.back),
                            )
                        }
                    }
                },
                actions = {
                    if (!isSearchActive) {
                        actions.forEach { action ->
                            IconButton(
                                onClick = action.onClick,
                                enabled = action.enabled,
                            ) {
                                Icon(
                                    imageVector = action.icon,
                                    contentDescription = action.contentDescription,
                                )
                            }
                        }
                        if (onRefresh != null) {
                            IconButton(onClick = onRefresh) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = stringResource(Res.string.refresh),
                                )
                            }
                        }
                        if (onSearchClick != null) {
                            IconButton(onClick = onSearchClick) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = stringResource(Res.string.search),
                                )
                            }
                        }
                    }
                },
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
            actions = listOf(
                BbsScreenAction(
                    icon = Icons.Outlined.Refresh,
                    contentDescription = "並び替え",
                    onClick = {},
                ),
            ),
        ) {
            Box(Modifier.fillMaxSize().padding(16.dp)) {
                Text("画面内容")
            }
        }
    }
}
