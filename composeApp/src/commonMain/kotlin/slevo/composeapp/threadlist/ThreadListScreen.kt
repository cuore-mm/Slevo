package slevo.composeapp.threadlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.data.util.ThreadInfoDerivedCalculator
import com.websarva.wings.android.slevo.ui.board.state.ThreadSortKey
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import com.websarva.wings.android.slevo.ui.util.toHiragana
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import slevo.composeapp.generated.resources.Res
import slevo.composeapp.generated.resources.new_label
import slevo.composeapp.generated.resources.retry
import slevo.composeapp.generated.resources.sort
import slevo.composeapp.generated.resources.sort_ascending
import slevo.composeapp.generated.resources.sort_descending
import slevo.composeapp.generated.resources.sort_selected
import slevo.composeapp.generated.resources.thread_list_empty
import slevo.composeapp.screen.BbsScreenAction
import slevo.composeapp.screen.BbsScreenFrame
import slevo.thread.ThreadListItem
import kotlin.math.sqrt

/**
 * スレ一覧画面の全体を描画する。
 *
 * ヘッダー、戻る、検索モードと検索バー、並び替えボトムシート、更新、読み込み中・空・エラー表示を含む。
 * Androidのタブやジェスチャー、スクロールバーなど、プラットフォーム固有の表示はスロットから重ねる。
 */
@Composable
fun ThreadListScreen(
    state: ThreadListUiState,
    onEvent: (ThreadListEvent) -> Unit,
    onThreadClick: (ThreadListItem) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onThreadLongClick: ((ThreadListItem) -> Unit)? = null,
    showBottomBar: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(),
    listState: LazyListState = rememberLazyListState(),
    listModifier: Modifier = Modifier,
    listOverlay: @Composable BoxScope.(LazyListState) -> Unit = {},
) {
    // --- Screen frame ---
    val layoutDirection = LocalLayoutDirection.current
    val listContentPadding = if (showBottomBar) {
        PaddingValues()
    } else if (state.errorMessage != null) {
        // 更新エラー行がシステムバー余白を消費するため、一覧側へ上余白を重複させない。
        PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection),
            top = 0.dp,
            end = contentPadding.calculateEndPadding(layoutDirection),
            bottom = contentPadding.calculateBottomPadding(),
        )
    } else {
        contentPadding
    }
    val sortLabel = stringResource(Res.string.sort)
    val sortAction = remember(sortLabel, onEvent) {
        BbsScreenAction(
            icon = Icons.AutoMirrored.Outlined.Sort,
            contentDescription = sortLabel,
            onClick = { onEvent(ThreadListEvent.OpenSortSheet) },
        )
    }

    BbsScreenFrame(
        title = state.title,
        modifier = modifier,
        showBottomBar = showBottomBar,
        onBack = onBack,
        onRefresh = { onEvent(ThreadListEvent.Refresh) },
        isRefreshing = state.isLoading,
        titleTextAlign = TextAlign.Center,
        isSearchActive = state.isSearchActive,
        searchQuery = state.searchQuery,
        onSearchQueryChange = { onEvent(ThreadListEvent.SearchQueryChanged(it)) },
        onSearchClick = { onEvent(ThreadListEvent.OpenSearch) },
        onCloseSearch = { onEvent(ThreadListEvent.CloseSearch) },
        actions = listOf(sortAction),
        contentPadding = contentPadding,
    ) {
        // --- Content states ---
        when {
            state.isLoading && state.threads.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(listContentPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(Modifier.testTag("thread-list-loading"))
                }
            }

            state.errorMessage != null && state.threads.isEmpty() -> {
                ThreadListError(
                    message = state.errorMessage,
                    onRetry = { onEvent(ThreadListEvent.Retry) },
                    modifier = Modifier.padding(listContentPadding),
                )
            }

            state.threads.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(listContentPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(Res.string.thread_list_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("thread-list-empty"),
                    )
                }
            }

            else -> {
                Column(Modifier.fillMaxSize()) {
                    if (state.errorMessage != null) {
                        ThreadListRefreshError(
                            message = state.errorMessage,
                            onRetry = { onEvent(ThreadListEvent.Refresh) },
                            modifier = Modifier.padding(
                                top = contentPadding.calculateTopPadding(),
                            ),
                        )
                    }
                    ThreadList(
                        threads = state.threads,
                        searchQuery = state.searchQuery,
                        onThreadClick = onThreadClick,
                        onThreadLongClick = onThreadLongClick,
                        listState = listState,
                        listModifier = listModifier,
                        listOverlay = listOverlay,
                        contentPadding = listContentPadding,
                    )
                }
            }
        }
    }

    // --- Sort sheet ---
    if (state.showSortSheet) {
        ThreadSortSheet(
            sortKey = state.sortKey,
            isSortAscending = state.isSortAscending,
            onDismissRequest = { onEvent(ThreadListEvent.CloseSortSheet) },
            onSortKeySelected = { onEvent(ThreadListEvent.SortKeySelected(it)) },
            onToggleSortOrder = { onEvent(ThreadListEvent.ToggleSortOrder) },
        )
    }
}

/** 一覧を取得できない場合のエラー表示と再試行を描画する。 */
@Composable
private fun ThreadListError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("thread-list-error"),
        )
        TextButton(onClick = onRetry) {
            Text(stringResource(Res.string.retry))
        }
    }
}

/** 表示済み一覧を残したまま更新失敗を通知し、再試行を提供する。 */
@Composable
private fun ThreadListRefreshError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).testTag("thread-list-refresh-error"),
        )
        TextButton(onClick = onRetry) {
            Text(stringResource(Res.string.retry))
        }
    }
}

/** スレッド一覧をスクロール可能な行として表示し、プラットフォーム固有のオーバーレイを重ねる。 */
@Composable
private fun ThreadList(
    threads: List<ThreadListItem>,
    searchQuery: String,
    onThreadClick: (ThreadListItem) -> Unit,
    onThreadLongClick: ((ThreadListItem) -> Unit)?,
    listState: LazyListState,
    listModifier: Modifier,
    listOverlay: @Composable BoxScope.(LazyListState) -> Unit,
    contentPadding: PaddingValues,
) {
    // --- Statistics ---
    val (momentumMean, momentumStd) = remember(threads) {
        momentumStatistics(threads)
    }
    val currentYear = remember { ThreadInfoDerivedCalculator.currentDisplayYear() }
    val highlightColor = MaterialTheme.colorScheme.tertiaryContainer

    // --- List and overlay ---
    Box(modifier = Modifier.fillMaxSize().then(listModifier)) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(contentPadding)
                .testTag("thread-list"),
            state = listState,
            contentPadding = contentPadding,
        ) {
            itemsIndexed(threads, key = { _, thread -> thread.key }) { index, thread ->
                ThreadListRow(
                    thread = thread,
                    searchQuery = searchQuery,
                    highlightColor = highlightColor,
                    currentYear = currentYear,
                    momentumMean = momentumMean,
                    momentumStd = momentumStd,
                    onClick = onThreadClick,
                    onLongClick = onThreadLongClick,
                )
                if (index < threads.lastIndex) HorizontalDivider()
            }
        }
        listOverlay(listState)
    }
}

/** スレッド1件を、スレタイ、作成日時、勢い、レス数とプラットフォームの既読・新着情報で表示する。 */
@Composable
private fun ThreadListRow(
    thread: ThreadListItem,
    searchQuery: String,
    highlightColor: Color,
    currentYear: Int,
    momentumMean: Double,
    momentumStd: Double,
    onClick: (ThreadListItem) -> Unit,
    onLongClick: ((ThreadListItem) -> Unit)?,
) {
    // --- Momentum style ---
    val showInfo = ThreadInfoDerivedCalculator.showsMetadata(thread.key)
    val intensity = if (momentumStd > 0 && showInfo) {
        ((thread.momentum - momentumMean) / momentumStd).toFloat()
    } else {
        0f
    }
    val colorFraction = intensity.coerceAtLeast(0f).coerceAtMost(3f) / 3f
    val momentumColor = lerp(
        MaterialTheme.colorScheme.onSurface,
        MaterialTheme.colorScheme.error,
        colorFraction,
    )
    val highlightedTitle = remember(thread.title, searchQuery, highlightColor) {
        highlightSearchQuery(thread.title, searchQuery, highlightColor)
    }
    val clickableModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            onClick = { onClick(thread) },
            onLongClick = { onLongClick(thread) },
        )
    } else {
        Modifier.clickable { onClick(thread) }
    }

    // --- Layout ---
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(clickableModifier)
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Text(
            text = highlightedTitle,
            color = if (thread.isVisited) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
        Spacer(Modifier.padding(4.dp))
        Row {
            if (showInfo) {
                if (thread.isNew && !thread.isVisited) {
                    Text(
                        text = stringResource(Res.string.new_label),
                        modifier = Modifier
                            .alignByBaseline()
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.secondary)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondary,
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = ThreadInfoDerivedCalculator.formatDate(thread.date, currentYear),
                    modifier = Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Spacer(Modifier.weight(1f))
            if (showInfo) {
                Text(
                    text = ThreadInfoDerivedCalculator.formatMomentum(thread.momentum),
                    modifier = Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.labelMedium,
                    color = momentumColor,
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = thread.resCount.toString().padStart(4),
                modifier = Modifier.alignByBaseline(),
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
            )
            if (thread.newResCount > 0) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = thread.newResCount.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .alignByBaseline()
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

/** 勢いの強調表示に使う、特殊キーを除いた平均と標準偏差を求める。 */
private fun momentumStatistics(threads: List<ThreadListItem>): Pair<Double, Double> {
    val values = threads.filter { ThreadInfoDerivedCalculator.showsMetadata(it.key) }.map { it.momentum }
    if (values.isEmpty()) return 0.0 to 0.0
    val mean = values.average()
    val variance = values.sumOf { value -> (value - mean) * (value - mean) } / values.size
    return mean to sqrt(variance)
}

/** 検索語に一致する部分を、ひらがな正規化を保ったままハイライトする。 */
private fun highlightSearchQuery(
    text: String,
    searchQuery: String,
    highlightColor: Color,
): AnnotatedString {
    val ranges = calculateHighlightRanges(text, searchQuery)
    if (ranges.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        ranges.forEach { range ->
            val start = range.first.coerceIn(0, text.length)
            val end = (range.last + 1).coerceAtMost(text.length)
            if (start < end) {
                addStyle(SpanStyle(background = highlightColor), start, end)
            }
        }
    }
}

/** ひらがな正規化した検索語と一致する文字範囲を返す。 */
internal fun calculateHighlightRanges(rawContent: String, searchQuery: String): List<IntRange> {
    if (searchQuery.isBlank()) return emptyList()
    val normalizedContent = rawContent.toHiragana()
    val normalizedQuery = searchQuery.toHiragana()
    if (normalizedQuery.isBlank()) return emptyList()
    val ranges = mutableListOf<IntRange>()
    var startIndex = 0
    val step = normalizedQuery.length.coerceAtLeast(1)
    while (true) {
        val foundIndex = normalizedContent.indexOf(
            normalizedQuery,
            startIndex = startIndex,
            ignoreCase = true,
        )
        if (foundIndex == -1) break
        val end = foundIndex + normalizedQuery.length
        if (end > foundIndex) ranges.add(foundIndex until end)
        startIndex = foundIndex + step
    }
    return ranges
}

/** 並び替え基準と昇順・降順を切り替える共通ボトムシートを表示する。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThreadSortSheet(
    sortKey: ThreadSortKey,
    isSortAscending: Boolean,
    onDismissRequest: () -> Unit,
    onSortKeySelected: (ThreadSortKey) -> Unit,
    onToggleSortOrder: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
    ) {
        ThreadSortSheetContent(
            sortKey = sortKey,
            isSortAscending = isSortAscending,
            onSortKeySelected = onSortKeySelected,
            onToggleSortOrder = onToggleSortOrder,
        )
    }
}

/** 並び替えシートの項目と、既定以外で有効になる昇順・降順ボタンを描画する。 */
@Composable
private fun ThreadSortSheetContent(
    sortKey: ThreadSortKey,
    isSortAscending: Boolean,
    onSortKeySelected: (ThreadSortKey) -> Unit,
    onToggleSortOrder: () -> Unit,
) {
    // --- Order control ---
    val orderEnabled = sortKey != ThreadSortKey.DEFAULT
    Column(Modifier.padding(bottom = 16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(Res.string.sort),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            IconButton(
                onClick = onToggleSortOrder,
                enabled = orderEnabled,
            ) {
                Icon(
                    imageVector = if (isSortAscending) {
                        Icons.Default.ArrowUpward
                    } else {
                        Icons.Default.ArrowDownward
                    },
                    contentDescription = if (isSortAscending) {
                        stringResource(Res.string.sort_ascending)
                    } else {
                        stringResource(Res.string.sort_descending)
                    },
                )
            }
        }
        HorizontalDivider()
        // --- Sort keys ---
        ThreadSortKey.entries.forEach { key ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSortKeySelected(key) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = key.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                    color = if (key == sortKey) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                if (key == sortKey) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(Res.string.sort_selected),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun ThreadListScreenPreview() {
    MaterialTheme(colorScheme = slevoLightColorScheme()) {
        ThreadListScreen(
            state = ThreadListUiState(
                title = "ニュース速報+",
                threads = listOf(
                    ThreadListItem("1700000001", "スレッドタイトル 1", 23, momentum = 3.5),
                    ThreadListItem("1700000002", "スレッドタイトル 2", 12, momentum = 1.2),
                ),
            ),
            onEvent = {},
            onThreadClick = {},
        )
    }
}
