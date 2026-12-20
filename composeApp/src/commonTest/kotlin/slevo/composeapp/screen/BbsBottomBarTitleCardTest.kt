package slevo.composeapp.screen

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** 共通タイトルカードが戻る・更新・固有操作・タイトル操作を別々に処理することを確認する。 */
@OptIn(ExperimentalTestApi::class)
class BbsBottomBarTitleCardTest {
    @Test
    fun reportsBackRefreshLeadingAndTitleCallbacksSeparately() = runComposeUiTest {
        var backClicks = 0
        var refreshClicks = 0
        var leadingClicks = 0
        var titleClicks = 0
        var titleLongClicks = 0
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                BbsBottomBarTitleCard(
                    title = "ニュース速報+",
                    modifier = Modifier.testTag("title-card"),
                    onBack = { backClicks++ },
                    leadingAction = {
                        IconButton(onClick = { leadingClicks++ }) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = "ブックマーク",
                            )
                        }
                    },
                    onRefreshClick = { refreshClicks++ },
                    onTitleClick = { titleClicks++ },
                    onTitleLongClick = { titleLongClicks++ },
                )
            }
        }

        onNodeWithText("ニュース速報+").assertIsDisplayed()
        onNodeWithContentDescription("戻る").performClick()
        onNodeWithContentDescription("更新").performClick()
        onNodeWithContentDescription("ブックマーク").performClick()
        onNodeWithTag("title-card").performClick()
        onNodeWithTag("title-card").performTouchInput { longClick() }

        assertEquals(1, backClicks)
        assertEquals(1, refreshClicks)
        assertEquals(1, leadingClicks)
        assertEquals(1, titleClicks)
        assertEquals(1, titleLongClicks)
    }

    @Test
    fun collapsedCardHidesLeadingAndRefreshActions() = runComposeUiTest {
        setContent {
            MaterialTheme(colorScheme = slevoLightColorScheme()) {
                BbsBottomBarTitleCard(
                    title = "ニュース速報+",
                    actionsProgress = 0f,
                    leadingAction = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "ブックマーク",
                        )
                    },
                    onRefreshClick = {},
                )
            }
        }

        onNodeWithText("ニュース速報+").assertIsDisplayed()
        onNodeWithContentDescription("ブックマーク").assertDoesNotExist()
        onNodeWithContentDescription("更新").assertDoesNotExist()
    }
}
