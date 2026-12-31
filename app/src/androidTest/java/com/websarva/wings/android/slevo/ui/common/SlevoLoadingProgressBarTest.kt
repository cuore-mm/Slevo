package com.websarva.wings.android.slevo.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import com.websarva.wings.android.slevo.ui.theme.SlevoTheme
import org.junit.Rule
import org.junit.Test

/**
 * [SlevoLoadingProgressBar] の表示制御と完了到達後の非表示遷移を検証する。
 */
class SlevoLoadingProgressBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val progressBarMatcher = SemanticsMatcher.keyIsDefined(
        SemanticsProperties.ProgressBarRangeInfo,
    )

    @Test
    fun loadingBar_staysHiddenInitiallyAndHidesAfterReachingCompletion() {
        var isLoading by mutableStateOf(false)
        var progress by mutableFloatStateOf(0f)

        composeRule.setContent {
            SlevoTheme {
                SlevoLoadingProgressBar(
                    isLoading = isLoading,
                    progress = progress,
                )
            }
        }

        composeRule.onNode(progressBarMatcher).assertDoesNotExist()

        composeRule.runOnIdle {
            isLoading = true
            progress = 0.2f
        }
        composeRule.waitForIdle()
        composeRule.onNode(progressBarMatcher).assertIsDisplayed()

        composeRule.runOnIdle {
            isLoading = false
            progress = 1f
        }
        composeRule.waitForIdle()
        composeRule.onNode(progressBarMatcher).assertDoesNotExist()
    }
}
