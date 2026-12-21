package com.websarva.wings.android.slevo.ui.bbslist

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.websarva.wings.android.slevo.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** カテゴリ一覧と板一覧の戻るボタンの表示と押下動作を検証する。 */
@RunWith(AndroidJUnit4::class)
class BbsListTopBarScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** 戻る操作を渡した場合は戻るボタンを表示し、押下でコールバックを呼ぶ。 */
    @Test
    fun backAction_displaysBackButtonAndInvokesCallback() {
        var backCount = 0
        val backDescription = ApplicationProvider.getApplicationContext<android.content.Context>()
            .getString(R.string.back)

        composeRule.setContent {
            MaterialTheme {
                BbsListTopBarScreen(
                    title = "カテゴリ",
                    onNavigationClick = {},
                    onSearchClick = {},
                    onBack = { backCount++ },
                )
            }
        }

        composeRule.onNodeWithContentDescription(backDescription)
            .assertIsDisplayed()
            .performClick()

        assertEquals(1, backCount)
    }

    /** 戻る操作が無い場合は戻るボタンを表示しない。 */
    @Test
    fun withoutBackAction_hidesBackButton() {
        val backDescription = ApplicationProvider.getApplicationContext<android.content.Context>()
            .getString(R.string.back)

        composeRule.setContent {
            MaterialTheme {
                BbsListTopBarScreen(
                    title = "カテゴリ",
                    onNavigationClick = {},
                    onSearchClick = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription(backDescription).assertDoesNotExist()
    }
}
