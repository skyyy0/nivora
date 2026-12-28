package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tabs")
data class TabEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val faviconUrl: String?,
    val lastActiveAt: Long,
    val accentIndex: Int,
    val scrollPosition: Int
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val folderId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncState: String
)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val parentId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncState: String
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val visitedAt: Long,
    val visitCount: Int,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncState: String
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val url: String,
    val fileName: String,
    val mimeType: String,
    val localPath: String,
    val status: String,
    val bytesTotal: Long,
    val bytesRead: Long,
    val failureReason: String?,
    val systemDownloadId: Long?,
    val createdAt: Long
)

@Entity(tableName = "blocklist_rules")
data class BlockRuleEntity(
    @PrimaryKey val id: String,
    val pattern: String,
    val category: String,
    val enabled: Boolean,
    val isBuiltIn: Boolean,
    val updatedAt: Long,
    val deletedAt: Long?
)

@Entity(tableName = "blocked_log")
data class BlockedLogEntity(
    @PrimaryKey val id: String,
    val pageDomain: String,
    val blockedHost: String,
    val category: String,
    val reason: String,
    val timestamp: Long
)

@Entity(tableName = "whitelist_domains")
data class WhitelistDomainEntity(
    @PrimaryKey val domain: String,
    val addedAt: Long
)

@Entity(tableName = "search_engines")
data class SearchEngineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val urlTemplate: String,
    val enabled: Boolean,
    val isBuiltIn: Boolean
)

@Entity(tableName = "ai_summaries")
data class AiSummaryEntity(
    @PrimaryKey val cacheKey: String,
    val query: String,
    val summary: String,
    val sourceUrl: String,
    val sourceTitle: String,
    val createdAt: Long
)

@Entity(tableName = "gambling_log")
data class GamblingLogEntity(
    @PrimaryKey val id: String,
    val domain: String,
    val url: String,
    val category: String,
    val action: String,
    val rule: String,
    val timestamp: Long
)

@Entity(tableName = "gambling_whitelist")
data class GamblingWhitelistEntity(
    @PrimaryKey val domain: String,
    val addedAt: Long
)

@Entity(tableName = "gambling_warned_daily")
data class GamblingWarnedDailyEntity(
    @PrimaryKey val domain: String,
    val dateKey: String
)

@Dao
interface NivoraDao {
    // Tabs
    @Query("SELECT * FROM tabs ORDER BY lastActiveAt DESC")
    suspend fun getTabs(): List<TabEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTab(tab: TabEntity)

    @Query("DELETE FROM tabs WHERE id = :id")
    suspend fun deleteTab(id: String)

    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE deletedAt IS NULL ORDER BY createdAt DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks")
    suspend fun getAllBookmarksIncludingDeleted(): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(item: BookmarkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmarks(items: List<BookmarkEntity>)

    @Query("UPDATE bookmarks SET deletedAt = :deletedAt, updatedAt = :deletedAt, syncState = :syncState WHERE id = :id")
    suspend fun softDeleteBookmark(id: String, deletedAt: Long, syncState: String)

    @Query("DELETE FROM bookmarks WHERE id IN (:ids)")
    suspend fun hardDeleteBookmarks(ids: List<String>)

    @Query("DELETE FROM bookmarks")
    suspend fun clearAllBookmarks()

    // Folders
    @Query("SELECT * FROM folders WHERE deletedAt IS NULL ORDER BY name ASC")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: FolderEntity)

    @Query("UPDATE folders SET deletedAt = :deletedAt, updatedAt = :deletedAt, syncState = :syncState WHERE id = :id")
    suspend fun softDeleteFolder(id: String, deletedAt: Long, syncState: String)

    // History
    @Query("SELECT * FROM history WHERE deletedAt IS NULL ORDER BY visitedAt DESC LIMIT 1000")
    fun observeHistory(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history WHERE deletedAt IS NULL AND (title LIKE '%' || :q || '%' OR url LIKE '%' || :q || '%') ORDER BY visitedAt DESC LIMIT 20")
    suspend fun searchHistory(q: String): List<HistoryEntity>

    @Query("SELECT * FROM history WHERE deletedAt IS NULL AND url = :url LIMIT 1")
    suspend fun findHistoryByUrl(url: String): HistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(item: HistoryEntity)

    @Query("UPDATE history SET deletedAt = :deletedAt, updatedAt = :deletedAt, syncState = :syncState WHERE id = :id")
    suspend fun softDeleteHistory(id: String, deletedAt: Long, syncState: String)

    @Query("UPDATE history SET deletedAt = :deletedAt, updatedAt = :deletedAt, syncState = :syncState WHERE url = :url")
    suspend fun softDeleteHistoryByUrl(url: String, deletedAt: Long, syncState: String)

    @Query("UPDATE history SET deletedAt = :deletedAt, updatedAt = :deletedAt, syncState = :syncState WHERE visitedAt >= :since")
    suspend fun softDeleteHistorySince(since: Long, deletedAt: Long, syncState: String)

    @Query("UPDATE history SET deletedAt = :deletedAt, updatedAt = :deletedAt, syncState = :syncState WHERE deletedAt IS NULL")
    suspend fun softDeleteAllHistory(deletedAt: Long, syncState: String)

    @Query("DELETE FROM history")
    suspend fun clearAllHistory()

    // Downloads
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeDownloads(): Flow<List<DownloadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(item: DownloadEntity)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteDownload(id: String)

    // Blocklist
    @Query("SELECT * FROM blocklist_rules WHERE deletedAt IS NULL ORDER BY isBuiltIn DESC, pattern ASC")
    fun observeBlockRules(): Flow<List<BlockRuleEntity>>

    @Query("SELECT * FROM blocklist_rules WHERE deletedAt IS NULL")
    suspend fun getBlockRules(): List<BlockRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlockRule(rule: BlockRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlockRules(rules: List<BlockRuleEntity>)

    @Query("UPDATE blocklist_rules SET deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteBlockRule(id: String, deletedAt: Long)

    // Blocked Log
    @Query("SELECT * FROM blocked_log ORDER BY timestamp DESC LIMIT 200")
    fun observeBlockedLog(): Flow<List<BlockedLogEntity>>

    @Query("SELECT COUNT(*) FROM blocked_log WHERE timestamp >= :since")
    fun observeBlockedCountSince(since: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlockedLog(item: BlockedLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlockedLogs(items: List<BlockedLogEntity>)

    @Query("DELETE FROM blocked_log WHERE timestamp < :olderThan")
    suspend fun pruneBlockedLog(olderThan: Long)

    // Whitelist
    @Query("SELECT domain FROM whitelist_domains ORDER BY domain ASC")
    fun observeWhitelistDomains(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addWhitelistDomain(entity: WhitelistDomainEntity)

    @Query("DELETE FROM whitelist_domains WHERE domain = :domain")
    suspend fun removeWhitelistDomain(domain: String)

    // Search Engines
    @Query("SELECT * FROM search_engines ORDER BY isBuiltIn DESC, name ASC")
    fun observeSearchEngines(): Flow<List<SearchEngineEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchEngine(engine: SearchEngineEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchEngines(engines: List<SearchEngineEntity>)

    @Query("DELETE FROM search_engines WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomSearchEngine(id: String)

    // AI Summary Cache
    @Query("SELECT * FROM ai_summaries WHERE cacheKey = :key LIMIT 1")
    suspend fun getAiSummary(key: String): AiSummaryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiSummary(summary: AiSummaryEntity)

    // Gambling Protection Log
    @Query("SELECT * FROM gambling_log ORDER BY timestamp DESC LIMIT 200")
    fun observeGamblingLog(): Flow<List<GamblingLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGamblingLog(entry: GamblingLogEntity)

    @Query("DELETE FROM gambling_log")
    suspend fun clearGamblingLog()

    // Gambling Whitelist
    @Query("SELECT domain FROM gambling_whitelist ORDER BY domain ASC")
    fun observeGamblingWhitelist(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addGamblingWhitelist(entity: GamblingWhitelistEntity)

    @Query("DELETE FROM gambling_whitelist WHERE domain = :domain")
    suspend fun removeGamblingWhitelist(domain: String)

    // Gambling Warned Daily
    @Query("SELECT * FROM gambling_warned_daily")
    fun observeGamblingWarnedDaily(): Flow<List<GamblingWarnedDailyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markGamblingWarnedDaily(entity: GamblingWarnedDailyEntity)

    @Query("DELETE FROM gambling_warned_daily WHERE dateKey != :todayKey")
    suspend fun pruneGamblingWarnedDaily(todayKey: String)
}

@Database(
    entities = [
        TabEntity::class,
        BookmarkEntity::class,
        FolderEntity::class,
        HistoryEntity::class,
        DownloadEntity::class,
        BlockRuleEntity::class,
        BlockedLogEntity::class,
        WhitelistDomainEntity::class,
        SearchEngineEntity::class,
        AiSummaryEntity::class,
        GamblingLogEntity::class,
        GamblingWhitelistEntity::class,
        GamblingWarnedDailyEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class NivoraDatabase : RoomDatabase() {
    abstract fun dao(): NivoraDao

    companion object {
        @Volatile
        private var INSTANCE: NivoraDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gambling_log` (
                        `id` TEXT NOT NULL,
                        `domain` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `rule` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gambling_whitelist` (
                        `domain` TEXT NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`domain`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gambling_warned_daily` (
                        `domain` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        PRIMARY KEY(`domain`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): NivoraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NivoraDatabase::class.java,
                    "nivora_browser.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
