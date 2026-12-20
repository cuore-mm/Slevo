package slevo.composeapp.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.websarva.wings.android.slevo.ui.icon.ArrowBackIosCentered
import com.websarva.wings.android.slevo.ui.theme.slevoLightColorScheme
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import slevo.composeapp.generated.resources.Res
import slevo.composeapp.generated.resources.clear_search
import slevo.composeapp.generated.resources.close_search
import slevo.composeapp.generated.resources.search_in_board

/** 共有画面枠のボトムバーに置く操作ボタン。アイコン、説明、実行処理をまとめる。 */
data class BbsScreenAction(
    val icon: ImageVector,
    val contentDescription: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
)

/**
 * 板画面とスレ画面で共通になるボトムバー。
 *
 * 通常時はタイトル領域と操作行を表示し、検索時は検索バーへ切り替える。
 * Androidのタブ用タイトルカードや画面種別ボタンはスロットから渡し、iOSではタイトルと戻る操作を表示する。
 */
@Composable
fun BbsBottomBar(
    actions: List<BbsScreenAction>,
    title: String = "",
    onBack: (() -> Unit)? = null,
    titleContent: (@Composable (Modifier) -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    collapsedAction: BbsScreenAction? = null,
    actionsProgress: Float = 1f,
    actionsRowModifier: Modifier = Modifier,
    isSearchActive: Boolean = false,
    searchQuery: String = "",
    searchPlaceholder: String = stringResource(Res.string.search_in_board),
    onSearchQueryChange: (String) -> Unit = {},
    onCloseSearch: () -> Unit = {},
    searchTrailingContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    // --- Mode transition ---
    AnimatedContent(
        modifier = modifier,
        targetState = isSearchActive,
        transitionSpec = {
            slideInVertically { it } + fadeIn() togetherWith
                slideOutVertically { it } + fadeOut()
        },
        label = "BbsBottomBarAnimation",
    ) { searchActive ->
        if (searchActive) {
            BbsSearchBar(
                query = searchQuery,
                placeholder = searchPlaceholder,
                onQueryChange = onSearchQueryChange,
                onCloseSearch = onCloseSearch,
                trailingContent = searchTrailingContent,
            )
        } else {
            BbsBottomBarContent(
                actions = actions,
                title = title,
                onBack = onBack,
                titleContent = titleContent,
                leadingContent = leadingContent,
                trailingContent = trailingContent,
                collapsedAction = collapsedAction,
                actionsProgress = actionsProgress,
                actionsRowModifier = actionsRowModifier,
            )
        }
    }
}

/** 通常時のボトムバー本体を、タイトル行と操作行で構成する。 */
@Composable
private fun BbsBottomBarContent(
    actions: List<BbsScreenAction>,
    title: String,
    onBack: (() -> Unit)?,
    titleContent: (@Composable (Modifier) -> Unit)?,
    leadingContent: (@Composable () -> Unit)?,
    trailingContent: (@Composable () -> Unit)?,
    collapsedAction: BbsScreenAction?,
    actionsProgress: Float,
    actionsRowModifier: Modifier,
) {
    // --- Layout state ---
    val clampedProgress = actionsProgress.coerceIn(0f, 1f)
    val collapsedAlpha = 1f - clampedProgress
    val barHeight by animateDpAsState(
        targetValue = 56.dp + 52.dp * clampedProgress,
        label = "BbsBottomBarHeight",
    )

    // --- Bottom bar layout ---
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(barHeight)
                .clipToBounds()
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            // --- Title row ---
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leadingContent?.invoke()
                if (titleContent != null) {
                    titleContent(Modifier.weight(1f).fillMaxHeight())
                } else {
                    BbsBottomBarTitleCard(
                        title = title,
                        onBack = onBack,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                trailingContent?.invoke()
                if (collapsedAction != null && collapsedAlpha > 0f) {
                    Box(
                        modifier = Modifier
                            .width(48.dp * collapsedAlpha)
                            .fillMaxHeight()
                            .clipToBounds(),
                        contentAlignment = Alignment.Center,
                    ) {
                        IconButton(
                            onClick = collapsedAction.onClick,
                            enabled = collapsedAction.enabled,
                            modifier = Modifier
                                .size(48.dp)
                                .graphicsLayer { alpha = collapsedAlpha },
                        ) {
                            Icon(
                                imageVector = collapsedAction.icon,
                                contentDescription = collapsedAction.contentDescription,
                            )
                        }
                    }
                }
            }

            // --- Action row ---
            if (clampedProgress > 0f) {
                Spacer(Modifier.height(4.dp))
                val actionTranslationPx = with(androidx.compose.ui.platform.LocalDensity.current) { 24.dp.toPx() }
                Row(
                    modifier = actionsRowModifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .graphicsLayer {
                            alpha = clampedProgress
                            translationY = collapsedAlpha * actionTranslationPx
                        },
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    actions.forEach { action ->
                        IconButton(
                            onClick = action.onClick,
                            enabled = action.enabled,
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.contentDescription,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 検索モード時にボトムバーを置き換える共通検索バー。 */
@Composable
private fun BbsSearchBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    trailingContent: (@Composable () -> Unit)?,
) {
    // --- Focus ---
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    // --- Search bar layout ---
    Surface(
        modifier = Modifier.fillMaxWidth().imePadding(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            keyboardController?.hide()
                            focusManager.clearFocus()
                            onCloseSearch()
                        },
                    ) {
                        Icon(
                            imageVector = ArrowBackIosCentered,
                            contentDescription = stringResource(Res.string.close_search),
                        )
                    }
                    val textFieldInteractionSource = remember { MutableInteractionSource() }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .focusRequester(focusRequester)
                            .testTag("bbs-search-field"),
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                            },
                        ),
                        interactionSource = textFieldInteractionSource,
                        decorationBox = { innerTextField ->
                            TextFieldDefaults.DecorationBox(
                                value = query,
                                innerTextField = innerTextField,
                                enabled = true,
                                singleLine = true,
                                visualTransformation = VisualTransformation.None,
                                interactionSource = textFieldInteractionSource,
                                placeholder = {
                                    Text(placeholder)
                                },
                                contentPadding = PaddingValues(
                                    horizontal = 0.dp,
                                    vertical = 4.dp,
                                ),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    disabledContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                ),
                            )
                        },
                    )
                    AnimatedContent(
                        targetState = query.isNotEmpty(),
                        label = "BbsSearchBarIcon",
                    ) { hasQuery ->
                        if (hasQuery) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = stringResource(Res.string.clear_search),
                                )
                            }
                        } else {
                            trailingContent?.invoke()
                        }
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun BbsBottomBarPreview() {
    MaterialTheme(colorScheme = slevoLightColorScheme()) {
        BbsBottomBar(
            title = "ニュース速報+",
            onBack = {},
            actions = listOf(
                BbsScreenAction(
                    icon = Icons.Outlined.Search,
                    contentDescription = "検索",
                    onClick = {},
                ),
                BbsScreenAction(
                    icon = Icons.Outlined.Refresh,
                    contentDescription = "更新",
                    onClick = {},
                ),
            ),
        )
    }
}
