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
import slevo.menu.parseBbsMenu
import javax.inject.Inject
import javax.inject.Singleton

/**
 * BBS メニューをOkHttpで取得し、共通の板メニュー解析結果を既存Repository向けの型へ変換するDataSource。
 * HTMLとJSONの判定、カテゴリ・板の抽出は共通パーサーへ委譲する。
 */
@Singleton
class BbsMenuDataSourceImpl @Inject constructor(
    private val client: OkHttpClient,
    private val logger: AppLogger
) : BbsMenuDataSource {

    /** 指定URLから板メニューを取得し、失敗または解析不能なら null を返す。 */
    override suspend fun fetchBbsMenu(menuUrl: String): List<BbsMenuContent>? =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(menuUrl)
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null

                    val body = response.body?.string() ?: return@use null
                    parseBbsMenu(body)?.map { category ->
                        BbsMenuContent(
                            categoryName = category.name,
                            boards = category.boards.map { board ->
                                Board(board.name, board.url)
                            },
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                // 呼び出し元のキャンセルは取得失敗として握りつぶさない。
                throw cancelled
            } catch (e: Exception) {
                logger.e(message = "Failed to fetch menu from $menuUrl", throwable = e)
                null
            }
        }
}
