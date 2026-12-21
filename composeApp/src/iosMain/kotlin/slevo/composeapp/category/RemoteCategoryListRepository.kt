package slevo.composeapp.category

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSShiftJISStringEncoding
import platform.Foundation.NSString
import platform.Foundation.create
import slevo.category.CategoryListItem
import slevo.category.CategoryListRepository
import slevo.category.toCategoryListItems
import slevo.menu.parseBbsMenu

/** 実際の5ch板メニューをKtor Darwinで取得し、カテゴリ一覧の表示モデルへ変換するiOS実装。 */
internal class RemoteCategoryListRepository(
    private val client: HttpClient,
) : CategoryListRepository {
    /** 板メニューを取得して文字列へ変換し、空でないカテゴリを掲載順で返す。 */
    override suspend fun loadCategories(): List<CategoryListItem> {
        val response = client.get(MENU_URL)
        if (!response.status.isSuccess()) error("HTTP ${response.status.value}")
        val charset = response.contentType()?.parameter("charset")
        val text = if (charset.equals("Shift_JIS", ignoreCase = true)) {
            response.bodyAsBytes().decodeShiftJis()
        } else {
            response.bodyAsText()
        }
        return parseBbsMenu(text).orEmpty().toCategoryListItems()
    }

    private companion object {
        const val MENU_URL = "https://menu.5ch.io/bbsmenu.html"
    }
}

/** FoundationでShift_JISのバイト列を文字列へ変換し、空の応答や変換不能な入力を失敗として扱う。 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.decodeShiftJis(): String {
    require(isNotEmpty()) { "応答が空です" }
    return usePinned {
        NSString.create(
            bytes = it.addressOf(0),
            length = size.toULong(),
            encoding = NSShiftJISStringEncoding,
        )?.toString() ?: error("Shift_JISに変換できません")
    }
}
