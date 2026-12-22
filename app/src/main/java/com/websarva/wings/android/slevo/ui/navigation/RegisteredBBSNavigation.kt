package com.websarva.wings.android.slevo.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.websarva.wings.android.slevo.ui.bbslist.board.BbsBoardViewModel
import com.websarva.wings.android.slevo.ui.bbslist.category.BoardCategoryListViewModel
import com.websarva.wings.android.slevo.ui.bbslist.service.ServiceListViewModel
import com.websarva.wings.android.slevo.ui.tabs.store.TabSessionStore
import com.websarva.wings.android.slevo.ui.util.isInRoute
import kotlinx.coroutines.launch
import slevo.composeapp.boardlist.BoardListScreen
import slevo.composeapp.category.CategoryListScreen
import slevo.composeapp.service.ServiceListScaffold

/** 登録済みサービス、カテゴリ、板一覧のナビゲーション先を構成する。 */
fun NavGraphBuilder.addRegisteredBBSNavigation(
    appChromePadding: PaddingValues,
    navController: NavHostController,
    tabSessionStore: TabSessionStore,
) {
    navigation<AppRoute.BbsServiceGroup>(
        startDestination = AppRoute.ServiceList,
        enterTransition = {
            if (initialState.destination.isInRoute(
                    AppRoute.RouteName.TABS,
                    AppRoute.RouteName.BOOKMARK_LIST
                )
            ) {
                EnterTransition.None
            } else {
                defaultEnterTransition()
            }
        },
        exitTransition = {
            if (targetState.destination.isInRoute(
                    AppRoute.RouteName.TABS,
                    AppRoute.RouteName.BOOKMARK_LIST
                )
            ) {
                ExitTransition.None
            } else {
                defaultExitTransition()
            }
        },
        popEnterTransition = {
            if (initialState.destination.isInRoute(
                    AppRoute.RouteName.TABS,
                    AppRoute.RouteName.BOOKMARK_LIST
                )
            ) {
                EnterTransition.None
            } else {
                defaultPopEnterTransition()
            }
        },
        popExitTransition = {
            if (targetState.destination.isInRoute(
                    AppRoute.RouteName.TABS,
                    AppRoute.RouteName.BOOKMARK_LIST
                )
            ) {
                ExitTransition.None
            } else {
                defaultPopExitTransition()
            }
        }
    ) {
        //掲示板一覧
        composable<AppRoute.ServiceList>(
            exitTransition = {
                if (targetState.destination.isInRoute(
                        AppRoute.RouteName.BOARD_CATEGORY_LIST,
                        AppRoute.RouteName.BOARD_LIST_BY_CATEGORY
                    )
                ) {
                    defaultExitTransition()
                } else {
                    null
                }
            },
            popEnterTransition = {
                if (initialState.destination.isInRoute(
                        AppRoute.RouteName.BOARD_CATEGORY_LIST,
                        AppRoute.RouteName.BOARD_LIST_BY_CATEGORY
                    )
                ) {
                    defaultPopEnterTransition()
                } else {
                    null
                }
            }
        ) {
            val viewModel: ServiceListViewModel = hiltViewModel()
            val uiState by viewModel.state.collectAsState()

            ServiceListScaffold(
                state = uiState,
                onServiceClick = { service ->
                    val serviceId = viewModel.serviceIdFor(service.key)
                    if (serviceId != null) {
                        if (viewModel.menuUrlFor(service.key) != null) {
                            navController.navigate(
                                AppRoute.BoardCategoryList(
                                    serviceId = serviceId,
                                    serviceName = service.name
                                )
                            ) {
                                launchSingleTop = true
                            }
                        } else {
                            navController.navigate(
                                AppRoute.BoardListByCategory(
                                    serviceId = serviceId,
                                    categoryId = 0L,
                                    serviceName = service.name,
                                    categoryName = ""
                                )
                            ) {
                                launchSingleTop = true
                            }
                        }
                    }
                },
                onServiceLongClick = { service ->
                    if (!viewModel.state.value.selectMode) {
                        viewModel.toggleSelectMode(true)
                    }
                    viewModel.toggleSelect(service.key)
                },
                onExitSelection = { viewModel.toggleSelectMode(false) },
                onAddClick = { viewModel.toggleAddDialog(true) },
                onUrlChange = viewModel::updateEnteredUrl,
                onAddConfirm = {
                    viewModel.addOrUpdateService(uiState.enteredUrl)
                    viewModel.onAddConfirmed()
                },
                onAddDismiss = { viewModel.toggleAddDialog(false) },
                onDeleteConfirm = { viewModel.removeSelectedServices() },
                onDeleteDismiss = { viewModel.toggleDeleteDialog(false) },
                modifier = Modifier.fillMaxSize(),
                contentPadding = appChromePadding,
            )

            // selectMode が true の間は「戻る」をキャッチして解除だけ行う
            BackHandler(enabled = uiState.selectMode) {
                viewModel.toggleSelectMode(false)
            }
        }
        //カテゴリ一覧
        composable<AppRoute.BoardCategoryList>(
            enterTransition = { defaultEnterTransition() },
            exitTransition = { defaultExitTransition() },
            popEnterTransition = { defaultPopEnterTransition() },
            popExitTransition = { defaultPopExitTransition() }
        ) {
            val viewModel: BoardCategoryListViewModel = hiltViewModel(it)
            val uiState by viewModel.state.collectAsState()

            CategoryListScreen(
                state = uiState,
                onCategoryClick = { category ->
                    category.key.toLongOrNull()?.let { categoryId ->
                        navController.navigate(
                            AppRoute.BoardListByCategory(
                                serviceId = viewModel.serviceId,
                                categoryId = categoryId,
                                serviceName = viewModel.serviceName,
                                categoryName = category.name,
                            )
                        ) {
                            launchSingleTop = true
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
                onBack = { navController.popBackStack() },
                contentPadding = appChromePadding,
            )
        }
        //カテゴリ -> 板一覧
        composable<AppRoute.BoardListByCategory>(
            enterTransition = { defaultEnterTransition() },
            exitTransition = { defaultExitTransition() },
            popEnterTransition = { defaultPopEnterTransition() },
            popExitTransition = { defaultPopExitTransition() }
        ) {
            val viewModel: BbsBoardViewModel = hiltViewModel()
            val uiState by viewModel.state.collectAsState()
            val coroutineScope = rememberCoroutineScope()

            BoardListScreen(
                state = uiState,
                onBoardClick = { board ->
                    val boardId = board.key.toLongOrNull() ?: return@BoardListScreen
                    coroutineScope.launch {
                        val route = tabSessionStore.normalizeBoardRouteForNavigation(
                            AppRoute.Board(
                                boardId = boardId,
                                boardName = board.name,
                                boardUrl = board.url
                            )
                        )
                        tabSessionStore.registerAndSelectBoardRoute(route)
                        navController.navigateToBoardScreen(route) {
                            popUpTo(route) {
                                inclusive = false
                                saveState = true
                            }
                            restoreState = true
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
                onBack = { navController.popBackStack() },
                contentPadding = appChromePadding,
            )
        }
    }
}
