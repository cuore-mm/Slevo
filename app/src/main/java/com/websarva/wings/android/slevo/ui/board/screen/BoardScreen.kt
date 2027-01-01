package com.websarva.wings.android.slevo.ui.board.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.R
import com.websarva.wings.android.slevo.data.model.GestureAction
import com.websarva.wings.android.slevo.data.model.GestureSettings
import com.websarva.wings.android.slevo.data.model.THREAD_KEY_THRESHOLD
import com.websarva.wings.android.slevo.data.model.ThreadDate
import com.websarva.wings.android.slevo.data.model.ThreadInfo
import com.websarva.wings.android.slevo.ui.common.GestureHintOverlay
import com.websarva.wings.android.slevo.ui.common.SlevoLazyColumnScrollbar
import com.websarva.wings.android.slevo.ui.common.interaction.ObserveGestureHintInvalidResetEffect
import com.websarva.wings.android.slevo.ui.common.interaction.executeGestureScrollAction
import com.websarva.wings.android.slevo.ui.theme.SlevoTheme
import com.websarva.wings.android.slevo.ui.thread.item.rememberHighlightedText
import com.websarva.wings.android.slevo.ui.util.GestureHint
import com.websarva.wings.android.slevo.ui.util.detectDirectionalGesture
import java.text.DecimalFormat
import java.util.Calendar
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * 板画面のスレッド一覧を描画し、タップや長押し操作を通知する。
 *
 * 表示用のハイライトやジェスチャー操作も合わせて扱う。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardScreen(
    modifier: Modifier = Modifier,
    threads: List<ThreadInfo>,
    onClick: (ThreadInfo) -> Unit,
    onLongClick: (ThreadInfo) -> Unit,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    gestureSettings: GestureSettings = GestureSettings.DEFAULT,
    onGestureAction: (GestureAction) -> Unit = {},
    searchQuery: String,
    contentPadding: PaddingValues = PaddingValues(),
) {
    // --- Momentum stats ---
    val (momentumMean, momentumStd) = remember(threads) {
        val values = threads.filter {
            it.key.toLongOrNull()?.let { key -> key < THREAD_KEY_THRESHOLD } ?: false
        }.map { it.momentum }
        val mean = if (values.isNotEmpty()) values.average() else 0.0
        val std = if (values.size > 1) {
            sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size)
        } else {
            0.0
        }
        mean to std
    }

    // --- Gesture handling ---
    val coroutineScope = rememberCoroutineScope()
    val showScrollbar by remember(listState) {
        derivedStateOf { listState.canScrollForward || listState.canScrollBackward }
    }
    val layoutDirection = LocalLayoutDirection.current
    val pullToRefreshState = rememberPullToRefreshState()

    PullToRefreshBox(
        modifier = modifier,
        state = pullToRefreshState,
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        indicator = {
            // AppBar の下側にインジケータが出るよう、上端パディング分だけオフセットする。
            PullToRefreshDefaults.Indicator(
                state = pullToRefreshState,
                isRefreshing = isRefreshing,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = contentPadding.calculateTopPadding()),
            )
        },
    ) {
        // --- Gesture hint state ---
        var gestureHint by remember { mutableStateOf<GestureHint>(GestureHint.Hidden) }
        ObserveGestureHintInvalidResetEffect(
            isInvalid = gestureHint is GestureHint.Invalid,
            onReset = { gestureHint = GestureHint.Hidden },
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .detectDirectionalGesture(
                    enabled = gestureSettings.isEnabled,
                    onGestureProgress = { direction ->
                        gestureHint = direction?.let {
                            GestureHint.Direction(it, gestureSettings.assignments[it])
                        } ?: GestureHint.Hidden
                    },
                    onGestureInvalid = {
                        gestureHint = GestureHint.Invalid
                    },
                ) { direction ->
                    val action = gestureSettings.assignments[direction]
                    if (action == null) {
                        gestureHint = GestureHint.Direction(direction, null)
                        return@detectDirectionalGesture
                    }
                    gestureHint = GestureHint.Hidden
                    if (action == GestureAction.ToTop || action == GestureAction.ToBottom) {
                        coroutineScope.launch {
                            executeGestureScrollAction(
                                action = action,
                                listState = listState,
                                fallbackItemCount = threads.size,
                            )
                        }
                    } else {
                        onGestureAction(action)
                    }
                }
            ) {
            // --- Thread list ---
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .consumeWindowInsets(contentPadding),
                state = listState,
                contentPadding = contentPadding,
            ) {
                if (threads.isNotEmpty()) {
                    // 先頭スレッドの key 移動に引っ張られてスクロール位置がずれるのを防ぐ固定アンカー。
                    // 空リスト描画中はアイテム数を 0 に保ち、LazyListState の復元位置が 0 へクランプされるのを防ぐ。
                    item(key = BOARD_LIST_TOP_ANCHOR_KEY) {
                        Spacer(modifier = Modifier.height(0.dp))
                    }
                    itemsIndexed(
                        items = threads,
                        key = { _, item -> item.key },
                    ) { index, thread ->
                        ThreadCard(
                            threadInfo = thread,
                            onClick = onClick,
                            onLongClick = { onLongClick(thread) },
                            searchQuery = searchQuery,
                            momentumMean = momentumMean,
                            momentumStd = momentumStd,
                        )
                        // 区切り線は先頭・末尾には出さず、アイテム間のみ左右余白付きで表示する。
                        if (index < threads.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
                }
            }
            SlevoLazyColumnScrollbar(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = contentPadding.calculateTopPadding(),
                        bottom = contentPadding.calculateBottomPadding(),
                        end = contentPadding.calculateEndPadding(layoutDirection),
                    ),
                state = listState,
                enabled = showScrollbar,
            ) {}
            if (gestureSettings.showActionHints) {
                GestureHintOverlay(state = gestureHint)
            }
        }
    }
}

/**
 * スレッド一覧の1項目を Material 3 Expressive の [ListItem] で描画し、タップ/長押しを上位へ伝える。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ThreadCard(
    threadInfo: ThreadInfo,
    onClick: (ThreadInfo) -> Unit,
    onLongClick: (ThreadInfo) -> Unit,
    searchQuery: String,
    momentumMean: Double,
    momentumStd: Double,
) {
    // --- Momentum highlight ---
    val momentumFormatter = remember { DecimalFormat("0.0") }
    val showInfo = threadInfo.key.toLongOrNull()?.let { it < THREAD_KEY_THRESHOLD } ?: true
    val intensity = if (momentumStd > 0 && showInfo) {
        ((threadInfo.momentum - momentumMean) / momentumStd).toFloat()
    } else {
        0f
    }
    val colorFraction = intensity.coerceAtLeast(0f).coerceAtMost(3f) / 3f
    val momentumColor = lerp(
        MaterialTheme.colorScheme.onSurfaceVariant,
        MaterialTheme.colorScheme.error,
        colorFraction,
    )

    // --- Title ---
    val baseTitle = remember(threadInfo.title) { AnnotatedString(threadInfo.title) }
    val highlightBackground = MaterialTheme.colorScheme.tertiaryContainer
    val highlightedTitle = rememberHighlightedText(
        baseText = baseTitle,
        rawContent = threadInfo.title,
        searchQuery = searchQuery,
        highlightColor = highlightBackground,
    )

    // --- Layout ---
    ListItem(
        onClick = { onClick(threadInfo) },
        onLongClick = { onLongClick(threadInfo) },
        supportingContent = {
            // --- Metadata row ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showInfo) {
                    if (threadInfo.isNew && !threadInfo.isVisited) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                        ) {
                            Text(
                                text = stringResource(R.string.new_label),
                                modifier = Modifier.padding(bottom = 1.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    val dateText = threadInfo.date.run {
                        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
                        val datePart = if (year == currentYear) {
                            "$month/$day"
                        } else {
                            "$year/$month/$day"
                        }
                        "$datePart $hour:%02d".format(minute)
                    }
                    Text(
                        text = dateText,
                        modifier = Modifier.alignByBaseline(),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (showInfo) {
                    Text(
                        text = momentumFormatter.format(threadInfo.momentum),
                        modifier = Modifier.alignByBaseline(),
                        style = MaterialTheme.typography.labelMedium,
                        color = momentumColor,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = threadInfo.resCount.toString(),
                    modifier = Modifier
                        .alignByBaseline()
                        .widthIn(min = THREAD_RES_COUNT_MIN_WIDTH),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false,
                )
                if (threadInfo.newResCount > 0) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Badge(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Text(
                            text = "${threadInfo.newResCount}",
                            modifier = Modifier.padding(bottom = 1.dp),
                        )
                    }
                }
            }
        },
    ) {
        Text(
            text = highlightedTitle,
            color = if (threadInfo.isVisited) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

private const val BOARD_LIST_TOP_ANCHOR_KEY = "board_list_top_anchor"
private val THREAD_RES_COUNT_MIN_WIDTH = 32.dp

@Preview(showBackground = true)
@Composable
fun ThreadCardPreview() {
    SlevoTheme {
        ThreadCard(
            threadInfo = ThreadInfo(
                title = "タイトル",
                key = "key",
                resCount = 10,
                date = ThreadDate(2023, 1, 1, 1, 1, "月"),
                momentum = 1235.4,
                isVisited = true,
                newResCount = 31,
                isNew = true,
            ),
            onClick = {},
            onLongClick = {},
            searchQuery = "",
            momentumMean = 1000.0,
            momentumStd = 100.0,
        )
    }
}
