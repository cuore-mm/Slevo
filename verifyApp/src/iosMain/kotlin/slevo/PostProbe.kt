package slevo

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.ContentType
import io.ktor.http.contentType
import platform.Foundation.HTTPShouldHandleCookies
import platform.Foundation.NSHTTPCookieStorage
import platform.Foundation.NSURLSession
import platform.Foundation.NSUserDefaults
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/** 送信先はMacのループバックに限定する。 */
private const val ORIGIN = "http://127.0.0.1:18873"

/** iOS標準のCookieストアを使い、初回と再起動後の確認送信を別々に検証する。 */
@Throws(Exception::class)
suspend fun runPostProbe(confirmation: Boolean) {
    // --- iOS標準のCookie管理 ---
    val author = Author("名", "")
    val message = "日本語 +&=%~*\n😀👩‍💻1️⃣"
    HttpClient(Darwin) {
        followRedirects = false
        engine {
            configureSession {
                HTTPCookieStorage = NSHTTPCookieStorage.sharedHTTPCookieStorage
                HTTPShouldSetCookies = true
            }
            configureRequest { HTTPShouldHandleCookies = true }
        }
    }.use { client ->
        // --- 返信とスレ立ての固定入力 ---
        val forms = listOf(
            "123" to PostForm.Reply("demo", "123", "456", author, message),
            "" to PostForm.Thread("demo", "日本語", "456", author, message),
        )
        for ((key, initial) in forms) {
            client.sendProbe(key, initial, confirmation)
        }
        // --- 再起動前に共有Cookieストアの書き出しを待つ ---
        suspendCoroutine { done ->
            NSURLSession.sharedSession.flushWithCompletionHandler { done.resume(Unit) }
        }
        client.get("$ORIGIN/finished")
    }
}

/** 初回の確認HTMLを検証用に保存し、再起動後はそのhidden項目から送信する。 */
private suspend fun HttpClient.sendProbe(key: String, initial: PostForm, confirmation: Boolean) {
    val defaults = NSUserDefaults.standardUserDefaults
    val storageKey = "localProbeConfirmation$key"
    val form = if (confirmation) {
        parseConfirmation(checkNotNull(defaults.stringForKey(storageKey)))
    } else {
        defaults.removeObjectForKey(storageKey)
        initial
    }
    val response = post("$ORIGIN/test/bbs.cgi?guid=ON") {
        header("Referer", "$ORIGIN/test/read.cgi/demo/$key")
        contentType(ContentType.Application.FormUrlEncoded)
        setBody(form.encode(::encodePostValue))
    }
    check(response.status.value == 200) { "HTTP ${response.status.value}" }
    if (confirmation) {
        check(response.bodyAsText() == "OK")
        defaults.removeObjectForKey(storageKey)
    } else {
        defaults.setObject(response.bodyAsBytes().decodeDat(), forKey = storageKey)
    }
}
