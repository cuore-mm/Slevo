package com.websarva.wings.android.slevo.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.websarva.wings.android.slevo.ui.theme.SlevoTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * 読み込み進捗を Material 3 Expressive の波状プログレスバーで表示する汎用コンポーネント。
 *
 * 読み込み中は [progressAnimationSpec] で進捗を追従する。
 * 読み込みが短時間で完了しても途中で消えないよう、[completeOnFinish] が `true` の場合は
 * `1f` まで到達してからフェードアウトする。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SlevoLoadingProgressBar(
    isLoading: Boolean,
    progress: Float,
    modifier: Modifier = Modifier,
    completeOnFinish: Boolean = true,
    progressAnimationSpec: AnimationSpec<Float> = DEFAULT_PROGRESS_ANIMATION_SPEC,
) {
    // --- Animation state ---
    val clampedProgress = progress.coerceIn(0f, 1f)
    val currentProgress by rememberUpdatedState(clampedProgress)
    val currentCompleteOnFinish by rememberUpdatedState(completeOnFinish)
    val currentAnimationSpec by rememberUpdatedState(progressAnimationSpec)
    var isVisible by remember { mutableStateOf(isLoading) }
    var wasLoading by remember { mutableStateOf(isLoading) }
    val progressAnimatable = remember { Animatable(if (isLoading) clampedProgress else 0f) }

    // --- Lifecycle synchronization ---
    LaunchedEffect(isLoading) {
        if (isLoading) {
            if (!wasLoading) {
                // 新規読み込み開始時は前回完了値から逆戻りしないよう現在進捗へ即リセットする。
                progressAnimatable.snapTo(currentProgress)
            }
            wasLoading = true
            isVisible = true
            snapshotFlow { currentProgress }
                .distinctUntilChanged()
                .collectLatest { target ->
                    if (target > progressAnimatable.value) {
                        progressAnimatable.animateTo(
                            targetValue = target,
                            animationSpec = currentAnimationSpec,
                        )
                    }
                }
        } else {
            wasLoading = false
            if (!isVisible) return@LaunchedEffect
            if (currentCompleteOnFinish && (progressAnimatable.value < 1f)) {
                // 完了後に右端まで到達させてから非表示にする。
                progressAnimatable.animateTo(
                    targetValue = 1f,
                    animationSpec = currentAnimationSpec,
                )
            }
            isVisible = false
        }
    }

    // --- Layout ---
    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(animationSpec = tween(durationMillis = DEFAULT_FADE_IN_MILLIS)),
        exit = fadeOut(animationSpec = tween(durationMillis = DEFAULT_FADE_OUT_MILLIS)),
        modifier = modifier,
    ) {
        LinearWavyProgressIndicator(
            progress = { progressAnimatable.value },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private const val DEFAULT_PROGRESS_ANIMATION_MILLIS = 250
private const val DEFAULT_FADE_IN_MILLIS = 100
private const val DEFAULT_FADE_OUT_MILLIS = 120
private val DEFAULT_PROGRESS_ANIMATION_SPEC: AnimationSpec<Float> = tween(
    durationMillis = DEFAULT_PROGRESS_ANIMATION_MILLIS,
    easing = LinearEasing,
)

@Preview(showBackground = true)
@Composable
fun SlevoLoadingProgressBarPreview() {
    SlevoTheme {
        SlevoLoadingProgressBar(
            isLoading = true,
            progress = 0.5f,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
