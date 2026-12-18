package slevo

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.websarva.wings.android.slevo.data.util.ThreadDerivedInfo
import com.websarva.wings.android.slevo.data.util.ThreadInfoDerivedCalculator
import com.websarva.wings.android.slevo.ui.board.state.ThreadSortKey
import com.websarva.wings.android.slevo.ui.board.state.sortBoardThreads
import com.websarva.wings.android.slevo.ui.theme.slevoColorScheme
import com.websarva.wings.android.slevo.ui.util.toHiragana
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpTimeout
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.Foundation.NSShiftJISStringEncoding
import platform.Foundation.NSLog
import platform.Foundation.NSString
import platform.Foundation.create
import kotlin.io.encoding.Base64
import slevo.composeapp.BoardGrid
import slevo.composeapp.ThreadRow
import slevo.composeapp.ThreadRowMetadata
import slevo.composeapp.ThreadRows
import slevo.composeapp.boardListLabels

// Androidと同じShift_JISの入力をオフラインでも確認できる2レス分のDAT。
internal const val SAMPLE = "lryWs4K1grOC8Tw+PD4yMDI2LzEyLzE1IElEOmFiYzw+grGC8YLJgr+CzYFBaU9TgUk8YnI+" +
    "k/qWe4zqgsyVXI6mg2WDWINngsWCt4FCPD5TbGV2byCTro3sim2URgqWvJazgrU8Pjw+MjAyNi8xMi8xNSBJRDpkZWY8PiZndDsmZ3Q7MSCJ/I1zgsaLTI2GgvCKbZRGgrWC3IK1gr2BQjw+Cg=="

/** FoundationでShift_JISを変換し、空の応答や変換できない入力を区別する。 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal fun ByteArray.decodeDat(): String {
    require(isNotEmpty()) { "応答が空です" }
    return usePinned {
        NSString.create(bytes = it.addressOf(0), length = size.toULong(), encoding = NSShiftJISStringEncoding)
            ?.toString() ?: error("Shift_JISに変換できません")
    }
}

/** 板一覧から選択したスレッドまでの移動経路。 */
internal sealed interface Page {
    /** 初期サービスを選択する一覧。 */
    data object Services : Page

    /** 取得済みのメニューを掲載順で保持する。 */
    data class Categories(val entries: List<MenuCategory>) : Page

    /** 選択したカテゴリの板一覧。絞り込み条件を戻る操作でも保持する。 */
    data class Boards(
        val menu: Categories,
        val category: MenuCategory,
        val query: String = "",
        val entries: List<MenuBoard> = category.boards,
    ) : Page

    /** 選択した板のスレッド一覧と戻り先。 */
    data class Threads(
        val boards: Boards,
        val board: MenuBoard,
        val subjects: List<ThreadSummary> = emptyList(),
        val entries: List<ThreadSummary> = subjects,
        val validators: SubjectValidators? = null,
        val query: String = "",
        val sortKey: ThreadSortKey = ThreadSortKey.DEFAULT,
        val ascending: Boolean = false,
    ) : Page

    /** URL直接入力では戻り先を持たない。 */
    data class Reader(val from: Threads? = null) : Page
}

/** 取得したスレと、取得時刻を基準に導出した日時・勢い。 */
internal data class ThreadSummary(val subject: Subject, val details: ThreadDerivedInfo)

private val boardUrl = Regex("""https?://[a-z0-9-]+\.(?:5ch\.(?:io|net)|bbspink\.com|2ch\.sc)/[a-zA-Z0-9_-]+/""")
private const val SERVICE_NAME = "5ch.io"
private const val MENU_URL = "https://menu.5ch.io/bbsmenu.html"

/** 現在の画面と直近の読み込み結果。 */
internal data class ReaderUiState(
    val url: String,
    val thread: DatThread? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val result: String = "",
    val page: Page = Page.Reader(),
    val image: ImageProbe? = null,
)

/** 検証画面の寿命に合わせて通信とDATの解析を管理する。 */
internal class ReaderViewModel(
    initialUrl: String,
    private val client: HttpClient = HttpClient(Darwin) {
        install(HttpTimeout) { requestTimeoutMillis = 20_000 }
    },
) : ViewModel() {
    private var snapshot: DatSnapshot? = null
    private var failedRequest: (suspend () -> ReaderUiState)? = null
    private val catalog = BoardCatalog(client, ByteArray::decodeDat)
    var state by mutableStateOf(ReaderUiState(initialUrl))
        private set

    init {
        // 画像URLで起動した場合はDATとして取得しない。
        if (isImageUrl(initialUrl)) openImage() else load()
    }

    /** GIFのフレームは表示中だけ保持し、静止画の取得はCoilに任せる。 */
    fun openImage() = request {
        val image = withContext(Dispatchers.Default) { client.loadImageProbe(state.url.trim()) }
        state.copy(image = image, loading = false)
    }

    /** 画像を破棄して入力画面に戻す。 */
    fun closeImage() {
        state = state.copy(image = null)
    }

    /** URLの変更時に以前の取得結果をクリアする。 */
    fun edit(url: String) {
        snapshot = null
        state = ReaderUiState(url, page = state.page)
    }

    /** 読み込み中は画面遷移を止め、通信失敗時は元の画面にエラーを表示する。 */
    private fun request(block: suspend () -> ReaderUiState) {
        // 読み込み中に同じ操作が繰り返されても要求を重複させない。
        if (state.loading) return
        failedRequest = null
        state = state.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                state = block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                failedRequest = block
                state = state.copy(loading = false, error = failure.message ?: "取得に失敗しました")
            }
        }
    }

    /** 取得に失敗した直前の操作を、同じ画面の状態で再実行する。 */
    fun retry() {
        failedRequest?.let(::request)
    }

    /** 板メニューを取得し、板をカテゴリ単位で保持する。 */
    fun categories() = request {
        val entries = withContext(Dispatchers.Default) {
            catalog.menu(MENU_URL).map { category ->
                category.copy(boards = category.boards.filter { it.name.isNotEmpty() && boardUrl.matches(it.url) })
            }
        }
        state.copy(page = Page.Categories(entries), loading = false)
    }

    /** 現在の一覧と検索条件を保持して表示先を変更する。 */
    fun show(page: Page) {
        if (state.loading) return
        failedRequest = null
        state = state.copy(page = page, error = null)
    }

    /** 板名・板URLで絞り込んだ表示用の板一覧を更新する。 */
    fun searchBoards(page: Page.Boards, query: String) {
        val normalized = query.toHiragana()
        val entries = page.category.boards.filter {
            it.name.toHiragana().contains(normalized, true) || it.url.contains(query, true)
        }
        show(page.copy(query = query, entries = entries))
    }

    /** 選択した板を開き、取得失敗時もその板の画面から再試行できるようにする。 */
    fun openBoard(boards: Page.Boards, board: MenuBoard) {
        if (state.loading) return
        val page = Page.Threads(boards, board)
        show(page)
        refresh(page)
    }

    /** 更新時に304なら表示を保ち、200なら同じ検索と並べ替えを新しいデータへ適用する。 */
    fun refresh(page: Page.Threads) = request {
        val updated = withContext(Dispatchers.Default) {
            val response = catalog.subjects("${page.board.url}subject.txt", page.validators ?: SubjectValidators())
            when (response) {
                is SubjectResponse.NotModified -> {
                    val previous = checkNotNull(page.validators) { "取得済みのスレッド一覧がありません" }
                    page.copy(validators = SubjectValidators(
                        response.validators.etag ?: previous.etag,
                        response.validators.lastModified ?: previous.lastModified,
                    ))
                }
                is SubjectResponse.Loaded -> {
                    val now = ThreadInfoDerivedCalculator.currentEpochSeconds()
                    val subjects = response.subjects.distinctBy { it.key }.map { subject ->
                        ThreadSummary(subject, ThreadInfoDerivedCalculator.calculate(subject.key, subject.count, now))
                    }
                    page.copy(subjects = subjects, validators = response.validators).filteredAndSorted()
                }
            }
        }
        state.copy(page = updated, loading = false)
    }

    /** 閲覧履歴を使わず、タイトル検索とAndroidと同じ並べ替えを適用する。 */
    fun updateThreads(page: Page.Threads) = show(page.filteredAndSorted())

    /** 検索結果に並べ替えを適用した一覧を保持する。 */
    private fun Page.Threads.filteredAndSorted(): Page.Threads {
        val normalized = query.toHiragana()
        val filtered = subjects.filter {
            normalized.isBlank() || it.subject.title.toHiragana().contains(normalized, ignoreCase = true)
        }
        return copy(entries = sortBoardThreads(
            filtered, sortKey, ascending, query,
            key = { it.subject.key },
            resCount = { it.subject.count },
            momentum = { it.details.momentum },
        ))
    }

    /** サンプルとネットワーク応答を同じ経路で変換して一覧に反映する。 */
    fun load(url: String = state.url.trim(), page: Page = state.page) = request {
        val next = if (url.isEmpty()) null else client.fetchDat(url, snapshot)
        val bytes = next?.bytes ?: Base64.decode(SAMPLE)
        val thread = withContext(Dispatchers.Default) { parseDat(bytes.decodeDat()) }
        val result = when {
            next == null -> "サンプル"
            snapshot?.bytes?.contentEquals(bytes) == true -> "変更なし"
            else -> "${bytes.size} bytes"
        }
        snapshot = next
        ReaderUiState(url, thread, result = result, page = page)
    }

    override fun onCleared() = client.close()
}

/** iOSの起動時に検証用のレス一覧を作成する。 */
fun readerController(initialUrl: String, verifyBoardBrowsing: Boolean) = ComposeUIViewController {
    val reader = viewModel { ReaderViewModel(initialUrl) }
    ReaderScreen(reader)
    if (verifyBoardBrowsing) {
        LaunchedEffect(reader) {
            try {
                verifyLiveBoardBrowsing(reader)
                NSLog("SLEVO_LIVE_BROWSING_OK")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                NSLog("%@", "SLEVO_LIVE_BROWSING_FAILED: ${failure.message}")
            }
        }
    }
}

/** Debug版のアプリ本体で実サーバーに接続し、一覧を開いて戻る。 */
private suspend fun verifyLiveBoardBrowsing(reader: ReaderViewModel) {
    // --- 実際のサービスと板を開く ---
    snapshotFlow { reader.state.loading }.first { !it }
    reader.show(Page.Services)
    reader.categories()
    snapshotFlow { reader.state.loading }.first { !it }
    val menu = reader.state.page as? Page.Categories ?: error("板メニュー: ${reader.state.error}")
    val category = menu.entries.first { it.name == "ニュース" }
    val boardList = Page.Boards(menu, category)
    reader.show(boardList)
    reader.openBoard(boardList, category.boards.first { it.name == "ニュース速報+" })
    snapshotFlow { reader.state.loading }.first { !it }
    // --- メタデータと戻り先 ---
    check(reader.state.error == null) { "スレ一覧: ${reader.state.error}" }
    val threads = reader.state.page as Page.Threads
    check(threads.entries.any { ThreadInfoDerivedCalculator.showsMetadata(it.subject.key) && it.subject.count > 0 })
    reader.show(threads.boards)
    check(reader.state.page == boardList)
}

/** 検証アプリの画面を描画し、入力と画面遷移をViewModelへ伝える。 */
@Composable
internal fun ReaderScreen(reader: ReaderViewModel) {
    val state = reader.state
    val categoryScroll = rememberLazyListState()
    val boardScroll = rememberLazyListState()
    val threadScroll = rememberLazyListState()
    val boardLabels = boardListLabels()
    MaterialTheme(colorScheme = slevoColorScheme(isSystemInDarkTheme())) {
        Surface(Modifier.fillMaxSize()) {
            // --- 一覧間の移動 ---
            Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal = 18.dp)) {
                state.image?.let {
                    ImageViewer(it, reader::closeImage)
                    return@Column
                }
                val page = state.page
                val back = when (page) {
                    Page.Services -> Page.Reader()
                    is Page.Categories -> Page.Services
                    is Page.Boards -> page.menu
                    is Page.Threads -> page.boards
                    is Page.Reader -> page.from
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    TextButton(
                        onClick = { reader.show(back ?: Page.Services) },
                        enabled = !state.loading,
                    ) {
                        Text(if (back == null) boardLabels.title else "‹ 戻る")
                    }
                    Text(when (page) {
                        Page.Services -> "サービス一覧"
                        is Page.Categories -> SERVICE_NAME
                        is Page.Boards -> page.category.name
                        is Page.Threads -> page.board.name
                        is Page.Reader -> "Slevo  /  DAT検証"
                    }, style = MaterialTheme.typography.titleLarge)
                }
                if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                state.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = reader::retry) { Text("再試行") }
                }
                // --- 板ブラウジング ---
                if (page !is Page.Reader) {
                    BoardBrowsingPage(reader, page, categoryScroll, boardScroll, threadScroll)
                    return@Column
                }

                // --- DAT直接入力 ---
                OutlinedTextField(
                    value = state.url,
                    onValueChange = reader::edit,
                    enabled = !state.loading,
                    singleLine = true,
                    label = { Text("DAT・画像のURL（空欄でサンプル）") },
                    modifier = Modifier.fillMaxWidth(),
                )
                val imageUrl = isImageUrl(state.url.trim())
                Button(onClick = { if (imageUrl) reader.openImage() else reader.load() }, enabled = !state.loading) {
                    Text(when {
                        imageUrl -> "画像を開く"
                        state.url.isBlank() -> "サンプルを表示"
                        state.thread != null -> "更新"
                        else -> "DATを取得"
                    })
                }

                // --- DATの表示 ---
                state.thread?.let { thread ->
                    Text(thread.title, style = MaterialTheme.typography.titleLarge)
                    Text("${thread.replies.size} レス · Shift_JIS · ${state.result}", color = MaterialTheme.colorScheme.primary)
                    LazyColumn {
                        items(thread.replies, key = { it.number }) { reply ->
                            HorizontalDivider(Modifier.padding(vertical = 12.dp))
                            Text("${reply.number}  ${reply.name}", style = MaterialTheme.typography.titleMedium)
                            Text(reply.dateAndId, style = MaterialTheme.typography.bodySmall)
                            Text(reply.body, Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }
    }
}

/** サービス、カテゴリ、板、スレの順で一覧を表示する。各一覧のスクロール位置は別々に保持する。 */
@Composable
private fun BoardBrowsingPage(
    reader: ReaderViewModel,
    page: Page,
    categoryScroll: LazyListState,
    boardScroll: LazyListState,
    threadScroll: LazyListState,
) {
    val state = reader.state
    val enabled = !state.loading
    val showEmpty = enabled && state.error == null
    // --- 上位の一覧 ---
    when (page) {
        Page.Services -> TextButton(
            onClick = {
                categoryScroll.requestScrollToItem(0)
                reader.categories()
            },
            enabled = enabled,
        ) { Text(SERVICE_NAME) }
        is Page.Categories -> {
            if (page.entries.isEmpty() && showEmpty) Text("カテゴリが見つかりません")
            BoardGrid(
                boards = page.entries,
                name = MenuCategory::name,
                onSelect = { category ->
                    boardScroll.requestScrollToItem(0)
                    reader.show(Page.Boards(page, category))
                },
                state = categoryScroll,
                enabled = enabled,
            )
        }
        // --- 板とスレ一覧 ---
        is Page.Boards -> {
            val labels = boardListLabels()
            OutlinedTextField(
                value = page.query,
                onValueChange = {
                    boardScroll.requestScrollToItem(0)
                    reader.searchBoards(page, it)
                },
                enabled = enabled,
                singleLine = true,
                label = { Text(labels.search) },
                modifier = Modifier.fillMaxWidth(),
            )
            if (page.entries.isEmpty() && showEmpty) Text(labels.empty)
            BoardGrid(
                boards = page.entries,
                name = MenuBoard::name,
                onSelect = { board ->
                    threadScroll.requestScrollToItem(0)
                    reader.openBoard(page, board)
                },
                modifier = Modifier.testTag("board-list"),
                state = boardScroll,
                enabled = enabled,
            )
        }
        is Page.Threads -> BoardThreads(reader, page, threadScroll)
        is Page.Reader -> Unit
    }
}

/** スレ一覧の検索・並べ替え・更新と、選んだスレッドの表示をつなぐ。 */
@Composable
private fun BoardThreads(reader: ReaderViewModel, page: Page.Threads, scroll: LazyListState) {
    val enabled = !reader.state.loading
    var sortMenu by remember { mutableStateOf(false) }

    // --- 一覧の操作 ---
    OutlinedTextField(
        value = page.query,
        onValueChange = {
            scroll.requestScrollToItem(0)
            reader.updateThreads(page.copy(query = it))
        },
        enabled = enabled,
        singleLine = true,
        label = { Text("スレタイで検索") },
        modifier = Modifier.fillMaxWidth(),
    )
    Row {
        Box {
            TextButton(onClick = { sortMenu = true }, enabled = enabled) { Text(page.sortKey.displayName) }
            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                ThreadSortKey.entries.forEach { key ->
                    DropdownMenuItem(
                        text = { Text(key.displayName) },
                        onClick = {
                            sortMenu = false
                            scroll.requestScrollToItem(0)
                            reader.updateThreads(page.copy(sortKey = key))
                        },
                    )
                }
            }
        }
        TextButton(
            onClick = {
                scroll.requestScrollToItem(0)
                reader.updateThreads(page.copy(ascending = !page.ascending))
            },
            enabled = enabled && page.sortKey != ThreadSortKey.DEFAULT,
        ) { Text(if (page.ascending) "昇順" else "降順") }
        TextButton(onClick = { reader.refresh(page) }, enabled = enabled) { Text("更新") }
    }
    // --- スレの表示 ---
    if (page.entries.isEmpty() && enabled && reader.state.error == null) Text("スレッドが見つかりません")
    val currentYear = ThreadInfoDerivedCalculator.currentDisplayYear()
    ThreadRows(page.entries, { it.subject.key }, scroll, Modifier.testTag("thread-list")) { thread ->
        val subject = thread.subject
        val metadata = if (ThreadInfoDerivedCalculator.showsMetadata(subject.key)) {
            ThreadRowMetadata(
                date = ThreadInfoDerivedCalculator.formatDate(thread.details.date, currentYear),
                momentum = ThreadInfoDerivedCalculator.formatMomentum(thread.details.momentum),
            )
        } else null
        ThreadRow(
            title = AnnotatedString(subject.title),
            resCount = subject.count,
            onSelect = { reader.load(subject.datUrl(page.board.url), Page.Reader(page)) },
            enabled = enabled,
            metadata = metadata,
        )
    }
}
