package com.websarva.wings.android.slevo.ui.board.components

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.R
import com.websarva.wings.android.slevo.ui.icon.ArrowBackIosCentered
import com.websarva.wings.android.slevo.ui.theme.SlevoTheme
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * 板画面のスクロール方向に応じて App Bar 透明化およびルート下部ナビバー非表示の
 * 状態遷移を管理する。
 *
 * 下方向スクロールが [collapseThresholdPx] を超えると隠蔽状態へ遷移し、
 * 上方向スクロールが [expandThresholdPx] を超えるか先頭へ戻ると通常表示へ復帰する。
 */
@Stable
class BoardChromeScrollState(
    private val collapseThresholdPx: Float,
    private val expandThresholdPx: Float,
    initialCollapsed: Boolean = false,
) {
    /** App Bar 透明化およびルート下部ナビバー非表示が有効かどうか。 */
    var isCollapsed: Boolean by mutableStateOf(initialCollapsed)
        private set

    private var downwardAccumulatedPx: Float = 0f
    private var upwardAccumulatedPx: Float = 0f

    /**
     * ユーザー操作による縦スクロール量を反映し、表示状態を更新する。
     *
     * @param deltaY `NestedScrollConnection.onPreScroll` の `available.y`（下スクロールで負、上スクロールで正）。
     * @param isAtTop リストが先頭位置にある場合は `true`。
     */
    fun onScrollDelta(deltaY: Float, isAtTop: Boolean) {
        if (isAtTop) {
            // リスト先頭では常に通常表示を維持する。
            reset()
            return
        }
        when {
            deltaY < 0f -> {
                upwardAccumulatedPx = 0f
                downwardAccumulatedPx += -deltaY
                if (downwardAccumulatedPx >= collapseThresholdPx) {
                    isCollapsed = true
                    downwardAccumulatedPx = 0f
                }
            }

            deltaY > 0f -> {
                downwardAccumulatedPx = 0f
                upwardAccumulatedPx += deltaY
                if (upwardAccumulatedPx >= expandThresholdPx) {
                    isCollapsed = false
                    upwardAccumulatedPx = 0f
                }
            }
        }
    }

    /** 通常表示状態へ戻し、累積スクロール量を初期化する。 */
    fun reset() {
        isCollapsed = false
        downwardAccumulatedPx = 0f
        upwardAccumulatedPx = 0f
    }
}

/**
 * [BoardChromeScrollState] と本文スクロール連携用の [NestedScrollConnection] を保持する。
 */
data class BoardChromeScrollController(
    val state: BoardChromeScrollState,
    val nestedScrollConnection: NestedScrollConnection,
)

/**
 * 板画面のスクロール連動コントローラーを生成する。
 *
 * [enabled] が `false`（検索中など）の間は通常表示を維持する。
 */
@Composable
fun rememberBoardChromeScrollController(
    enabled: Boolean,
    isAtTop: () -> Boolean,
    collapseThreshold: Dp = 24.dp,
    expandThreshold: Dp = 12.dp,
): BoardChromeScrollController {
    val density = LocalDensity.current
    val collapseThresholdPx = with(density) { collapseThreshold.toPx().coerceAtLeast(1f) }
    val expandThresholdPx = with(density) { expandThreshold.toPx().coerceAtLeast(1f) }
    val updatedEnabled by rememberUpdatedState(enabled)
    val updatedIsAtTop by rememberUpdatedState(isAtTop)

    val state = remember(collapseThresholdPx, expandThresholdPx) {
        BoardChromeScrollState(
            collapseThresholdPx = collapseThresholdPx,
            expandThresholdPx = expandThresholdPx,
        )
    }

    LaunchedEffect(enabled) {
        if (!enabled) {
            state.reset()
        }
    }

    val connection = remember(state) {
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (!updatedEnabled || source != NestedScrollSource.UserInput) {
                    // Guard: ユーザー操作以外では表示状態を変えない。
                    return Offset.Zero
                }
                state.onScrollDelta(
                    deltaY = available.y,
                    isAtTop = updatedIsAtTop(),
                )
                return Offset.Zero
            }
        }
    }

    return remember(state, connection) {
        BoardChromeScrollController(
            state = state,
            nestedScrollConnection = connection,
        )
    }
}

/**
 * 板画面の通常時・スクロール透明化対応 TopAppBar を描画する。
 *
 * 通常時は左詰めタイトルと標準の [IconButton] を表示し、スクロール時は背景を透明化して
 * タイトルを隠し、左上を Wide・右上を Default の [FilledTonalIconButton] として残す。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BoardTopBar(
    title: String,
    isScrolled: Boolean,
    onMenuClick: () -> Unit,
    onSortClick: () -> Unit,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    loadProgress: Float = 0f,
) {
    // --- Colors ---
    val surfaceColor = MaterialTheme.colorScheme.surface
    val transparentSurfaceColor = surfaceColor.copy(alpha = 0f)
    val containerColor by animateColorAsState(
        // Color.Transparent(黒 alpha=0) だと補間途中でグレーが混ざるため、同色 alpha=0 へ補間する。
        targetValue = if (isScrolled) transparentSurfaceColor else surfaceColor,
        label = "BoardTopBarContainerColor",
    )

    // --- Layout ---
    Box(modifier = modifier.fillMaxWidth()) {
        AnimatedVisibility(
            visible = isScrolled,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            BoardStatusBarProtection()
        }
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = containerColor,
                scrolledContainerColor = transparentSurfaceColor,
            ),
            navigationIcon = {
                Crossfade(
                    targetState = isScrolled,
                    label = "BoardTopBarMenuIcon",
                ) { scrolled ->
                    if (scrolled) {
                        FilledTonalIconButton(
                            onClick = onMenuClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(
                                    IconButtonDefaults.smallContainerSize(
                                        IconButtonDefaults.IconButtonWidthOption.Wide,
                                    ),
                                ),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = stringResource(R.string.menu),
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onMenuClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(
                                    IconButtonDefaults.smallContainerSize(
                                        IconButtonDefaults.IconButtonWidthOption.Wide,
                                    ),
                                ),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = stringResource(R.string.menu),
                            )
                        }
                    }
                }
            },
            title = {
                AnimatedVisibility(
                    visible = !isScrolled,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            },
            actions = {
                Crossfade(
                    targetState = isScrolled,
                    label = "BoardTopBarActionIcons",
                ) { scrolled ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (scrolled) {
                            FilledTonalIconButton(onClick = onSortClick) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Sort,
                                    contentDescription = stringResource(R.string.sort),
                                )
                            }
                            FilledTonalIconButton(onClick = onInfoClick) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = stringResource(R.string.show_details),
                                )
                            }
                        } else {
                            IconButton(onClick = onSortClick) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Sort,
                                    contentDescription = stringResource(R.string.sort),
                                )
                            }
                            IconButton(onClick = onInfoClick) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = stringResource(R.string.show_details),
                                )
                            }
                        }
                    }
                }
            },
        )

        // --- Loading indicator ---
        if (isLoading) {
            val progressModifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(2.dp)
            if (loadProgress > 0f && loadProgress < 1f) {
                LinearProgressIndicator(
                    progress = { loadProgress.coerceIn(0f, 1f) },
                    modifier = progressModifier,
                )
            } else {
                LinearProgressIndicator(modifier = progressModifier)
            }
        }
    }
}

/**
 * 板画面の検索モード用 AppBar（M3E [AppBarWithSearch]）を描画する。
 *
 * 左上に戻るボタン、検索コンテナ末尾に未入力時の音声入力ボタン／入力時のクリアボタンを配置し、
 * フルスクリーン展開せずに背面のスレッド一覧をリアルタイムに絞り込む。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardSearchAppBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    onVoiceSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes placeholderResId: Int = R.string.search_in_board,
    autoFocus: Boolean = true,
) {
    // --- State and controllers ---
    val searchBarState = rememberSearchBarState()
    val textFieldState = rememberTextFieldState(initialText = query)
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val updatedOnQueryChange by rememberUpdatedState(onQueryChange)

    val closeSearch: () -> Unit = {
        keyboardController?.hide()
        focusManager.clearFocus()
        onCloseSearch()
    }

    BackHandler(onBack = closeSearch)

    // --- State synchronization ---
    LaunchedEffect(query) {
        if (textFieldState.text.toString() != query) {
            // 音声入力や外部リセット時のみ TextFieldState へ反映し、IME 変換中を維持する。
            textFieldState.setTextAndPlaceCursorAtEnd(query)
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .distinctUntilChanged()
            .collect { currentText ->
                updatedOnQueryChange(currentText)
            }
    }

    LaunchedEffect(autoFocus) {
        if (!autoFocus) {
            return@LaunchedEffect
        }
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    // --- Layout ---
    AppBarWithSearch(
        state = searchBarState,
        // AppBarWithSearch 内部は windowInsetsPadding の後に背景を描くため、外側で surface 色を塗る。
        modifier = modifier.background(MaterialTheme.colorScheme.surface),
        navigationIcon = {
            IconButton(onClick = closeSearch) {
                Icon(
                    imageVector = ArrowBackIosCentered,
                    contentDescription = stringResource(R.string.back),
                )
            }
        },
        inputField = {
            SearchBarDefaults.InputField(
                state = textFieldState,
                onSearch = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                },
                expanded = false,
                onExpandedChange = {},
                modifier = Modifier.focusRequester(focusRequester),
                placeholder = {
                    Text(text = stringResource(placeholderResId))
                },
                trailingIcon = {
                    AnimatedContent(
                        targetState = textFieldState.text.isNotEmpty(),
                        label = "BoardSearchTrailingIcon",
                    ) { hasQuery ->
                        if (hasQuery) {
                            IconButton(
                                onClick = {
                                    textFieldState.clearText()
                                    updatedOnQueryChange("")
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = stringResource(R.string.clear_search),
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    onVoiceSearchClick()
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = stringResource(R.string.voice_input),
                                )
                            }
                        }
                    }
                },
            )
        },
    )
}

/**
 * 板画面の右下フローティングツールバー（M3E [HorizontalFloatingToolbar]）を描画する。
 *
 * 更新・検索ボタンとスレッド作成 FAB を常時展開状態で表示する。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BoardFloatingToolbar(
    onRefreshClick: () -> Unit,
    onSearchClick: () -> Unit,
    onPostClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HorizontalFloatingToolbar(
        expanded = true,
        modifier = modifier,
        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(),
        floatingActionButton = {
            FloatingToolbarDefaults.StandardFloatingActionButton(
                onClick = onPostClick,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Create,
                    contentDescription = stringResource(R.string.create_thread),
                )
            }
        },
    ) {
        IconButton(onClick = onRefreshClick) {
            Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = stringResource(R.string.refresh),
            )
        }
        IconButton(onClick = onSearchClick) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = stringResource(R.string.search),
            )
        }
    }
}

/**
 * スクロールで AppBar が透明化した際、ステータスバー領域へ半透明グラデーションを敷く。
 *
 * ステータスバーの時刻・アイコンと背面のスレッド一覧が重なって読みにくくなるのを防ぐ。
 */
@Composable
private fun BoardStatusBarProtection(
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
) {
    val density = LocalDensity.current
    val protectionHeight = with(density) {
        (WindowInsets.statusBars.getTop(this) * STATUS_BAR_PROTECTION_HEIGHT_MULTIPLIER).toDp()
    }
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(protectionHeight)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        color.copy(alpha = 1f),
                        color.copy(alpha = 0.8f),
                        color.copy(alpha = 0f),
                    ),
                ),
            ),
    )
}

private const val STATUS_BAR_PROTECTION_HEIGHT_MULTIPLIER = 1.2f

@Preview(showBackground = true)
@Composable
fun BoardTopBarNormalPreview() {
    SlevoTheme {
        BoardTopBar(
            title = "スマートフォンアプリ",
            isScrolled = false,
            onMenuClick = {},
            onSortClick = {},
            onInfoClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
fun BoardTopBarScrolledPreview() {
    SlevoTheme {
        BoardTopBar(
            title = "スマートフォンアプリ",
            isScrolled = true,
            onMenuClick = {},
            onSortClick = {},
            onInfoClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
fun BoardSearchAppBarEmptyPreview() {
    SlevoTheme {
        BoardSearchAppBar(
            query = "",
            onQueryChange = {},
            onCloseSearch = {},
            onVoiceSearchClick = {},
            autoFocus = false,
        )
    }
}

@Preview(showBackground = true)
@Composable
fun BoardSearchAppBarTypingPreview() {
    SlevoTheme {
        BoardSearchAppBar(
            query = "Compose",
            onQueryChange = {},
            onCloseSearch = {},
            onVoiceSearchClick = {},
            autoFocus = false,
        )
    }
}

@Preview(showBackground = true)
@Composable
fun BoardFloatingToolbarPreview() {
    SlevoTheme {
        BoardFloatingToolbar(
            onRefreshClick = {},
            onSearchClick = {},
            onPostClick = {},
        )
    }
}