package slevo.composeapp

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import slevo.composeapp.category.CategoryListController
import slevo.composeapp.category.CategoryListScreen
import slevo.composeapp.category.RemoteCategoryListRepository

/** iOSの画面履歴で管理する閲覧ルート。 */
@Serializable
private data object CategoryListRoute : NavKey

/** iOSの非JVM環境でも画面履歴を復元できるよう、ルートクラスを明示登録する。 */
private val iosNavigationConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(CategoryListRoute::class, CategoryListRoute.serializer())
        }
    }
}

/** 固定の5ch.io板メニューを取得し、Navigation 3でカテゴリ一覧を表示するiOSの画面ホスト。 */
@Composable
private fun CategoryListHost() {
    // --- Client and controller ---
    val scope = rememberCoroutineScope()
    val client = remember {
        HttpClient(Darwin) {
            install(HttpTimeout) { requestTimeoutMillis = 20_000 }
        }
    }
    DisposableEffect(client) {
        onDispose { client.close() }
    }
    val repository = remember(client) { RemoteCategoryListRepository(client) }
    val controller = remember(repository) {
        CategoryListController(
            scope = scope,
            title = "5ch.io",
        )
    }
    LaunchedEffect(controller, repository) {
        controller.load(repository)
    }
    val state by controller.state.collectAsState()

    // --- Navigation ---
    val backStack = rememberNavBackStack(iosNavigationConfig, CategoryListRoute)

    // --- Screen content ---
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) slevoDarkColorScheme() else slevoLightColorScheme(),
    ) {
        NavDisplay(
            backStack = backStack,
            onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
            modifier = Modifier.fillMaxSize(),
            entryProvider = entryProvider {
                entry<CategoryListRoute> {
                    CategoryListScreen(
                        state = state,
                        onCategoryClick = {
                            // TODO(kmp): 単位2で板一覧へのNavigation 3遷移を接続する。
                        },
                        onBack = null,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            },
        )
    }
}

/** iOSアプリの起動時に、実際の板メニューを使う製品用の共有画面ホストを返す。 */
fun mainViewController() = ComposeUIViewController {
    CategoryListHost()
}
