package com.websarva.wings.android.slevo.ui.board.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.R
import com.websarva.wings.android.slevo.data.model.GestureAction
import com.websarva.wings.android.slevo.data.model.GestureSettings
import com.websarva.wings.android.slevo.data.model.ThreadDate
import com.websarva.wings.android.slevo.data.model.THREAD_KEY_THRESHOLD
import com.websarva.wings.android.slevo.data.model.ThreadInfo
import com.websarva.wings.android.slevo.ui.common.GestureHintOverlay
import com.websarva.wings.android.slevo.ui.common.SlevoLazyColumnScrollbar
import com.websarva.wings.android.slevo.ui.common.interaction.ObserveGestureHintInvalidResetEffect
import com.websarva.wings.android.slevo.ui.common.interaction.executeGestureScrollAction
import com.websarva.wings.android.slevo.ui.util.GestureHint
import com.websarva.wings.android.slevo.ui.util.detectDirectionalGesture
import com.websarva.wings.android.slevo.ui.thread.item.rememberHighlightedText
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
                // リスト全体の先頭に区切り線を追加
                if (threads.isNotEmpty()) { // リストが空でない場合のみ線を表示
                    item {
                        HorizontalDivider()
                    }
                }

                itemsIndexed(
                    items = threads,
                    key = { _, item -> item.key }
                ) { _, thread ->
                    ThreadCard(
                        threadInfo = thread,
                        onClick = onClick,
                        onLongClick = { onLongClick(thread) },
                        searchQuery = searchQuery,
                        momentumMean = momentumMean,
                        momentumStd = momentumStd
                    )
                    // 各アイテムの下に区切り線を表示
                    HorizontalDivider()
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
 * スレッド一覧の1項目を描画し、タップ/長押しを上位へ伝える。
 */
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
        MaterialTheme.colorScheme.onSurface,
        MaterialTheme.colorScheme.error,
        colorFraction
    )

    // --- Layout ---
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { onClick(threadInfo) },
                onLongClick = { onLongClick(threadInfo) }
            )
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        // --- Title ---
        val baseTitle = remember(threadInfo.title) { AnnotatedString(threadInfo.title) }
        val highlightBackground = MaterialTheme.colorScheme.tertiaryContainer
        val highlightedTitle = rememberHighlightedText(
            baseText = baseTitle,
            rawContent = threadInfo.title,
            searchQuery = searchQuery,
            highlightColor = highlightBackground
        )
        Text(
            text = highlightedTitle,
            color = if (threadInfo.isVisited)
                MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.padding(4.dp))
        // --- Metadata row ---
        Row{
            if (showInfo) {
                if (threadInfo.isNew && !threadInfo.isVisited) {
                    Text(
                        text = stringResource(R.string.new_label),
                        modifier = Modifier
                            .alignByBaseline()
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.secondary)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondary,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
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
                    style = MaterialTheme.typography.labelMedium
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
                text = threadInfo.resCount.toString().padStart(4),
                modifier = Modifier.alignByBaseline(),
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace
            )
            if (threadInfo.newResCount > 0) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${threadInfo.newResCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .alignByBaseline()
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ThreadCardPreview() {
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
