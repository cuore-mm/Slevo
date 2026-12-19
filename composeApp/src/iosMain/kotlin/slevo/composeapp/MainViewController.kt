package slevo.composeapp

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeUIViewController
import com.websarva.wings.android.slevo.ui.theme.slevoDarkColorScheme
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import slevo.BoardCatalog
import slevo.MenuCategory
import slevo.board.BoardListRepository
import slevo.board.toBoardListItems
import slevo.category.CategoryListRepository
import slevo.category.toCategoryListItems
import slevo.composeapp.board.BoardListController
import slevo.composeapp.board.BoardListScreen
import slevo.composeapp.category.CategoryListController
import slevo.composeapp.category.CategoryListScreen
import slevo.composeapp.generated.resources.Res
import slevo.composeapp.generated.resources.board_list
import slevo.composeapp.service.ServiceListScreen
import slevo.composeapp.service.ServiceListUiState
import slevo.decodeDat
import slevo.service.ServiceListItem

/** iOSの画面履歴で表示する閲覧ページ。 */
private sealed interface BrowsePage {
    data object Services : BrowsePage
    data object Categories : BrowsePage
    data object Boards : BrowsePage
}

/** 実際の5ch板メニューを取得して画面用のカテゴリ一覧へ渡す。 */
internal class RemoteBoardMenu(
    private val client: HttpClient,
) {
    /** 板メニューを板メニューの掲載順で取得する。 */
    suspend fun load(): List<MenuCategory> =
        BoardCatalog(client) { bytes -> bytes.decodeDat() }.menu(MENU_URL)

    private companion object {
        const val MENU_URL = "https://menu.5ch.io/bbsmenu.html"
    }
}

/**
 * サービス一覧からカテゴリ一覧、板一覧へ進み、戻る操作で元の一覧を復元するiOSの画面ホスト。
 *
 * 画面履歴とスクロール位置はアプリ起動中のメモリに保持する。板を選んだ先のスレ一覧は次の単位で接続する。
 */
@Composable
internal fun IosBrowsingApp(fetchMenu: suspend () -> List<MenuCategory>) {
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf<List<MenuCategory>?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableStateOf<BrowsePage>(BrowsePage.Services) }
    var selectedCategory by remember { mutableStateOf<MenuCategory?>(null) }
    val serviceScroll = rememberLazyListState()
    val categoryScroll = rememberLazyListState()
    val boardScroll = rememberLazyListState()

    suspend fun loadMenu() {
        try {
            menu = fetchMenu().filter { it.boards.isNotEmpty() }
            errorMessage = null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            errorMessage = failure.message ?: "取得に失敗しました"
        } finally {
            isLoading = false
        }
    }

    fun retry() {
        if (isLoading) return
        isLoading = true
        errorMessage = null
        scope.launch { loadMenu() }
    }

    LaunchedEffect(Unit) {
        loadMenu()
    }

    val visibleMenu = menu.orEmpty()
    val categoryController = remember(visibleMenu) {
        CategoryListController(
            repository = CategoryListRepository { visibleMenu.toCategoryListItems() },
            scope = scope,
            title = "5ch.io",
        )
    }
    val boardController = remember(selectedCategory) {
        selectedCategory?.let { category ->
            BoardListController(
                repository = BoardListRepository { category.boards.toBoardListItems() },
                scope = scope,
                title = "5ch.io > ${category.name}",
            )
        }
    }

    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) slevoDarkColorScheme() else slevoLightColorScheme()) {
        when (page) {
            BrowsePage.Services -> {
                val boardTitle = stringResource(Res.string.board_list)
                ServiceListScreen(
                    state = ServiceListUiState(
                        title = boardTitle,
                        services = if (menu != null) {
                            listOf(ServiceListItem("5ch.io", "5ch.io", visibleMenu.sumOf { it.boards.size }))
                        } else {
                            emptyList()
                        },
                        isLoading = isLoading,
                        errorMessage = errorMessage,
                    ),
                    onServiceClick = { page = BrowsePage.Categories },
                    onRetry = ::retry,
                    modifier = Modifier.fillMaxSize(),
                    listState = serviceScroll,
                )
            }
            BrowsePage.Categories -> {
                val state by categoryController.state.collectAsState()
                CategoryListScreen(
                    state = state,
                    onEvent = categoryController::onEvent,
                    onCategoryClick = { item ->
                        val index = item.key.substringBefore(':').toIntOrNull()
                        val category = index?.let { visibleMenu.getOrNull(it) }
                            ?: visibleMenu.firstOrNull { it.name == item.name }
                        if (category != null) {
                            selectedCategory = category
                            page = BrowsePage.Boards
                        }
                    },
                    onBack = { page = BrowsePage.Services },
                    modifier = Modifier.fillMaxSize(),
                    listState = categoryScroll,
                )
            }
            BrowsePage.Boards -> {
                if (boardController != null) {
                    val state by boardController.state.collectAsState()
                    BoardListScreen(
                        state = state,
                        onEvent = boardController::onEvent,
                        onBoardClick = {},
                        onBack = { page = BrowsePage.Categories },
                        modifier = Modifier.fillMaxSize(),
                        listState = boardScroll,
                    )
                }
            }
        }
    }
}

/** iOSアプリの起動時に、実際の板メニューを使う製品用の画面ホストを作る。 */
fun mainViewController() = ComposeUIViewController {
    val client = remember {
        HttpClient(Darwin) {
            install(HttpTimeout) { requestTimeoutMillis = 20_000 }
        }
    }
    DisposableEffect(client) {
        onDispose { client.close() }
    }
    val source = remember(client) { RemoteBoardMenu(client) }
    IosBrowsingApp(fetchMenu = source::load)
}
