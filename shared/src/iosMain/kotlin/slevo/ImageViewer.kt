package slevo

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import io.ktor.client.HttpClient
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.isSuccess
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.delay
import kotlinx.io.readByteArray
import net.engawapg.lib.zoomable.rememberZoomState
import net.engawapg.lib.zoomable.zoomable
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.impl.use

/** 検証画面に渡す静止画URLまたは展開済みの小さなGIF。 */
internal sealed interface ImageProbe {
    /** CoilのKtorエンジンで取得する静止画。 */
    data class Still(val url: String) : ImageProbe

    /** 元の表示時間を持つGIFフレーム。 */
    data class Frame(val bitmap: ImageBitmap, val duration: Long)

    /** Skiaの再生回数は初回を除き、負数なら無限ループ。 */
    data class Gif(val frames: List<Frame>, val repeats: Int) : ImageProbe
}

private const val MAX_GIF_BYTES = 4L * 1024 * 1024

/** クエリとフラグメントを除いたパスで取得方式を選ぶ。 */
private fun extension(url: String) =
    url.substringBefore('?').substringBefore('#').substringAfterLast('.').lowercase()

/** 直接入力で検証できる画像形式。 */
internal fun isImageUrl(url: String) = extension(url) in setOf("jpg", "jpeg", "png", "webp", "gif")

/** GIFの入力サイズを制限してからSkiaに渡す。 */
internal suspend fun HttpClient.loadImageProbe(url: String): ImageProbe {
    require(url.startsWith("https://") || url.startsWith("http://")) { "画像のURLを確認してください" }
    // 静止画はCoilが表示サイズに合わせて読み込む。
    if (extension(url) != "gif") return ImageProbe.Still(url)
    return prepareGet(url).execute { response ->
        check(response.status.isSuccess()) { "HTTP ${response.status.value}" }
        val bytes = response.bodyAsChannel().readRemaining(MAX_GIF_BYTES + 1).readByteArray()
        require(bytes.size <= MAX_GIF_BYTES) { "検証用GIFは4 MiBまでです" }
        decodeGif(bytes)
    }
}

/** 検証用に展開後の合計画素数を制限し、フレームごとの表示時間を保持する。 */
internal fun decodeGif(bytes: ByteArray): ImageProbe.Gif = Data.makeFromBytes(bytes).use { data ->
    Codec.makeFromData(data).use { codec ->
        val info = codec.imageInfo
        val count = codec.frameCount
        require(count in 1..200 && info.width.toLong() * info.height <= 4_194_304L / count) {
            "検証用GIFのフレーム数または画像サイズが上限を超えました"
        }
        val timing = codec.framesInfo
        val frames = List(count) { index ->
            val bitmap = Bitmap()
            check(bitmap.allocPixels(info))
            codec.readPixels(bitmap, index)
            bitmap.setImmutable()
            // 静止GIFではフレーム情報が空になる。
            val duration = timing.getOrNull(index)?.duration?.toLong()?.coerceAtLeast(20) ?: 100L
            ImageProbe.Frame(bitmap.asComposeImageBitmap(), duration)
        }
        ImageProbe.Gif(frames, codec.repetitionCount)
    }
}

/** 同じズーム操作でCoil静止画とSkiaのGIFを比較する。 */
@Composable
internal fun ImageViewer(image: ImageProbe, close: () -> Unit) {
    val zoom = rememberZoomState()
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = close) { Text("‹ 戻る") }
        Text(if (image is ImageProbe.Gif) "GIF · ${image.frames.size} フレーム" else "Coil 3")
        Spacer(Modifier.weight(1f))
        Text("${(zoom.scale * 100).toInt()}%")
    }
    Text("ピンチまたはダブルタップで拡大", Modifier.padding(bottom = 12.dp))

    // --- 画像の描画とジェスチャー ---
    Box(Modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.Center) {
        val modifier = Modifier.fillMaxSize().zoomable(zoom)
        when (image) {
            is ImageProbe.Still -> SubcomposeAsyncImage(
                model = image.url,
                contentDescription = "検証用の静止画",
                modifier = modifier,
                onSuccess = { zoom.setContentSize(it.painter.intrinsicSize) },
                loading = { CircularProgressIndicator() },
                error = { Text("画像を読み込めませんでした") },
            )
            is ImageProbe.Gif -> {
                // --- 表示中のみフレームを進める ---
                var index by remember(image) { mutableIntStateOf(0) }
                LaunchedEffect(image) {
                    val first = image.frames.first().bitmap
                    zoom.setContentSize(Size(first.width.toFloat(), first.height.toFloat()))
                    var loop = 0
                    while (image.frames.size > 1 && (image.repeats < 0 || loop <= image.repeats)) {
                        for ((i, frame) in image.frames.withIndex()) {
                            index = i
                            delay(frame.duration)
                        }
                        loop++
                    }
                }
                Image(image.frames[index].bitmap, "検証用のGIF", modifier)
            }
        }
    }
}
