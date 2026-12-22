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
import slevo.menu.MenuCategory
import slevo.menu.parseBbsMenu

/** 実際の5ch板メニューをKtor Darwinで取得し、解析したカテゴリと板の一覧を返すiOS向けの取得処理。 */
internal class RemoteCategoryListRepository(
    private val client: HttpClient,
) {
    /** 板メニューを取得して文字列へ変換し、空でないカテゴリを掲載順で返す。 */
    suspend fun loadMenu(): List<MenuCategory> {
        val response = client.get(MENU_URL)
        if (!response.status.isSuccess()) error("HTTP ${response.status.value}")
        val charset = response.contentType()?.parameter("charset")
        val text = if (charset.equals("Shift_JIS", ignoreCase = true)) {
            response.bodyAsBytes().decodeShiftJis()
        } else {
            response.bodyAsText()
        }
        return parseBbsMenu(text).orEmpty().filter { it.boards.isNotEmpty() }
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
