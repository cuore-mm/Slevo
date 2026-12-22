package slevo.service

/** サービス一覧で表示するサービスと板数。`key` は遷移に使うプラットフォーム固有の識別子。 */
data class ServiceListItem(
    val key: String,
    val name: String,
    val boardCount: Int,
)
