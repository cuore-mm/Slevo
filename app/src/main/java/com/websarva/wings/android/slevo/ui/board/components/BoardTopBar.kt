package com.websarva.wings.android.slevo.ui.board.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.ExpandedFullScreenContainedSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberContainedSearchBarState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.websarva.wings.android.slevo.R
import com.websarva.wings.android.slevo.ui.common.SlevoLoadingProgressBar
import com.websarva.wings.android.slevo.ui.icon.ArrowBackIosCentered
import com.websarva.wings.android.slevo.ui.theme.SlevoTheme
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * 板画面のスクロール方向に応じてルート下部ナビバー非表示の状態遷移を管理する。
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
    /** ルート下部ナビバー非表示が有効かどうか。 */
    var isCollapsed: Boolean by mutableStateOf(initialCollapsed)
        private set

    private var downwardAccumulatedPx: Float = 0f
    private var upwardAccumulatedPx: Float = 0f

    /**
     * ユーザー操作による縦スクロール量を反映し、表示状態を更新する。
     *
     * @param deltaY `NestedScrollConnection.onPreScroll` の `available.y`（下スクロールで負、
     * 上スクロールで正）。
     * @param isAtTop リスト先頭に達している場合は `true`。
     */
    fun onScrollDelta(deltaY: Float, isAtTop: Boolean) {
        if (isAtTop) {
            reset()
            return
        }
        when {
            deltaY < 0f -> {
                // 下方向スクロールでは上方向蓄積をクリアし、一定量超えで隠蔽状態へ遷移する。
                upwardAccumulatedPx = 0f
                downwardAccumulatedPx += -deltaY
                if (downwardAccumulatedPx >= collapseThresholdPx) {
                    isCollapsed = true
                }
            }

            deltaY > 0f -> {
                // わずかな上方向スクロールで下部ナビバーを復帰させる。
                downwardAccumulatedPx = 0f
                upwardAccumulatedPx += deltaY
                if (upwardAccumulatedPx >= expandThresholdPx) {
                    isCollapsed = false
                }
            }
        }
    }

    /** 蓄積量を含めて通常表示状態へ戻す。 */
    fun reset() {
        isCollapsed = false
        downwardAccumulatedPx = 0f
        upwardAccumulatedPx = 0f
    }
}

/**
 * スレッド一覧が先頭位置にあるかを判定する。
 *
 * `index = 0` は高さ `0.dp` の先頭固定アンカーのため、`index = 0` または
 * 先頭スレッド（`index = 1`）かつオフセット `0` のときを先頭とみなす。
 */
internal fun isBoardListAtTop(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
): Boolean {
    return firstVisibleItemIndex == 0 ||
        (firstVisibleItemIndex == 1 && firstVisibleItemScrollOffset == 0)
}

/**
 * スレッド一覧のスクロール位置から板トップバーを 1 段合体状態にすべきかを判定する。
 *
 * `index = 0`（先頭アンカー）または先頭スレッド（`index = 1`）かつオフセットが [thresholdPx]
 * 未満のときのみ 2 段展開し、それ以外は 1 段合体とする。
 */
internal fun shouldCollapseBoardTopBar(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
    thresholdPx: Int,
): Boolean {
    return firstVisibleItemIndex > 1 ||
        (firstVisibleItemIndex == 1 && firstVisibleItemScrollOffset >= thresholdPx)
}

/** 板トップバーを 2 段展開から 1 段合体へ切り替える先頭からのスクロール距離。 */
val BOARD_TOP_BAR_COLLAPSE_SCROLL_THRESHOLD: Dp = 24.dp

/**
 * [BoardChromeScrollState] と `NestedScrollConnection` を束ねるコントローラ。
 */
@Stable
class BoardChromeScrollController(
    val state: BoardChromeScrollState,
    val nestedScrollConnection: NestedScrollConnection,
)

/**
 * 板画面のスクロール連動 UI 状態と `NestedScrollConnection` を生成して保持する。
 *
 * `enabled` が `false`（検索展開中など）のときはスクロール入力を無視し、現在の表示状態を維持する。
 */
@Composable
fun rememberBoardChromeScrollController(
    enabled: Boolean,
    isAtTop: () -> Boolean,
    collapseThreshold: Dp = 24.dp,
    expandThreshold: Dp = 12.dp,
): BoardChromeScrollController {
    val density = LocalDensity.current
    val collapseThresholdPx = with(density) { collapseThreshold.toPx() }
    val expandThresholdPx = with(density) { expandThreshold.toPx() }
    val state = remember(collapseThresholdPx, expandThresholdPx) {
        BoardChromeScrollState(
            collapseThresholdPx = collapseThresholdPx,
            expandThresholdPx = expandThresholdPx,
        )
    }
    val currentEnabled by rememberUpdatedState(enabled)
    val currentIsAtTop by rememberUpdatedState(isAtTop)

    val connection = remember(state) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!currentEnabled) return Offset.Zero
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                state.onScrollDelta(
                    deltaY = available.y,
                    isAtTop = currentIsAtTop(),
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

private val BOARD_LOADING_INDICATOR_VERTICAL_MARGIN = 2.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val BOARD_LOADING_INDICATOR_SLOT_HEIGHT =
    WavyProgressIndicatorDefaults.LinearContainerHeight + BOARD_LOADING_INDICATOR_VERTICAL_MARGIN * 2

/**
 * 通常時（2段構成）の板トップバーが占める高さ（ステータスバー除く）。
 *
 * スクロール時のリスト先頭ジャンプを防ぐため、リストの `contentPadding.top` 基準として共有する。
 */
@OptIn(ExperimentalMaterial3Api::class)
val BOARD_TOP_BAR_EXPANDED_HEIGHT: Dp =
    TopAppBarDefaults.TopAppBarExpandedHeight +
        SearchBarDefaults.InputFieldHeight +
        BOARD_LOADING_INDICATOR_SLOT_HEIGHT

/**
 * 板画面のトップバーを描画する。
 *
 * 通常時は 1 段目にメニュー・板名・詳細、2 段目に横幅いっぱいの検索バー（「検索」）を表示し、
 * スクロール時は背景を透明化して板名を隠し、空いた 1 段目中央へ検索バー（「(板名)を検索」）を
 * スライド合体させて左右ボタンを [FilledTonalIconButton] へ切り替える。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardTopBar(
    title: String,
    searchBarState: SearchBarState,
    isScrolled: Boolean,
    onMenuClick: () -> Unit,
    onSearchBarClick: () -> Unit,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    loadProgress: Float = 0f,
) {
    // --- Animation state ---
    val collapseProgress by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "BoardTopBarCollapseProgress",
    )
    val clampedProgress = collapseProgress.coerceIn(0f, 1f)
    // 同じ surface 色の alpha だけを下げることで、補間途中のグレー化を防ぐ。
    val containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 1f - clampedProgress)
    val titleAlpha = (1f - clampedProgress * 2f).coerceIn(0f, 1f)
    val searchColors = SearchBarDefaults.containedColors(state = searchBarState)
    val isSearchBarVisible =
        searchBarState.currentValue == SearchBarValue.Collapsed ||
            searchBarState.targetValue == SearchBarValue.Expanded

    val collapsedPlaceholder = if (title.isNotBlank()) {
        stringResource(R.string.search_in_board_with_name, title)
    } else {
        stringResource(R.string.search_in_board)
    }
    val expandedPlaceholder = stringResource(R.string.search)
    val currentPlaceholder = if (isScrolled) collapsedPlaceholder else expandedPlaceholder

    val density = LocalDensity.current
    val statusBarTopPx = WindowInsets.statusBars.getTop(density)

    // --- Layout ---
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(containerColor),
        ) {
            if (clampedProgress > 0f) {
                BoardStatusBarProtection(
                    modifier = Modifier.graphicsLayer { alpha = clampedProgress },
                )
            }

            Layout(
                modifier = Modifier.fillMaxWidth(),
                content = {
                    Box(modifier = Modifier.layoutId(BoardTopBarSlot.MenuButton)) {
                        BoardTopBarMenuButton(
                            isScrolled = isScrolled,
                            onClick = onMenuClick,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .layoutId(BoardTopBarSlot.Title)
                            .graphicsLayer { alpha = titleAlpha },
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (titleAlpha > 0f) {
                            Text(
                                text = title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Box(modifier = Modifier.layoutId(BoardTopBarSlot.InfoButton)) {
                        BoardTopBarInfoButton(
                            isScrolled = isScrolled,
                            onClick = onInfoClick,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .layoutId(BoardTopBarSlot.SearchBar)
                            .alpha(if (isSearchBarVisible) 1f else 0f),
                    ) {
                        SearchBar(
                            state = searchBarState,
                            modifier = Modifier.fillMaxWidth(),
                            colors = searchColors,
                            inputField = {
                                BoardCollapsedSearchBarContent(
                                    placeholder = currentPlaceholder,
                                    colors = searchColors,
                                    onClick = onSearchBarClick,
                                )
                            },
                        )
                    }
                },
            ) { measurables, constraints ->
                val totalWidth = constraints.maxWidth
                val row1HeightPx = TopAppBarDefaults.TopAppBarExpandedHeight.roundToPx()
                val searchBarHeightPx = SearchBarDefaults.InputFieldHeight.roundToPx()
                val expandedHorizontalPaddingPx = BOARD_SEARCH_BAR_EXPANDED_HORIZONTAL_PADDING.roundToPx()
                val barHorizontalInsetPx = BOARD_TOP_BAR_HORIZONTAL_INSET.roundToPx()
                val collapsedSearchGapPx = BOARD_SEARCH_BAR_COLLAPSED_GAP.roundToPx()
                val titleHorizontalGapPx = BOARD_TITLE_HORIZONTAL_GAP.roundToPx()

                val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
                val menuPlaceable = measurables
                    .first { it.layoutId == BoardTopBarSlot.MenuButton }
                    .measure(looseConstraints)
                val infoPlaceable = measurables
                    .first { it.layoutId == BoardTopBarSlot.InfoButton }
                    .measure(looseConstraints)

                val titleStartX = barHorizontalInsetPx + menuPlaceable.width + titleHorizontalGapPx
                val titleEndX = totalWidth - barHorizontalInsetPx - infoPlaceable.width - titleHorizontalGapPx
                val titleMaxWidth = (titleEndX - titleStartX).coerceAtLeast(0)
                val titlePlaceable = measurables
                    .first { it.layoutId == BoardTopBarSlot.Title }
                    .measure(
                        Constraints(
                            minWidth = 0,
                            maxWidth = titleMaxWidth,
                            minHeight = 0,
                            maxHeight = row1HeightPx,
                        ),
                    )

                // 2段時は全幅（左右 16dp）、1段合体時は左右ボタンの間のスペースへ補間する。
                val expandedSearchX = expandedHorizontalPaddingPx
                val expandedSearchWidth = (totalWidth - expandedHorizontalPaddingPx * 2).coerceAtLeast(0)
                val collapsedSearchX = barHorizontalInsetPx + menuPlaceable.width + collapsedSearchGapPx
                val collapsedSearchEndX = totalWidth - barHorizontalInsetPx - infoPlaceable.width - collapsedSearchGapPx
                val collapsedSearchWidth = (collapsedSearchEndX - collapsedSearchX).coerceAtLeast(0)

                val currentSearchWidth = lerp(
                    start = expandedSearchWidth,
                    stop = collapsedSearchWidth,
                    fraction = clampedProgress,
                ).coerceAtLeast(0)
                val searchBarPlaceable = measurables
                    .first { it.layoutId == BoardTopBarSlot.SearchBar }
                    .measure(Constraints.fixed(width = currentSearchWidth, height = searchBarHeightPx))

                val expandedContentHeight = row1HeightPx + searchBarHeightPx
                val currentContentHeight = lerp(
                    start = expandedContentHeight,
                    stop = row1HeightPx,
                    fraction = clampedProgress,
                )
                val totalHeight = statusBarTopPx + currentContentHeight

                layout(totalWidth, totalHeight) {
                    val menuY = statusBarTopPx + (row1HeightPx - menuPlaceable.height) / 2
                    menuPlaceable.placeRelative(x = barHorizontalInsetPx, y = menuY)

                    val infoX = totalWidth - barHorizontalInsetPx - infoPlaceable.width
                    val infoY = statusBarTopPx + (row1HeightPx - infoPlaceable.height) / 2
                    infoPlaceable.placeRelative(x = infoX, y = infoY)

                    val titleY = statusBarTopPx + (row1HeightPx - titlePlaceable.height) / 2
                    titlePlaceable.placeRelative(x = titleStartX, y = titleY)

                    val expandedSearchY = statusBarTopPx + row1HeightPx
                    val collapsedSearchY = statusBarTopPx + (row1HeightPx - searchBarHeightPx) / 2
                    val currentSearchX = lerp(
                        start = expandedSearchX,
                        stop = collapsedSearchX,
                        fraction = clampedProgress,
                    )
                    val currentSearchY = lerp(
                        start = expandedSearchY,
                        stop = collapsedSearchY,
                        fraction = clampedProgress,
                    )
                    searchBarPlaceable.placeRelative(x = currentSearchX, y = currentSearchY)
                }
            }
        }

        // --- Loading indicator ---
        // バー本体の直下に固定高さの透明スロットを並べ、2段・1段いずれでも検索バーと重ならないようにする。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(BOARD_LOADING_INDICATOR_SLOT_HEIGHT),
            contentAlignment = Alignment.Center,
        ) {
            SlevoLoadingProgressBar(
                isLoading = isLoading,
                progress = loadProgress,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * [BoardTopBar] 内の各要素をカスタム `Layout` で識別するためのスロット ID。
 */
private enum class BoardTopBarSlot {
    MenuButton,
    Title,
    InfoButton,
    SearchBar,
}

/**
 * 板トップバー左上のメニューボタンを描画する。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoardTopBarMenuButton(
    isScrolled: Boolean,
    onClick: () -> Unit,
) {
    val buttonModifier = Modifier
        .minimumInteractiveComponentSize()
        .size(
            IconButtonDefaults.smallContainerSize(
                IconButtonDefaults.IconButtonWidthOption.Wide,
            ),
        )
    Crossfade(
        targetState = isScrolled,
        label = "BoardTopBarMenuIcon",
    ) { scrolled ->
        if (scrolled) {
            FilledTonalIconButton(
                onClick = onClick,
                modifier = buttonModifier,
            ) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = stringResource(R.string.menu),
                )
            }
        } else {
            IconButton(
                onClick = onClick,
                modifier = buttonModifier,
            ) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = stringResource(R.string.menu),
                )
            }
        }
    }
}

/**
 * 板トップバー右上の板詳細ボタンを描画する。
 */
@Composable
private fun BoardTopBarInfoButton(
    isScrolled: Boolean,
    onClick: () -> Unit,
) {
    Crossfade(
        targetState = isScrolled,
        label = "BoardTopBarInfoIcon",
    ) { scrolled ->
        if (scrolled) {
            FilledTonalIconButton(onClick = onClick) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.show_details),
                )
            }
        } else {
            IconButton(onClick = onClick) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.show_details),
                )
            }
        }
    }
}

/**
 * 折りたたみ状態の検索バー内部を描画する。
 *
 * フォーカス競合を避けるため入力フィールドは展開先へ委譲し、
 * 折りたたみ時は公式 [SearchBarDefaults.InputField] と同一の寸法・トークンでタップを受け付ける。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BoardCollapsedSearchBarContent(
    placeholder: String,
    colors: androidx.compose.material3.SearchBarColors,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(SearchBarDefaults.InputFieldHeight)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = colors.inputFieldColors.unfocusedLeadingIconColor,
        )
        Spacer(modifier = Modifier.width(16.dp))
        Crossfade(
            targetState = placeholder,
            modifier = Modifier.weight(1f),
            label = "BoardSearchBarPlaceholder",
        ) { currentText ->
            Text(
                text = currentText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.inputFieldColors.unfocusedPlaceholderColor,
            )
        }
    }
}

/**
 * 板画面のフルスクリーン検索ビュー（M3E [ExpandedFullScreenContainedSearchBar]）を描画する。
 *
 * [BoardTopBar] と同じ [SearchBarState] を共有し、折りたたみ検索バーの位置から滑らかに全画面展開する。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BoardSearchOverlay(
    searchBarState: SearchBarState,
    boardName: String,
    query: String,
    onQueryChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    onVoiceSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    // --- State and controllers ---
    val textFieldState = rememberTextFieldState(initialText = query)
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val updatedOnQueryChange by rememberUpdatedState(onQueryChange)
    val colors = SearchBarDefaults.containedColors(state = searchBarState)
    val placeholderText = if (boardName.isNotBlank()) {
        stringResource(R.string.search_in_board_with_name, boardName)
    } else {
        stringResource(R.string.search_in_board)
    }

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

    // --- Full-screen search bar ---
    ExpandedFullScreenContainedSearchBar(
        state = searchBarState,
        modifier = modifier,
        colors = colors,
        inputField = {
            SearchBarDefaults.InputField(
                textFieldState = textFieldState,
                searchBarState = searchBarState,
                onSearch = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                },
                colors = colors.inputFieldColors,
                placeholder = {
                    Text(
                        text = placeholderText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    IconButton(
                        onClick = {
                            keyboardController?.hide()
                            focusManager.clearFocus()
                            onCloseSearch()
                        },
                    ) {
                        Icon(
                            imageVector = ArrowBackIosCentered,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                trailingIcon = {
                    AnimatedContent(
                        targetState = textFieldState.text.isNotEmpty(),
                        label = "BoardSearchOverlayTrailingIcon",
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
        content = content,
    )
}

/**
 * フルスクリーン検索ビュー内の検索結果領域を描画する。
 *
 * 空入力時は何も表示せず、1 文字以上入力されていて一致が無い場合は空メッセージを表示する。
 */
@Composable
fun BoardSearchResultContainer(
    query: String,
    hasMatches: Boolean,
    modifier: Modifier = Modifier,
    resultsContent: @Composable () -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        when {
            query.isBlank() -> Unit
            !hasMatches -> {
                Text(
                    text = stringResource(R.string.no_matching_threads),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 48.dp),
                )
            }

            else -> resultsContent()
        }
    }
}

/**
 * 板画面の右下フローティングツールバー（M3E [HorizontalFloatingToolbar]）を描画する。
 *
 * 更新・並び替えボタンとスレッド作成 FAB を常時展開状態で表示する。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BoardFloatingToolbar(
    onRefreshClick: () -> Unit,
    onSortClick: () -> Unit,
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
        IconButton(onClick = onSortClick) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Sort,
                contentDescription = stringResource(R.string.sort),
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
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
) {
    val density = LocalDensity.current
    val protectionHeight = with(density) {
        (WindowInsets.statusBars.getTop(this) * STATUS_BAR_PROTECTION_HEIGHT_MULTIPLIER).toDp()
    }
    Spacer(
        modifier = modifier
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
private val BOARD_TOP_BAR_HORIZONTAL_INSET = 4.dp
private val BOARD_TITLE_HORIZONTAL_GAP = 12.dp
private val BOARD_SEARCH_BAR_EXPANDED_HORIZONTAL_PADDING = 16.dp
private val BOARD_SEARCH_BAR_COLLAPSED_GAP = 8.dp

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true)
@Composable
fun BoardTopBarNormalPreview() {
    SlevoTheme {
        val searchBarState = rememberContainedSearchBarState()
        BoardTopBar(
            title = "スマートフォンアプリ",
            searchBarState = searchBarState,
            isScrolled = false,
            onMenuClick = {},
            onSearchBarClick = {},
            onInfoClick = {},
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true)
@Composable
fun BoardTopBarScrolledPreview() {
    SlevoTheme {
        val searchBarState = rememberContainedSearchBarState()
        BoardTopBar(
            title = "スマートフォンアプリ",
            searchBarState = searchBarState,
            isScrolled = true,
            onMenuClick = {},
            onSearchBarClick = {},
            onInfoClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
fun BoardSearchResultEmptyMatchPreview() {
    SlevoTheme {
        BoardSearchResultContainer(
            query = "該当なし",
            hasMatches = false,
            resultsContent = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
fun BoardFloatingToolbarPreview() {
    SlevoTheme {
        BoardFloatingToolbar(
            onRefreshClick = {},
            onSortClick = {},
            onPostClick = {},
        )
    }
}
