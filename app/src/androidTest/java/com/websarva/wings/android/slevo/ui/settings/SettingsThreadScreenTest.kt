package com.websarva.wings.android.slevo.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.websarva.wings.android.slevo.ui.theme.SlevoTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** スレッド表示設定の返信先・返信元スイッチを検証する。 */
@RunWith(AndroidJUnit4::class)
class SettingsThreadScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** スイッチをそれぞれ切り替え、もう片方の状態を維持する。 */
    @Test
    fun replyPreviewSwitchesToggleIndependently() {
        var state by mutableStateOf(SettingsThreadUiState())
        composeRule.setContent {
            SlevoTheme {
                SettingsThreadScreenContent(
                    uiState = state,
                    onNavigateUp = {},
                    onSelectSort = {},
                    onToggleMinimapScrollbar = {},
                    onToggleReplyTargetPreview = { state = state.copy(showReplyTargetPreview = it) },
                    onToggleReplySourcePreview = { state = state.copy(showReplySourcePreview = it) },
                )
            }
        }

        val switches = composeRule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        switches[1].assertIsOn()
        switches[2].assertIsOn()
        composeRule.onNodeWithText("安価だけの行を、返信先のレスに置き換えて表示します。")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("返信先をプレビュー").performScrollTo().performClick()
        switches[1].assertIsOff()
        switches[2].assertIsOn()
        composeRule.onNodeWithText("レスへの返信を、本文の下に最大3件表示します。")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("各レスへの返信をプレビュー").performScrollTo().performClick()
        switches[1].assertIsOff()
        switches[2].assertIsOff()
    }
}
