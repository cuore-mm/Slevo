package slevo

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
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

/** 検証するURLと直近の読み込み結果。空欄のときはサンプルを表示する。 */
private data class ReaderUiState(
    val url: String,
    val thread: DatThread? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val result: String = "",
)

/** 検証画面の寿命に合わせて通信とDATの解析を管理する。 */
private class ReaderViewModel(initialUrl: String) : ViewModel() {
    private var snapshot: DatSnapshot? = null
    private val client = HttpClient(Darwin) {
        install(HttpTimeout) { requestTimeoutMillis = 20_000 }
    }
    var state by mutableStateOf(ReaderUiState(initialUrl))
        private set

    init {
        load()
    }

    /** URLの変更時に以前の取得結果をクリアする。 */
    fun edit(url: String) {
        snapshot = null
        state = ReaderUiState(url)
    }

    /** サンプルとネットワーク応答を同じ経路で変換して一覧に反映する。 */
    fun load() {
        val url = state.url.trim()
        state = state.copy(url = url, loading = true, error = null)
        viewModelScope.launch {
            try {
                val next = if (url.isEmpty()) null else client.fetchDat(url, snapshot)
                val bytes = next?.bytes ?: Base64.decode(SAMPLE)
                val thread = withContext(Dispatchers.Default) { parseDat(bytes.decodeDat()) }
                val result = when {
                    next == null -> "サンプル"
                    snapshot?.bytes?.contentEquals(bytes) == true -> "変更なし"
                    else -> "${bytes.size} bytes"
                }
                snapshot = next
                state = ReaderUiState(url, thread, result = result)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                state = state.copy(loading = false, error = failure.message ?: "取得に失敗しました")
            }
        }
    }

    override fun onCleared() = client.close()
}

/** iOSの起動時に検証用のレス一覧を作成する。 */
fun readerController(initialUrl: String) = ComposeUIViewController {
    val reader = viewModel { ReaderViewModel(initialUrl) }
    val state = reader.state
    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            // --- 取得先と読み込み状態 ---
            Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal = 18.dp)) {
                Text("Slevo  /  DAT検証", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(
                    value = state.url,
                    onValueChange = reader::edit,
                    enabled = !state.loading,
                    singleLine = true,
                    label = { Text("DATのURL（空欄でサンプル）") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = reader::load, enabled = !state.loading) {
                    Text(when {
                        state.url.isBlank() -> "サンプルを表示"
                        state.thread != null -> "更新"
                        else -> "DATを取得"
                    })
                }
                if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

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
