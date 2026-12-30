package com.websarva.wings.android.slevo.ui.util

import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import com.websarva.wings.android.slevo.ui.navigation.AppRoute

fun NavDestination?.isInRoute(vararg routeNames: String): Boolean =
    this?.hierarchy
        ?.any { dest -> routeNames.any { name -> dest.route?.contains(name) == true } }
        ?: false

/**
 * 板画面（板ホームまたは板詳細）のルートかどうかを判定する。
 *
 * route 名の部分一致では BoardCategoryList 等にも誤一致するため、route クラスで判定する。
 */
fun NavDestination?.isBoardScreenRoute(): Boolean =
    this?.hierarchy
        ?.any { dest ->
            dest.hasRoute(AppRoute.BoardHome::class) || dest.hasRoute(AppRoute.Board::class)
        }
        ?: false

/**
 * ルートナビゲーションバーに並ぶトップレベル画面のルートかどうかを判定する。
 */
fun NavDestination?.isRootTabRoute(): Boolean =
    isInRoute(
        AppRoute.RouteName.BOOKMARK_LIST,
        AppRoute.RouteName.BBS_SERVICE_GROUP,
        AppRoute.RouteName.TABS,
    ) || isBoardScreenRoute()
