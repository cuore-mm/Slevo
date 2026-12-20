package com.websarva.wings.android.slevo.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.websarva.wings.android.slevo.ui.bbslist.service.AddBbsDialog
import com.websarva.wings.android.slevo.ui.bbslist.service.DeleteBbsDialog
import com.websarva.wings.android.slevo.ui.bbslist.service.ServiceListViewModel
import com.websarva.wings.android.slevo.ui.bbslist.service.toServiceListItem
import com.websarva.wings.android.slevo.ui.tabs.store.TabSessionStore
import com.websarva.wings.android.slevo.ui.util.isInRoute
import kotlinx.coroutines.launch
import slevo.composeapp.boardlist.BoardListScreen
import slevo.composeapp.category.CategoryListScreen
import slevo.composeapp.service.ServiceListScreen
import slevo.composeapp.service.ServiceListUiState as SharedServiceListUiState

/** 登録済みサービス、カテゴリ、板一覧のナビゲーション先を構成する。 */
@OptIn(ExperimentalMaterial3Api::class)
fun NavGraphBuilder.addRegisteredBBSNavigation(
    appChromePadding: PaddingValues,
    navController: NavHostController,
    openDrawer: () -> Unit,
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
            val uiState by viewModel.uiState.collectAsState()

            ServiceListScreen(
                state = SharedServiceListUiState(
                    services = uiState.services.map { it.toServiceListItem() },
                    isLoading = uiState.isLoading,
                    errorMessage = uiState.errorMessage,
                    selectionMode = uiState.selectMode,
                    selectedKeys = uiState.selected.map { it.toString() }.toSet(),
                ),
                onServiceClick = { item ->
                    uiState.services.firstOrNull { it.serviceId.toString() == item.key }?.let { service ->
                        if (service.menuUrl != null) {
                            navController.navigate(
                                AppRoute.BoardCategoryList(
                                    serviceId = service.serviceId,
                                    serviceName = service.name,
                                )
                            ) {
                                launchSingleTop = true
                            }
                        } else {
                            navController.navigate(
                                AppRoute.BoardListByCategory(
                                    serviceId = service.serviceId,
                                    categoryId = 0L,
                                    serviceName = service.name,
                                    categoryName = "",
                                )
                            ) {
                                launchSingleTop = true
                            }
                        }
                    }
                },
                onServiceLongClick = { item ->
                    item.key.toLongOrNull()?.let { serviceId ->
                        viewModel.toggleSelectMode(true)
                        viewModel.toggleSelect(serviceId)
                    }
                },
                onSelectionToggle = { item ->
                    item.key.toLongOrNull()?.let(viewModel::toggleSelect)
                },
                onExitSelection = { viewModel.toggleSelectMode(false) },
                onAddClick = { viewModel.toggleAddDialog(true) },
                onRetry = viewModel::loadServiceInfo,
                modifier = Modifier.fillMaxSize(),
                contentPadding = appChromePadding,
            )

            if (uiState.showAddDialog) {
                AddBbsDialog(
                    onDismissRequest = { viewModel.toggleAddDialog(false) },
                    enteredUrl = uiState.enteredUrl,
                    onUrlChange = { viewModel.updateEnteredUrl(it) },
                    onCancel = { viewModel.toggleAddDialog(false) },
                    onAdd = {
                        viewModel.addOrUpdateService(uiState.enteredUrl)
                        viewModel.toggleAddDialog(false)
                        viewModel.updateEnteredUrl("")
                    }
                )
            }

            if (uiState.showDeleteDialog) {
                DeleteBbsDialog(
                    onDismissRequest = { viewModel.toggleDeleteDialog(false) },
                    onDelete = {
                        viewModel.removeSelectedServices()
                        viewModel.toggleDeleteDialog(false)
                    },
                    selectedCount = uiState.selected.size
                )
            }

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
                onEvent = viewModel::onEvent,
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
                onBack = { navController.popBackStack() },
                modifier = Modifier.fillMaxSize(),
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
                onEvent = viewModel::onEvent,
                onBoardClick = { board ->
                    coroutineScope.launch {
                        val boardId = board.key.toLongOrNull() ?: return@launch
                        val route = tabSessionStore.normalizeBoardRouteForNavigation(
                            AppRoute.Board(
                                boardId = boardId,
                                boardName = board.name,
                                boardUrl = board.url,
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
                onBack = { navController.popBackStack() },
                modifier = Modifier.fillMaxSize(),
                contentPadding = appChromePadding,
            )
        }
    }
}
