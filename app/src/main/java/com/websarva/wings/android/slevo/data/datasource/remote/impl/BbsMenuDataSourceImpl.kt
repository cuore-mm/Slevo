package com.websarva.wings.android.slevo.data.datasource.remote.impl

import com.websarva.wings.android.slevo.core.log.AppLogger
import com.websarva.wings.android.slevo.data.datasource.remote.BbsMenuDataSource
import com.websarva.wings.android.slevo.data.model.BbsMenuContent
import com.websarva.wings.android.slevo.data.model.Board
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import slevo.parseBoardMenu
import javax.inject.Inject
import javax.inject.Singleton

/** AndroidのHTTPクライアントでメニューを取得し、共通パーサーに渡す。 */
@Singleton
class BbsMenuDataSourceImpl @Inject constructor(
    private val client: OkHttpClient,
    private val logger: AppLogger,
) : BbsMenuDataSource {
    /** 共通の解析結果を既存Repositoryが使うカテゴリと板の形式に変換する。 */
    override suspend fun fetchBbsMenu(menuUrl: String): List<BbsMenuContent>? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(menuUrl).build()
            client.newCall(request).execute().use { response ->
                // 応答の宣言に従ってデコードし、HTTPエラーは取得失敗として返す。
                if (!response.isSuccessful) return@use null
                val text = response.body?.string() ?: return@use null
                parseBoardMenu(text)?.map { category ->
                    BbsMenuContent(category.name, category.boards.map { Board(it.name, it.url) })
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            logger.e(message = "Failed to fetch menu from $menuUrl", throwable = error)
            null
        }
    }
}
