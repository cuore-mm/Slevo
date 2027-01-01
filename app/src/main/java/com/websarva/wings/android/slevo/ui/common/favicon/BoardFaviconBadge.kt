package com.websarva.wings.android.slevo.ui.common.favicon

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.size.Size
import com.websarva.wings.android.slevo.ui.theme.SlevoTheme

private val BADGE_SIZE = 28.dp
private val BADGE_CORNER_RADIUS = 8.dp
private val BADGE_INNER_PADDING = 1.dp
private val BADGE_INNER_CORNER_RADIUS = 7.dp
private val BADGE_BORDER_WIDTH = 0.5.dp
private val FALLBACK_ICON_SIZE = 18.dp
private val DARK_THEME_BADGE_BACKGROUND = Color(0xFFE4E7EC)

/**
 * 板 URL のファビコンを角丸バッジ枠付きで表示する Composable。
 *
 * サブドメイン `/favicon.ico` → 親ドメイン `/favicon.ico` の順にフォールバック取得し、
 * 取得失敗や未取得時はテーマに馴染むフォールバックアイコンを表示する。
 * ライトテーマでは白（`#FFFFFF`）、ダークテーマでは視認性と馴染みを両立するオフホワイト（`#E4E7EC`）を
 * バッジ背景として使用する。
 */
@Composable
fun BoardFaviconBadge(
    boardUrl: String,
    fallbackTint: Color,
    modifier: Modifier = Modifier,
) {
    // --- Candidate resolution ---
    val cacheKey = remember(boardUrl) { FaviconUrlResolver.cacheKeyFor(boardUrl) }
    val candidates = remember(boardUrl) { FaviconUrlResolver.resolveCandidates(boardUrl) }
    val cachedEntry = remember(cacheKey) { cacheKey?.let(FaviconUrlResolver::getCached) }

    var candidateIndex by remember(boardUrl) { mutableIntStateOf(0) }
    var isResolvedMissing by remember(boardUrl) {
        mutableStateOf(cachedEntry is FaviconCacheEntry.Missing || candidates.isEmpty())
    }

    val activeUrl: String? = when {
        isResolvedMissing -> null
        cachedEntry is FaviconCacheEntry.Resolved -> cachedEntry.url
        else -> candidates.getOrNull(candidateIndex)
    }

    // --- Image loading ---
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val badgeBackground = if (isDarkSurface) DARK_THEME_BADGE_BACKGROUND else Color.White
    val context = LocalContext.current

    val painter = if (activeUrl != null) {
        val request = remember(activeUrl, context) {
            ImageRequest.Builder(context)
                .data(activeUrl)
                .size(Size.ORIGINAL)
                .build()
        }
        rememberAsyncImagePainter(
            model = request,
            filterQuality = FilterQuality.High,
            onSuccess = {
                if (cacheKey != null) {
                    FaviconUrlResolver.recordResolved(cacheKey, activeUrl)
                }
            },
            onError = {
                if (cachedEntry is FaviconCacheEntry.Resolved) {
                    isResolvedMissing = true
                } else if (candidateIndex + 1 < candidates.size) {
                    candidateIndex += 1
                } else {
                    isResolvedMissing = true
                    if (cacheKey != null) {
                        FaviconUrlResolver.recordMissing(cacheKey)
                    }
                }
            },
        )
    } else {
        null
    }

    val painterState = painter?.state?.collectAsState()?.value
    val isLoaded = painterState is AsyncImagePainter.State.Success

    // --- Layout ---
    if (painter != null && isLoaded) {
        Box(
            modifier = modifier
                .size(BADGE_SIZE)
                .clip(RoundedCornerShape(BADGE_CORNER_RADIUS))
                .background(badgeBackground)
                .border(
                    width = BADGE_BORDER_WIDTH,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(BADGE_CORNER_RADIUS),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(BADGE_INNER_PADDING)
                    .clip(RoundedCornerShape(BADGE_INNER_CORNER_RADIUS)),
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(BADGE_SIZE)
                .clip(RoundedCornerShape(BADGE_CORNER_RADIUS))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            // 読み込み中も painter をコンポジションへ残し、非同期取得を発火させる。
            if (painter != null) {
                Image(
                    painter = painter,
                    contentDescription = null,
                    modifier = Modifier.size(0.dp),
                )
            }
            Icon(
                imageVector = Icons.Outlined.Forum,
                contentDescription = null,
                tint = fallbackTint.copy(alpha = 0.75f),
                modifier = Modifier.size(FALLBACK_ICON_SIZE),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BoardFaviconBadgeFallbackPreview() {
    SlevoTheme {
        BoardFaviconBadge(
            boardUrl = "",
            fallbackTint = MaterialTheme.colorScheme.onSurface,
        )
    }
}
