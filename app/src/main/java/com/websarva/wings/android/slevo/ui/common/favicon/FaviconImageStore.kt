package com.websarva.wings.android.slevo.ui.common.favicon

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Size
import coil3.toBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * URL 単位のファビコン画像読み込み状態を表す。
 *
 * 未登録（読み込み未開始）はストア側で `null` として扱い、完了後は成功または失敗の
 * どちらかを保持する。
 */
internal sealed interface FaviconImageLoadState {
    /** デコード済みのファビコン画像。 */
    data class Loaded(val image: ImageBitmap) : FaviconImageLoadState

    /** 候補 URL からの取得またはデコードに失敗した状態。 */
    data object Failed : FaviconImageLoadState
}

/**
 * ファビコン URL ごとの読み込み状態をプロセス内で共有するストア。
 *
 * Coil で取得した画像を [ImageBitmap] として保持し、同じ URL を表示する複数の
 * コンポジションから即座に再利用できるようにする。同時に同じ URL が要求された場合は
 * 実行中の読み込みへ相乗りし、完了済みエントリは上限付きで古いものから破棄する。
 * 状態はメインスレッドで更新し、Compose のスナップショット読み取りによる再描画を促す。
 */
internal object FaviconImageStore {
    private const val MAX_ENTRIES = 128

    private val states = mutableStateMapOf<String, FaviconImageLoadState>()
    private val stateOrder = ArrayDeque<String>()
    private val inFlight = ConcurrentHashMap<String, Job>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** 指定 URL の読み込み状態を返す。未開始の場合は `null`。 */
    fun stateFor(url: String): FaviconImageLoadState? = states[url]

    /**
     * 指定 URL のファビコン読み込みを開始する。
     *
     * すでに完了済み、または別の呼び出しが読み込み中なら何もしない。
     * 完了した状態はストアへ保存され、同じ URL を参照する全表示へ共有される。
     */
    fun load(context: Context, url: String) {
        if (states[url] != null || inFlight.containsKey(url)) return

        // Activity の Context を保持しないよう、アプリケーション Context で取得する。
        val appContext = context.applicationContext
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val image = fetch(appContext, url)
                publish(
                    url = url,
                    state = if (image != null) {
                        FaviconImageLoadState.Loaded(image)
                    } else {
                        FaviconImageLoadState.Failed
                    },
                )
            } finally {
                inFlight.remove(url)
            }
        }

        // 同時呼び出しでは先に登録されたジョブだけを実行し、重複分は破棄する。
        if (inFlight.putIfAbsent(url, job) == null) {
            job.start()
        } else {
            job.cancel()
        }
    }

    /** Coil で画像を取得し、描画用の [ImageBitmap] へ変換する。失敗時は `null`。 */
    private suspend fun fetch(context: Context, url: String): ImageBitmap? {
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(Size.ORIGINAL)
            .build()
        return try {
            val result = SingletonImageLoader.get(context).execute(request)
            val image = (result as? SuccessResult)?.image ?: return null
            withContext(Dispatchers.Default) {
                image.toBitmap().asImageBitmap()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /** 読み込み結果を保存し、上限を超えた古いエントリを破棄する。 */
    private fun publish(url: String, state: FaviconImageLoadState) {
        states[url] = state
        stateOrder.remove(url)
        stateOrder.addLast(url)
        while (stateOrder.size > MAX_ENTRIES) {
            states.remove(stateOrder.removeFirst())
        }
    }
}
