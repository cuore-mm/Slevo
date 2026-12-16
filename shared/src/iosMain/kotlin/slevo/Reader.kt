package slevo

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.websarva.wings.android.slevo.ui.theme.slevoColorScheme
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpTimeout
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.Foundation.NSShiftJISStringEncoding
import platform.Foundation.NSString
import platform.Foundation.create
import kotlin.io.encoding.Base64
import slevo.composeapp.BoardGrid
import slevo.composeapp.ThreadRow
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
    /** 板名またはカテゴリで絞り込み可能な板一覧。 */
    data class Boards(val entries: List<Board>, val query: String = "") : Page

    /** 選択した板のスレッド一覧と戻り先。 */
    data class Threads(val menu: Boards, val board: Board, val entries: List<Subject>) : Page

    /** URL直接入力では戻り先を持たない。 */
    data class Reader(val from: Threads? = null) : Page
}

/** 検証画面で選択可能な板と、そのカテゴリ名。 */
internal data class Board(val category: String, val name: String, val url: String)

private val boardUrl = Regex("https://[a-z0-9-]+\\.5ch\\.io/[a-zA-Z0-9_-]+/")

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
        state = state.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                state = block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                state = state.copy(loading = false, error = failure.message ?: "取得に失敗しました")
            }
        }
    }

    /** 板メニューを開き、直接入力のURLと表示中のレスを保持する。 */
    fun boards() = request {
        val entries = withContext(Dispatchers.Default) {
            catalog.menu("https://menu.5ch.io/bbsmenu.html").flatMap { category ->
                category.boards.filter { it.name.isNotEmpty() && boardUrl.matches(it.url) }
                    .map { Board(category.name, it.name, it.url) }
            }.distinctBy { it.url }
        }
        require(entries.isNotEmpty()) { "板が見つかりません" }
        state.copy(page = Page.Boards(entries), loading = false)
    }

    /** 現在の一覧と検索条件を保持して表示先を変更する。 */
    fun show(page: Page) {
        state = state.copy(page = page, error = null)
    }

    /** 選択した板のスレッドをサーバーの掲載順に開く。 */
    fun threads(menu: Page.Boards, board: Board) = request {
        val entries = withContext(Dispatchers.Default) {
            val response = catalog.subjects("${board.url}subject.txt")
            check(response is SubjectResponse.Loaded) { "取得済みのスレッド一覧がありません" }
            response.subjects.distinctBy { it.key }
        }
        require(entries.isNotEmpty()) { "スレッドが見つかりません" }
        state.copy(page = Page.Threads(menu, board, entries), loading = false)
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
fun readerController(initialUrl: String) = ComposeUIViewController {
    ReaderScreen(viewModel { ReaderViewModel(initialUrl) })
}

/** 検証アプリの画面を描画し、入力と画面遷移をViewModelへ伝える。 */
@Composable
internal fun ReaderScreen(reader: ReaderViewModel) {
    val state = reader.state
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
                    is Page.Boards -> Page.Reader()
                    is Page.Threads -> page.menu
                    is Page.Reader -> page.from
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    TextButton(
                        onClick = { if (back == null) reader.boards() else reader.show(back) },
                        enabled = !state.loading,
                    ) {
                        Text(if (back == null) boardLabels.title else "‹ 戻る")
                    }
                    Text(when (page) {
                        is Page.Boards -> boardLabels.title
                        is Page.Threads -> page.board.name
                        is Page.Reader -> "Slevo  /  DAT検証"
                    }, style = MaterialTheme.typography.titleLarge)
                }
                if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

                // --- 板一覧 ---
                if (page is Page.Boards) {
                    OutlinedTextField(
                        value = page.query,
                        onValueChange = {
                            boardScroll.requestScrollToItem(0)
                            reader.show(page.copy(query = it))
                        },
                        enabled = !state.loading,
                        singleLine = true,
                        label = { Text(boardLabels.search) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val boards = page.entries.filter {
                        it.name.contains(page.query, true) || it.category.contains(page.query, true)
                    }
                    if (boards.isEmpty()) Text(boardLabels.empty)
                    BoardGrid(
                        boards = boards,
                        name = Board::name,
                        onSelect = { board ->
                            threadScroll.requestScrollToItem(0)
                            reader.threads(page, board)
                        },
                        state = boardScroll,
                        enabled = !state.loading,
                    )
                    return@Column
                }

                // --- スレッド一覧 ---
                if (page is Page.Threads) {
                    ThreadRows(page.entries, Subject::key, threadScroll) { subject ->
                        ThreadRow(
                            title = AnnotatedString(subject.title),
                            resCount = subject.count,
                            onSelect = { reader.load(subject.datUrl(page.board.url), Page.Reader(page)) },
                            enabled = !state.loading,
                        )
                    }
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
