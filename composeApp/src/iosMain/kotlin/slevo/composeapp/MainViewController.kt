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
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import slevo.board.BoardListRepository
import slevo.board.toBoardListItems
import slevo.category.CategoryListRepository
import slevo.category.toCategoryListItems
import slevo.composeapp.boardlist.BoardListController
import slevo.composeapp.boardlist.BoardListScreen
import slevo.composeapp.category.CategoryListController
import slevo.composeapp.category.CategoryListScreen
import slevo.composeapp.category.RemoteCategoryListRepository
import slevo.composeapp.service.ServiceListController
import slevo.composeapp.service.ServiceListScaffold
import slevo.composeapp.service.ServiceListUiState
import slevo.menu.MenuCategory
import slevo.service.ServiceListItem

/** iOSの画面履歴で管理するサービス一覧ルート。 */
@Serializable
private data object ServiceListRoute : NavKey

/** iOSの画面履歴で管理するカテゴリ一覧ルート。 */
@Serializable
private data object CategoryListRoute : NavKey

/** iOSの画面履歴で管理する板一覧ルート。 */
@Serializable
private data class BoardListRoute(val categoryIndex: Int) : NavKey

/** iOSの非JVM環境でも画面履歴を復元できるよう、ルートクラスを明示登録する。 */
private val iosNavigationConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(ServiceListRoute::class, ServiceListRoute.serializer())
            subclass(CategoryListRoute::class, CategoryListRoute.serializer())
            subclass(BoardListRoute::class, BoardListRoute.serializer())
        }
    }
}

/**
 * サービス一覧からカテゴリ一覧、板一覧へ進み、戻る操作で元の一覧を復元するiOSの画面ホスト。
 *
 * 固定の `5ch.io` を開始サービスとし、取得した板メニューをカテゴリ・板一覧で共有する。
 */
@Composable
internal fun IosBrowsingApp(loadMenu: suspend () -> List<MenuCategory>) {
    // --- Client state and controllers ---
    val scope = rememberCoroutineScope()
    val menuState = remember { mutableStateOf<List<MenuCategory>?>(null) }
    val serviceController = remember {
        ServiceListController(
            initialState = ServiceListUiState(
                services = listOf(ServiceListItem("5ch.io", "5ch.io", 0)),
            ),
        )
    }
    val categoryController = remember {
        CategoryListController(
            scope = scope,
            title = "5ch.io",
        )
    }
    val serviceScroll = rememberLazyListState()
    val categoryScroll = rememberLazyListState()
    val boardScroll = rememberLazyListState()

    // --- Navigation ---
    val backStack = rememberNavBackStack(iosNavigationConfig, ServiceListRoute)
    val popBackStack: () -> Unit = {
        if (backStack.size > 1) backStack.removeLastOrNull()
    }

    // --- Menu loading ---
    LaunchedEffect(Unit) {
        serviceController.onLoadStarted()
        try {
            val loadedMenu = loadMenu().filter { it.boards.isNotEmpty() }
            menuState.value = loadedMenu
            serviceController.onServicesLoaded(
                listOf(
                    ServiceListItem(
                        key = "5ch.io",
                        name = "5ch.io",
                        boardCount = loadedMenu.sumOf { it.boards.size },
                    ),
                ),
            )
            categoryController.load(CategoryListRepository { loadedMenu.toCategoryListItems() })
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            val message = failure.message ?: "取得に失敗しました"
            serviceController.onLoadFailed(message)
            categoryController.onLoadFailed(message)
        }
    }

    // --- Screen content ---
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) slevoDarkColorScheme() else slevoLightColorScheme(),
    ) {
        NavDisplay(
            backStack = backStack,
            onBack = popBackStack,
            modifier = Modifier.fillMaxSize(),
            entryProvider = entryProvider {
                entry<ServiceListRoute> {
                    val serviceState by serviceController.state.collectAsState()
                    ServiceListScaffold(
                        state = serviceState,
                        onServiceClick = { backStack.add(CategoryListRoute) },
                        onServiceLongClick = { service ->
                            val wasSelectionMode = serviceController.state.value.selectMode
                            serviceController.toggleSelectMode(true)
                            serviceController.toggleSelect(service.key)
                            if (!wasSelectionMode) {
                                serviceController.toggleDeleteDialog(true)
                            }
                        },
                        onExitSelection = { serviceController.toggleSelectMode(false) },
                        onAddClick = { serviceController.toggleAddDialog(true) },
                        onUrlChange = serviceController::updateEnteredUrl,
                        onAddConfirm = {
                            // TODO(kmp): iOSのサービス追加・永続化を接続する。
                            serviceController.onAddConfirmed()
                        },
                        onAddDismiss = { serviceController.toggleAddDialog(false) },
                        onDeleteConfirm = {
                            // TODO(kmp): iOSの選択サービス削除・永続化を接続する。
                            serviceController.onDeleteConfirmed()
                        },
                        onDeleteDismiss = { serviceController.toggleDeleteDialog(false) },
                        modifier = Modifier.fillMaxSize(),
                        listState = serviceScroll,
                    )
                }
                entry<CategoryListRoute> {
                    val categoryState by categoryController.state.collectAsState()
                    val menu = menuState.value.orEmpty()
                    CategoryListScreen(
                        state = categoryState,
                        onCategoryClick = { category ->
                            val index = category.key.substringBefore(':').toIntOrNull()
                            if (index != null && index in menu.indices) {
                                backStack.add(BoardListRoute(index))
                            }
                        },
                        onBack = popBackStack,
                        modifier = Modifier.fillMaxSize(),
                        listState = categoryScroll,
                    )
                }
                entry<BoardListRoute> { route ->
                    val category = menuState.value.orEmpty().getOrNull(route.categoryIndex)
                    if (category != null) {
                        val boardController = remember(category) {
                            BoardListController(
                                scope = scope,
                                title = "5ch.io > ${category.name}",
                            )
                        }
                        LaunchedEffect(boardController, category) {
                            boardController.load(
                                BoardListRepository { category.boards.toBoardListItems() }
                            )
                        }
                        val boardState by boardController.state.collectAsState()
                        BoardListScreen(
                            state = boardState,
                            onBoardClick = {
                                // TODO(kmp): 単位3で板画面へのNavigation 3遷移を接続する。
                            },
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

/** iOSアプリの起動時に、実際の板メニューを使う製品用の画面ホストを返す。 */
fun mainViewController() = ComposeUIViewController {
    val client = remember {
        HttpClient(Darwin) {
            install(HttpTimeout) { requestTimeoutMillis = 20_000 }
        }
    }
    DisposableEffect(client) {
        onDispose { client.close() }
    }
    val repository = remember(client) { RemoteCategoryListRepository(client) }
    IosBrowsingApp(loadMenu = repository::loadMenu)
}
