package slevo

import androidx.room.ConstructedBy
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.Upsert

/** 検証用のお気に入り。DATのURLが同じ場合はタイトルだけを更新する。 */
@Entity(tableName = "favorites")
internal data class ProbeFavorite(@PrimaryKey val url: String, val title: String)

/** 再起動前後のお気に入りの登録、参照、解除を検証する。 */
@Dao
internal interface ProbeFavorites {
    @Upsert
    suspend fun save(favorite: ProbeFavorite)

    @Query("SELECT * FROM favorites WHERE url = :url")
    suspend fun find(url: String): ProbeFavorite?

    @Query("DELETE FROM favorites WHERE url = :url")
    suspend fun remove(url: String)
}

/** Android本番DBとは別ファイルで動かす検証専用のRoomデータベース。 */
@Database(entities = [ProbeFavorite::class], version = 1, exportSchema = false)
@ConstructedBy(ProbeDatabaseConstructor::class)
internal abstract class ProbeDatabase : RoomDatabase() {
    abstract fun favorites(): ProbeFavorites
}

/** 各ターゲットの実装をRoomのKSPプロセッサーが生成する。 */
@Suppress("KotlinNoActualForExpect")
internal expect object ProbeDatabaseConstructor : RoomDatabaseConstructor<ProbeDatabase> {
    override fun initialize(): ProbeDatabase
}
