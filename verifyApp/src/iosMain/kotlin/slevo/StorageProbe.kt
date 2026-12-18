package slevo

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okio.Path.Companion.toPath

private const val DAT_URL = "https://example.org/demo/dat/123.dat"
private val treeSort = booleanPreferencesKey("tree_sort")
private val runId = stringPreferencesKey("probe_run")

/** 各起動で同じ検証ファイルを開き、前のプロセスが保存した値を検査する。 */
@Throws(Exception::class)
suspend fun runStorageProbe(directory: String, phase: String, token: String) = withContext<Unit>(Dispatchers.Default) {
    // --- 検証専用の保存先 ---
    val db = Room.databaseBuilder<ProbeDatabase>(name = "$directory/favorites.db")
        .setDriver(BundledSQLiteDriver())
        .build()
    try {
        val settings = PreferenceDataStoreFactory.createWithPath {
            "$directory/settings.preferences_pb".toPath()
        }
        val favorites = db.favorites()
        val favorite = ProbeFavorite(DAT_URL, "お気に入り 🌸 $token")

        // --- 起動ごとの書き込みと照合 ---
        when (phase) {
            "save" -> {
                favorites.save(favorite)
                settings.edit {
                    it[treeSort] = true
                    it[runId] = token
                }
            }
            "restore" -> {
                check(favorites.find(DAT_URL) == favorite) { "お気に入りの復元に失敗" }
                val saved = settings.data.first()
                check(saved[treeSort] == true && saved[runId] == token) { "設定の復元に失敗" }
                favorites.remove(DAT_URL)
                settings.edit { it[treeSort] = false }
            }
            "verify" -> {
                check(favorites.find(DAT_URL) == null) { "お気に入りの解除に失敗" }
                val saved = settings.data.first()
                check(saved[treeSort] == false && saved[runId] == token) { "設定の変更に失敗" }
            }
            else -> error("不明な検証ステップ: $phase")
        }
    } finally {
        db.close()
    }
}
