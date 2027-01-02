package com.websarva.wings.android.slevo.ui.common

import android.view.ViewParent
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.websarva.wings.android.slevo.ui.theme.LocalIsDarkTheme

/**
 * 表示中の Dialog ウィンドウのシステムバー外観を、アプリで解決済みのテーマへ同期する。
 *
 * Material3 の一部コンポーネントは端末テーマを基準にシステムバーを設定するため、
 * アプリ内テーマ設定と一致しない場合に Dialog 内から呼び出して補正する。
 * Dialog 外で呼ばれた場合やプレビューでは何もしない。
 */
@Composable
fun DialogSystemBarsEffect() {
    val view = LocalView.current
    val isDarkTheme = LocalIsDarkTheme.current

    SideEffect {
        val window = findDialogWindow(view.parent) ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !isDarkTheme
            isAppearanceLightNavigationBars = !isDarkTheme
        }
    }
}

/** View 階層を親方向へたどり、Dialog ウィンドウを提供するノードから Window を取得する。 */
private fun findDialogWindow(parent: ViewParent?): Window? {
    var current = parent
    while (current != null) {
        if (current is DialogWindowProvider) return current.window
        current = current.parent
    }
    return null
}
