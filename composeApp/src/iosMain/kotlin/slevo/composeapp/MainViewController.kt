package slevo.composeapp

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeUIViewController
import com.websarva.wings.android.slevo.ui.theme.slevoDarkColorScheme
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpTimeout
import slevo.BoardCatalog
import slevo.category.CategoryListRepository
import slevo.category.toCategoryListItems
import slevo.composeapp.category.CategoryListController
import slevo.composeapp.category.CategoryListScreen
import slevo.decodeDat

/** 実際の5ch板メニューを取得し、カテゴリ一覧の表示モデルへ変換するiOS実装。 */
internal class RemoteCategoryListRepository(
    private val client: HttpClient,
) : CategoryListRepository {
    /** 板メニューを取得し、空でないカテゴリだけを掲載順で返す。 */
    override suspend fun loadCategories() =
        BoardCatalog(client) { bytes -> bytes.decodeDat() }
            .menu(MENU_URL)
            .toCategoryListItems()

    private companion object {
        const val MENU_URL = "https://menu.5ch.io/bbsmenu.html"
    }
}

/** カテゴリ一覧の取得と画面状態を組み立てる。 */
@Composable
private fun CategoryListHost() {
    val scope = rememberCoroutineScope()
    val client = remember {
        HttpClient(Darwin) {
            install(HttpTimeout) { requestTimeoutMillis = 20_000 }
        }
    }
    DisposableEffect(client) {
        onDispose { client.close() }
    }
    val controller = remember(client) {
        CategoryListController(
            repository = RemoteCategoryListRepository(client),
            scope = scope,
            title = "5ch.io",
        )
    }
    val state by controller.state.collectAsState()
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) slevoDarkColorScheme() else slevoLightColorScheme()) {
        CategoryListScreen(
            state = state,
            onEvent = controller::onEvent,
            onCategoryClick = {},
            onBack = null,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** iOSアプリの起動時に、検証用ではなく製品用のカテゴリ一覧画面を作る。 */
fun mainViewController() = ComposeUIViewController {
    CategoryListHost()
}
