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
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.websarva.wings.android.slevo.ui.theme.slevoDarkColorScheme
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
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

/** iOSの画面履歴で管理する閲覧ルート。 */
@Serializable
private sealed interface BrowseRoute : NavKey

/** サービス一覧を表示するルート。 */
@Serializable
private data object ServicesRoute : BrowseRoute

/** カテゴリ一覧を表示するルート。 */
@Serializable
private data object CategoriesRoute : BrowseRoute

/** 指定した位置のカテゴリに属する板一覧を表示するルート。 */
@Serializable
private data class BoardsRoute(val categoryIndex: Int) : BrowseRoute

/** iOSの非JVM環境でも戻るスタックを復元できるよう、BrowseRouteの子クラスを登録する。 */
private val iosBrowseNavigationConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(ServicesRoute::class, ServicesRoute.serializer())
            subclass(CategoriesRoute::class, CategoriesRoute.serializer())
            subclass(BoardsRoute::class, BoardsRoute.serializer())
        }
    }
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
 * 画面履歴はNavigation 3のバックスタック、スクロール位置はアプリ起動中のメモリに保持する。
 * 再起動後の復元と、板を選んだ先のスレ一覧は後続の単位で接続する。
 */
@Composable
internal fun IosBrowsingApp(fetchMenu: suspend () -> List<MenuCategory>) {
    // --- UI state and back stack ---
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf<List<MenuCategory>?>(null) }
    val serviceState = remember { MutableStateFlow(ServiceListUiState(isLoading = true)) }
    val backStack = rememberNavBackStack(iosBrowseNavigationConfig, ServicesRoute)
    val serviceScroll = rememberLazyListState()
    val categoryScroll = rememberLazyListState()
    val boardScroll = rememberLazyListState()

    // --- Menu loading ---
    /** 板メニューを取得し、サービス一覧とカテゴリ一覧の状態を更新する。 */
    suspend fun loadMenu() {
        try {
            val loadedMenu = fetchMenu().filter { it.boards.isNotEmpty() }
            menu = loadedMenu
            serviceState.update {
                it.copy(
                    services = listOf(
                        ServiceListItem(
                            key = "5ch.io",
                            name = "5ch.io",
                            boardCount = loadedMenu.sumOf { category -> category.boards.size },
                        ),
                    ),
                    errorMessage = null,
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            serviceState.update {
                it.copy(errorMessage = failure.message ?: "取得に失敗しました")
            }
        } finally {
            serviceState.update { it.copy(isLoading = false) }
        }
    }

    /** 取得失敗後に板メニューを再取得する。 */
    fun retry() {
        if (serviceState.value.isLoading) return
        serviceState.update { it.copy(isLoading = true, errorMessage = null) }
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
    /** 前の画面があればバックスタックから1つ戻る。 */
    val popBackStack: () -> Unit = {
        if (backStack.size > 1) backStack.removeLastOrNull()
    }

    // --- Navigation entries ---
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) slevoDarkColorScheme() else slevoLightColorScheme()) {
        NavDisplay(
            backStack = backStack,
            onBack = popBackStack,
            modifier = Modifier.fillMaxSize(),
            entryProvider = entryProvider {
                entry<ServicesRoute> {
                    val serviceUiState by serviceState.collectAsState()
                    val boardTitle = stringResource(Res.string.board_list)
                    ServiceListScreen(
                        state = serviceUiState.copy(title = boardTitle),
                        onServiceClick = { backStack.add(CategoriesRoute) },
                        onRetry = ::retry,
                        modifier = Modifier.fillMaxSize(),
                        listState = serviceScroll,
                    )
                }
                entry<CategoriesRoute> {
                    val state by categoryController.state.collectAsState()
                    CategoryListScreen(
                        state = state,
                        onEvent = categoryController::onEvent,
                        onCategoryClick = { item ->
                        // カテゴリ項目のキーに含まれるメニュー上の位置を優先し、無ければ名前で補う。
                        val index = item.key.substringBefore(':').toIntOrNull()
                        val categoryIndex = index?.takeIf { it in visibleMenu.indices }
                            ?: visibleMenu.indexOfFirst { it.name == item.name }
                        if (categoryIndex >= 0) {
                            backStack.add(BoardsRoute(categoryIndex))
                        }
                    },
                        onBack = popBackStack,
                        modifier = Modifier.fillMaxSize(),
                        listState = categoryScroll,
                    )
                }
                entry<BoardsRoute> { route ->
                    val category = visibleMenu.getOrNull(route.categoryIndex)
                    if (category != null) {
                        val boardController = remember(category) {
                            BoardListController(
                                repository = BoardListRepository { category.boards.toBoardListItems() },
                                scope = scope,
                                title = "5ch.io > ${category.name}",
                            )
                        }
                        val state by boardController.state.collectAsState()
                        BoardListScreen(
                            state = state,
                            onEvent = boardController::onEvent,
                            onBoardClick = {},
                            onBack = popBackStack,
                            modifier = Modifier.fillMaxSize(),
                            listState = boardScroll,
                        )
                    }
                }
            },
        )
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
