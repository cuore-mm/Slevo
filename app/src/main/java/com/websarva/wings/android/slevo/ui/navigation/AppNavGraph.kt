package com.websarva.wings.android.slevo.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import androidx.hilt.navigation.compose.hiltViewModel
import com.websarva.wings.android.slevo.ui.about.AboutScreen
import com.websarva.wings.android.slevo.ui.about.AboutViewModel
import com.websarva.wings.android.slevo.ui.about.OpenSourceLicenseScreen
import com.websarva.wings.android.slevo.ui.board.screen.BoardHomeScreen
import com.websarva.wings.android.slevo.ui.board.screen.BoardRouteChromeContainer
import com.websarva.wings.android.slevo.ui.board.screen.BoardScaffold
import com.websarva.wings.android.slevo.ui.bookmarklist.BookmarkListScaffold
import com.websarva.wings.android.slevo.ui.history.HistoryListScaffold
import com.websarva.wings.android.slevo.ui.settings.SettingsViewModel
import com.websarva.wings.android.slevo.ui.tabs.TabsScaffold
import com.websarva.wings.android.slevo.ui.tabs.store.TabSessionStore
import com.websarva.wings.android.slevo.ui.thread.screen.ThreadScaffold
import com.websarva.wings.android.slevo.ui.util.isInRoute
import com.websarva.wings.android.slevo.ui.util.isRootTabRoute
import com.websarva.wings.android.slevo.ui.viewer.ImageViewerScreen
import kotlinx.serialization.Serializable
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * アプリのナビゲーション先を構成し、ルート下部 chrome の占有領域を対象画面へ渡す。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun AppNavGraph(
    appChromePadding: PaddingValues,
    navController: NavHostController,
    topBarState: TopAppBarState,
    settingsViewModel: SettingsViewModel,
    openDrawer: () -> Unit,
    tabSessionStore: TabSessionStore,
    sharedTransitionScope: SharedTransitionScope,
    onExitApp: () -> Unit = {},
) {
    NavHost(
        navController = navController,
        startDestination = AppRoute.Tabs,
    ) {
        //お気に入り一覧
        composable<AppRoute.BookmarkList>(
            enterTransition = {
                if (initialState.destination.isRootTabRoute()) {
                    EnterTransition.None
                } else {
                    defaultEnterTransition()
                }
            },
            exitTransition = {
                if (targetState.destination.isRootTabRoute()) {
                    ExitTransition.None
                } else {
                    defaultExitTransition()
                }
            },
            popEnterTransition = {
                if (initialState.destination.isRootTabRoute()) {
                    EnterTransition.None
                } else {
                    defaultPopEnterTransition()
                }
            },
            popExitTransition = {
                if (targetState.destination.isRootTabRoute()) {
                    ExitTransition.None
                } else {
                    defaultPopExitTransition()
                }
            }
        ) {
            BookmarkListScaffold(
                appChromePadding = appChromePadding,
                topBarState = topBarState,
                navController = navController,
                openDrawer = openDrawer,
                tabSessionStore = tabSessionStore
            )
        }
        //履歴一覧
        composable<AppRoute.HistoryList>(
            enterTransition = { defaultEnterTransition() },
            exitTransition = { defaultExitTransition() },
            popEnterTransition = { defaultPopEnterTransition() },
            popExitTransition = { defaultPopExitTransition() }
        ) {
            HistoryListScaffold(
                navController = navController,
                topBarState = topBarState,
                appChromePadding = appChromePadding,
                tabSessionStore = tabSessionStore
            )
        }
        //掲示板一覧
        addRegisteredBBSNavigation(
            appChromePadding = appChromePadding,
            navController = navController,
            openDrawer = openDrawer,
            tabSessionStore = tabSessionStore
        )
        //スレッド一覧
        composable<AppRoute.Board>(
            enterTransition = {
                when {
                    isThreadToBoardTransition(
                        initialState.destination.route,
                        targetState.destination.route,
                    ) -> boardThreadPopEnterTransition()
                    isBoardToThreadTransition(
                        initialState.destination.route,
                        targetState.destination.route,
                    ) -> boardThreadEnterTransition()
                    initialState.destination.isRootTabRoute() -> EnterTransition.None
                    else -> defaultEnterTransition()
                }
            },
            exitTransition = {
                when {
                    isBoardToThreadTransition(
                        initialState.destination.route,
                        targetState.destination.route,
                    ) -> boardThreadExitTransition()
                    targetState.destination.isRootTabRoute() -> ExitTransition.None
                    else -> defaultExitTransition()
                }
            },
            popEnterTransition = {
                when {
                    isThreadToBoardTransition(
                        initialState.destination.route,
                        targetState.destination.route,
                    ) -> boardThreadPopEnterTransition()
                    initialState.destination.isRootTabRoute() -> EnterTransition.None
                    else -> defaultPopEnterTransition()
                }
            },
            popExitTransition = {
                when {
                    isBoardToThreadTransition(
                        initialState.destination.route,
                        targetState.destination.route,
                    ) -> boardThreadPopExitTransition()
                    targetState.destination.isRootTabRoute() -> ExitTransition.None
                    else -> defaultPopExitTransition()
                }
            }
        ) { backStackEntry ->
            val boardRoute: AppRoute.Board = backStackEntry.toRoute()
            BoardRouteChromeContainer(appChromePadding = appChromePadding) {
                BoardScaffold(
                    boardRoute = boardRoute,
                    navController = navController,
                    tabSessionStore = tabSessionStore,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = this@composable,
                )
            }
        }
        //板ホーム画面
        composable<AppRoute.BoardHome>(
            enterTransition = {
                if (initialState.destination.isRootTabRoute()) {
                    EnterTransition.None
                } else {
                    defaultEnterTransition()
                }
            },
            exitTransition = {
                if (targetState.destination.isRootTabRoute()) {
                    ExitTransition.None
                } else {
                    defaultExitTransition()
                }
            },
            popEnterTransition = {
                if (initialState.destination.isRootTabRoute()) {
                    EnterTransition.None
                } else {
                    defaultPopEnterTransition()
                }
            },
            popExitTransition = {
                if (targetState.destination.isRootTabRoute()) {
                    ExitTransition.None
                } else {
                    defaultPopExitTransition()
                }
            }
        ) {
            BoardHomeScreen(
                appChromePadding = appChromePadding,
                navController = navController,
                tabSessionStore = tabSessionStore,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = this@composable,
            )
        }
        //スレッド画面
        composable<AppRoute.Thread>(
            enterTransition = {
                when {
                    initialState.destination.isInRoute(AppRoute.RouteName.IMAGE_VIEWER) -> null
                    isBoardToThreadTransition(
                        initialState.destination.route,
                        targetState.destination.route,
                    ) -> boardThreadEnterTransition()
                    else -> defaultEnterTransition()
                }
            },
            exitTransition = {
                // ImageViewer へ遷移するときは Nav アニメなし
                when {
                    targetState.destination.isInRoute(AppRoute.RouteName.IMAGE_VIEWER) -> null
                    isThreadToBoardTransition(
                        initialState.destination.route,
                        targetState.destination.route,
                    ) -> boardThreadPopExitTransition()
                    isBoardToThreadTransition(
                        initialState.destination.route,
                        targetState.destination.route,
                    ) -> boardThreadExitTransition()
                    else -> defaultExitTransition()
                }
            },
            popEnterTransition = {
                when {
                    initialState.destination.isInRoute(AppRoute.RouteName.IMAGE_VIEWER) -> null
                    isBoardToThreadTransition(
                        initialState.destination.route,
                        targetState.destination.route,
                    ) -> boardThreadPopEnterTransition()
                    else -> defaultPopEnterTransition()
                }
            },
            popExitTransition = {
                when {
                    targetState.destination.isInRoute(AppRoute.RouteName.IMAGE_VIEWER) -> null
                    isThreadToBoardTransition(
                        initialState.destination.route,
                        targetState.destination.route,
                    ) -> boardThreadPopExitTransition()
                    else -> defaultPopExitTransition()
                }
            }
        ) { backStackEntry ->
            val threadRoute: AppRoute.Thread = backStackEntry.toRoute()
            ThreadScaffold(
                threadRoute = threadRoute,
                navController = navController,
                tabSessionStore = tabSessionStore,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = this@composable,
            )
        }
        //タブ画面
        composable<AppRoute.Tabs>(
            enterTransition = {
                if (initialState.destination.isRootTabRoute()) {
                    EnterTransition.None
                } else {
                    defaultEnterTransition()
                }
            },
            exitTransition = {
                if (targetState.destination.isRootTabRoute()) {
                    ExitTransition.None
                } else {
                    defaultExitTransition()
                }
            },
            popEnterTransition = {
                if (initialState.destination.isRootTabRoute()) {
                    EnterTransition.None
                } else {
                    defaultPopEnterTransition()
                }
            },
            popExitTransition = {
                if (targetState.destination.isRootTabRoute()) {
                    ExitTransition.None
                } else {
                    defaultPopExitTransition()
                }
            }
        ) {
            TabsScaffold(
                appChromePadding = appChromePadding,
                tabSessionStore = tabSessionStore,
                navController = navController
            )
        }
        //設定画面
        addSettingsRoute(
            viewModel = settingsViewModel,
            navController = navController,
            onExitApp = onExitApp,
        )
        //このアプリについて
        composable<AppRoute.About>(
            enterTransition = { defaultEnterTransition() },
            exitTransition = { defaultExitTransition() },
            popEnterTransition = { defaultPopEnterTransition() },
            popExitTransition = { defaultPopExitTransition() }
        ) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val aboutViewModel: AboutViewModel = hiltViewModel()
            AboutScreen(
                onNavigateUp = { navController.navigateUp() },
                onOpenSourceLicenseClick = { navController.navigate(AppRoute.OpenSourceLicense) },
                onShareLogClick = { aboutViewModel.shareLog(context) }
            )
        }
        //オープンソースライセンス
        composable<AppRoute.OpenSourceLicense>(
            enterTransition = { defaultEnterTransition() },
            exitTransition = { defaultExitTransition() },
            popEnterTransition = { defaultPopEnterTransition() },
            popExitTransition = { defaultPopExitTransition() }
        ) {
            OpenSourceLicenseScreen(
                onNavigateUp = { navController.navigateUp() }
            )
        }
        //画像ビューア
        composable<AppRoute.ImageViewer> { backStackEntry ->
            val imageViewerRoute: AppRoute.ImageViewer = backStackEntry.toRoute()
            // URLデコード処理
            val decodedUrls = imageViewerRoute.imageUrls.map { url ->
                URLDecoder.decode(url, StandardCharsets.UTF_8.toString())
            }
            val initialIndex = if (decodedUrls.isNotEmpty()) {
                imageViewerRoute.initialIndex.coerceIn(decodedUrls.indices)
            } else {
                // Guard: URLリストが空の場合は範囲外アクセスを避ける。
                0
            }
            ImageViewerScreen(
                imageUrls = decodedUrls,
                initialIndex = initialIndex,
                transitionNamespace = imageViewerRoute.transitionNamespace,
                onNavigateUp = { navController.navigateUp() },
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = this@composable
            )
        }
    }
}

@Serializable
sealed class AppRoute {
    @Serializable
    data object BookmarkList : AppRoute()

    @Serializable
    data object HistoryList : AppRoute()

    @Serializable
    data object BbsServiceGroup : AppRoute()

    @Serializable
    data object ServiceList : AppRoute()

    @Serializable
    data class BoardCategoryList(val serviceId: Long, val serviceName: String) : AppRoute()

    @Serializable
    data class BoardListByCategory(
        val serviceId: Long,
        val categoryId: Long,
        val serviceName: String,
        val categoryName: String
    ) : AppRoute()

    @Serializable
    data class Board(
        val boardId: Long? = null, // 任意：未登録の場合は画面側で解決
        val boardName: String,
        val boardUrl: String
    ) : AppRoute()

    @Serializable
    data class Thread(
        val threadKey: String,     // 必須：スレッド識別子
        val boardUrl: String,      // 必須：板URL（datUrl導出、投稿情報のため）
        val boardName: String,     // 推奨：表示用
        val boardId: Long? = null, // 任意：未登録の場合は画面側で解決
        val threadTitle: String? = null, // 任意：未取得時はnull（読み込み後に実タイトルで更新）
        val resCount: Int = 0      // 表示用: レス数
    ) : AppRoute()

    @Serializable
    data object Settings : AppRoute()

    @Serializable
    data object SettingsHome : AppRoute()

    @Serializable
    data object SettingsGeneral : AppRoute()

    @Serializable
    data object SettingsNg : AppRoute()

    @Serializable
    data object SettingsThread : AppRoute()

    @Serializable
    data object SettingsCookie : AppRoute()

    @Serializable
    data object SettingsGesture : AppRoute()

    @Serializable
    data object SettingsBackup : AppRoute()

    @Serializable
    data object Tabs : AppRoute()

    @Serializable
    data object BoardHome : AppRoute()


    /**
     * 画像ビューアの遷移情報を保持する。
     *
     * 同一レス内の画像URL一覧と初期表示位置、shared transition 用文脈を受け取る。
     */
    @Serializable
    data class ImageViewer(
        val imageUrls: List<String>,
        val initialIndex: Int,
        val transitionNamespace: String = "",
    ) : AppRoute()

    @Serializable
    data object About : AppRoute()

    @Serializable
    data object OpenSourceLicense : AppRoute()

    data object RouteName {
        const val BOOKMARK_LIST = "BookmarkList"
        const val BBS_SERVICE_GROUP = "BbsServiceGroup"
        const val SERVICE_LIST = "ServiceList"
        const val BOARD_CATEGORY_LIST = "BoardCategoryList"
        const val BOARD_LIST_BY_CATEGORY = "BoardListByCategory"
        const val BOARD = "Board"
        const val THREAD = "Thread"
        const val SETTINGS = "Settings"
        const val SETTINGS_HOME = "SettingsHome"
        const val SETTINGS_GENERAL = "SettingsGeneral"
        const val SETTINGS_NG = "SettingsNg"
        const val SETTINGS_THREAD = "SettingsThread"
        const val SETTINGS_COOKIE = "SettingsCookie"
        const val SETTINGS_GESTURE = "SettingsGesture"
        const val SETTINGS_BACKUP = "SettingsBackup"
        const val TABS = "Tabs"
        const val BOARD_HOME = "BoardHome"
        const val HISTORY_LIST = "HistoryList"
        const val ABOUT = "About"
        const val OPEN_SOURCE_LICENSE = "OpenSourceLicense"
        const val IMAGE_VIEWER = "ImageViewer"
    }
}
