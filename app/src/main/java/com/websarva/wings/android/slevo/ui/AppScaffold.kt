package com.websarva.wings.android.slevo.ui

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.websarva.wings.android.slevo.ui.bottombar.MoreMenuDialog
import com.websarva.wings.android.slevo.ui.bottombar.RenderBottomBar
import com.websarva.wings.android.slevo.ui.navigation.DeepLinkHandler
import com.websarva.wings.android.slevo.ui.navigation.AppNavGraph
import com.websarva.wings.android.slevo.ui.navigation.AppRoute
import com.websarva.wings.android.slevo.ui.settings.SettingsViewModel
import com.websarva.wings.android.slevo.ui.tabs.store.TabSessionStore
import com.websarva.wings.android.slevo.ui.util.isInRoute
import com.websarva.wings.android.slevo.ui.util.isRootTabRoute
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow

/**
 * Hosts the main app scaffold and reacts to Deep Link events.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun AppScaffold(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    settingsViewModel: SettingsViewModel,
    tabSessionStore: TabSessionStore,
    pendingRestoreResultUiState: PendingRestoreResultUiState = PendingRestoreResultUiState(),
    onPendingRestoreResultDisplayed: (String) -> Unit = {},
    deepLinkUrlFlow: StateFlow<String?>,
    onDeepLinkConsumed: () -> Unit,
    onExitApp: () -> Unit = {},
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val deepLinkUrl by deepLinkUrlFlow.collectAsState()
    val hasRootBottomBar = navBackStackEntry?.destination.isRootTabRoute()
    val isBoardHomeRoute = navBackStackEntry?.destination.isInRoute(AppRoute.RouteName.BOARD_HOME)

    /* ① 共有する TopAppBarState を用意 */
    val topBarState = rememberTopAppBarState()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
    var isNavigationBottomBarHidden by remember { mutableStateOf(false) }
    var navigationBottomBarHeightPx by remember { mutableIntStateOf(0) }
    // 板ホーム以外のルートではナビゲーションバーを常に表示する。
    val shouldHideNavigationBottomBar = isBoardHomeRoute && isNavigationBottomBarHidden
    val navigationBottomBarHiddenFraction by animateFloatAsState(
        targetValue = if (shouldHideNavigationBottomBar) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "NavigationBottomBarHiddenFraction",
    )

    // 画面遷移ごとにheightOffsetと下部ナビバー非表示状態をリセット
    LaunchedEffect(navBackStackEntry?.destination?.route) {
        topBarState.heightOffset = 0f
        isNavigationBottomBarHidden = false
    }

    var showMoreMenu by remember { mutableStateOf(false) }
    val pendingRestoreSnackbarHostState = remember { SnackbarHostState() }

    PendingRestoreResultSnackbar(
        notification = pendingRestoreResultUiState.notification,
        snackbarHostState = pendingRestoreSnackbarHostState,
        onDisplayed = onPendingRestoreResultDisplayed,
    )

    DeepLinkHandler(
        deepLinkUrl = deepLinkUrl,
        navController = navController,
        tabSessionStore = tabSessionStore,
        onConsumed = onDeepLinkConsumed
    )

    Scaffold(
        // ルートは下部アプリ chrome の占有領域だけを子画面へ渡す。
        contentWindowInsets = WindowInsets(0),
        snackbarHost = {
            SnackbarHost(
                hostState = pendingRestoreSnackbarHostState,
                modifier = if (hasRootBottomBar && !shouldHideNavigationBottomBar) {
                    Modifier
                } else {
                    // ルート下部バーが表示されていない状態ではSnackbar自身がnavigation barを避ける。
                    Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
                    )
                },
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .onSizeChanged { navigationBottomBarHeightPx = it.height }
                    .graphicsLayer {
                        translationY =
                            navigationBottomBarHeightPx * navigationBottomBarHiddenFraction
                    },
            ) {
                RenderBottomBar(
                    modifier = Modifier,
                    navController = navController,
                    navBackStackEntry = navBackStackEntry,
                    onMoreClick = { showMoreMenu = true }
                )
            }
        }
    ) { innerPadding ->

        SharedTransitionLayout {
            AppNavGraph(
                appChromePadding = innerPadding,
                navController = navController,
                topBarState = topBarState,
                settingsViewModel = settingsViewModel,
                openDrawer = openDrawer,
                tabSessionStore = tabSessionStore,
                sharedTransitionScope = this,
                isNavigationBottomBarHidden = shouldHideNavigationBottomBar,
                onNavigationBottomBarHiddenChange = { isNavigationBottomBarHidden = it },
                onExitApp = onExitApp,
            )
        }
    }

    if (showMoreMenu) {
        MoreMenuDialog(
            onDismissRequest = { showMoreMenu = false },
            onHistoryClick = {
                showMoreMenu = false
                navController.navigate(AppRoute.HistoryList)
            },
            onSettingsClick = {
                showMoreMenu = false
                navController.navigate(AppRoute.SettingsHome)
            },
            onAboutClick = {
                showMoreMenu = false
                navController.navigate(AppRoute.About)
            }
        )
    }
}
