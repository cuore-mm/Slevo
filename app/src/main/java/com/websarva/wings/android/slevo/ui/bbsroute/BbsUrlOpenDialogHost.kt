package com.websarva.wings.android.slevo.ui.bbsroute

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import com.websarva.wings.android.slevo.R
import com.websarva.wings.android.slevo.ui.navigation.AppRoute
import com.websarva.wings.android.slevo.ui.navigation.showBoardScreenForTabSelection
import com.websarva.wings.android.slevo.ui.navigation.showThreadScreenForTabSelection
import com.websarva.wings.android.slevo.ui.tabs.dialog.UrlOpenDialog
import com.websarva.wings.android.slevo.ui.tabs.store.TabSessionStore
import com.websarva.wings.android.slevo.ui.util.ResolvedUrl
import com.websarva.wings.android.slevo.ui.util.resolveUrl
import kotlinx.coroutines.launch

/**
 * URL入力ダイアログと、入力されたURLの検証・画面遷移を処理する。
 *
 * ダイアログを表示するかどうかは呼び出し元の Scaffold が管理し、このホストは表示中の
 * 入力状態と検証結果だけを保持する。成功・キャンセル時は onDismissRequest を呼ぶ。
 */
@Composable
fun BbsUrlOpenDialogHost(
    currentScreenRoute: AppRoute,
    tabSessionStore: TabSessionStore,
    navController: NavHostController,
    onDismissRequest: () -> Unit,
) {
    val invalidUrlMessage = stringResource(R.string.invalid_url)
    val coroutineScope = rememberCoroutineScope()
    var urlError by rememberSaveable { mutableStateOf<String?>(null) }
    var isUrlValidating by rememberSaveable { mutableStateOf(false) }

    UrlOpenDialog(
        onDismissRequest = onDismissRequest,
        isError = urlError != null,
        errorMessage = urlError,
        isValidating = isUrlValidating,
        onValueChange = {
            if (urlError != null) urlError = null
        },
        onOpen = { url ->
            isUrlValidating = true
            val resolved = resolveUrl(url)
            if (resolved is ResolvedUrl.ItestBoard) {
                urlError = null
                coroutineScope.launch {
                    try {
                        val host = tabSessionStore.resolveBoardHost(
                            boardKey = resolved.boardKey,
                            sourceUrl = resolved.rawUrl,
                        )
                        if (host != null) {
                            val boardUrl = "https://$host/${resolved.boardKey}/"
                            val normalizedRoute =
                                tabSessionStore.normalizeBoardRouteForNavigation(
                                    AppRoute.Board(
                                        boardName = boardUrl,
                                        boardUrl = boardUrl
                                    ),
                                )
                            tabSessionStore.registerAndSelectBoardRoute(normalizedRoute)
                            navController.showBoardScreenForTabSelection(
                                currentScreenRoute = currentScreenRoute,
                                route = normalizedRoute,
                            )
                            urlError = null
                            onDismissRequest()
                        } else {
                            urlError = invalidUrlMessage
                        }
                    } finally {
                        isUrlValidating = false
                    }
                }
                return@UrlOpenDialog
            }
            if (resolved is ResolvedUrl.Thread) {
                coroutineScope.launch {
                    val boardUrl = "https://${resolved.host}/${resolved.boardKey}/"
                    val normalizedRoute =
                        tabSessionStore.normalizeThreadRouteForNavigation(
                            AppRoute.Thread(
                                threadKey = resolved.threadKey,
                                boardUrl = boardUrl,
                                boardName = resolved.boardKey,
                                threadTitle = null,
                            ),
                        )
                    val index =
                        tabSessionStore.registerAndSelectThreadRoute(normalizedRoute)
                    if (index < 0) {
                        urlError = invalidUrlMessage
                        isUrlValidating = false
                        return@launch
                    }
                    navController.showThreadScreenForTabSelection(
                        currentScreenRoute = currentScreenRoute,
                        route = normalizedRoute,
                    )
                    urlError = null
                    onDismissRequest()
                    isUrlValidating = false
                }
                return@UrlOpenDialog
            }
            if (resolved is ResolvedUrl.Board) {
                coroutineScope.launch {
                    val boardUrl = "https://${resolved.host}/${resolved.boardKey}/"
                    val normalizedRoute =
                        tabSessionStore.normalizeBoardRouteForNavigation(
                            AppRoute.Board(boardName = boardUrl, boardUrl = boardUrl),
                        )
                    tabSessionStore.registerAndSelectBoardRoute(normalizedRoute)
                    navController.showBoardScreenForTabSelection(
                        currentScreenRoute = currentScreenRoute,
                        route = normalizedRoute,
                    )
                    urlError = null
                    onDismissRequest()
                    isUrlValidating = false
                }
                return@UrlOpenDialog
            }
            urlError = invalidUrlMessage
            isUrlValidating = false
        },
    )
}
