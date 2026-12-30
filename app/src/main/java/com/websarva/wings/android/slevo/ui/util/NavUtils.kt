package com.websarva.wings.android.slevo.ui.util

import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import com.websarva.wings.android.slevo.ui.navigation.AppRoute

fun NavDestination?.isInRoute(vararg routeNames: String): Boolean =
    this?.hierarchy
        ?.any { dest -> routeNames.any { name -> dest.route?.contains(name) == true } }
        ?: false

/**
 * ルートナビゲーションバーに並ぶトップレベル画面のルートかどうかを判定する。
 */
fun NavDestination?.isRootTabRoute(): Boolean =
    isInRoute(
        AppRoute.RouteName.BOOKMARK_LIST,
        AppRoute.RouteName.BBS_SERVICE_GROUP,
        AppRoute.RouteName.TABS,
        AppRoute.RouteName.BOARD_HOME,
    )
