package com.websarva.wings.android.slevo.ui.common.favicon

import java.net.URI
import java.util.concurrent.ConcurrentHashMap

/**
 * ホスト単位のファビコン解決結果をプロセス内で記憶するキャッシュエントリ。
 */
internal sealed interface FaviconCacheEntry {
    /** 取得に成功したファビコン URL。 */
    data class Resolved(val url: String) : FaviconCacheEntry

    /** すべての候補 URL で取得に失敗した状態。 */
    data object Missing : FaviconCacheEntry
}

/**
 * 板 URL からファビコン候補 URL（ホスト直下 → 親ドメイン直下）を導出し、
 * 成功・失敗結果をホスト単位でキャッシュするユーティリティ。
 */
object FaviconUrlResolver {
    private val hostCache = ConcurrentHashMap<String, FaviconCacheEntry>()

    /**
     * 板 URL からファビコン候補 URL の優先順リストを生成する。
     *
     * サブドメイン付きの URL（例: `https://nova.5ch.net/livegalileo/`）では、
     * まず対象ホストの `/favicon.ico`、次に親ドメインの `/favicon.ico` を候補として返す。
     */
    fun resolveCandidates(boardUrl: String): List<String> {
        val parsed = runCatching { URI(boardUrl.trim()) }.getOrNull() ?: return emptyList()
        val scheme = parsed.scheme?.lowercase()?.takeIf { it == "http" || it == "https" }
            ?: return emptyList()
        val host = parsed.host?.lowercase()?.takeIf { it.isNotBlank() } ?: return emptyList()

        val hostWithPort = if (parsed.port > 0) "$host:${parsed.port}" else host
        val candidates = mutableListOf("$scheme://$hostWithPort/favicon.ico")

        val parentDomain = extractParentDomain(host)
        if (parentDomain != null && parentDomain != host) {
            candidates.add("$scheme://$parentDomain/favicon.ico")
        }
        return candidates
    }

    /**
     * 指定 URL に対するキャッシュキー（`scheme://host[:port]`）を返す。
     */
    fun cacheKeyFor(boardUrl: String): String? {
        val parsed = runCatching { URI(boardUrl.trim()) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase()?.takeIf { it == "http" || it == "https" }
            ?: return null
        val host = parsed.host?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
        val hostWithPort = if (parsed.port > 0) "$host:${parsed.port}" else host
        return "$scheme://$hostWithPort"
    }

    /** キャッシュ済みの解決結果を取得する。未記録の場合は `null` を返す。 */
    internal fun getCached(cacheKey: String): FaviconCacheEntry? = hostCache[cacheKey]

    /** 取得成功したファビコン URL をキャッシュへ記録する。 */
    internal fun recordResolved(cacheKey: String, faviconUrl: String) {
        hostCache[cacheKey] = FaviconCacheEntry.Resolved(faviconUrl)
    }

    /** 全候補の取得失敗をキャッシュへ記録する。 */
    internal fun recordMissing(cacheKey: String) {
        hostCache[cacheKey] = FaviconCacheEntry.Missing
    }

    /** テスト用にキャッシュを初期化する。 */
    internal fun clearCache() {
        hostCache.clear()
    }

    /**
     * ホスト名から 1 段上の登録ドメイン相当を抽出する。
     *
     * IP アドレスや 2 ラベル以下のドメイン、2 段 ccTLD の直下ドメインは親を生成せず `null` を返す。
     */
    private fun extractParentDomain(host: String): String? {
        if (host.all { it.isDigit() || it == '.' } || host.contains(':')) return null
        val labels = host.split('.').filter { it.isNotBlank() }
        if (labels.size < 3) return null

        val lastTwo = "${labels[labels.size - 2]}.${labels.last()}"
        return if (lastTwo in MULTI_PART_PUBLIC_SUFFIXES) {
            if (labels.size >= 4) {
                labels.takeLast(3).joinToString(".")
            } else {
                null
            }
        } else {
            lastTwo
        }
    }

    private val MULTI_PART_PUBLIC_SUFFIXES = setOf(
        "co.jp", "ne.jp", "or.jp", "ac.jp", "go.jp", "gr.jp", "ed.jp", "lg.jp", "ad.jp",
        "co.uk", "org.uk", "ac.uk", "com.au", "net.au", "org.au",
    )
}
