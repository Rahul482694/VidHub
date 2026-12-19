package com.rahul.vidhub.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** One row per video (local file URI or stream URL). */
@Entity(tableName = "progress")
data class WatchProgress(
    @PrimaryKey val videoKey: String,
    val positionMs: Long,
    val durationMs: Long,
    val lastPlayed: Long,
    val watched: Boolean
) {
    val fraction: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

@Dao
interface ProgressDao {
    @Query("SELECT * FROM progress")
    fun observeAll(): Flow<List<WatchProgress>>

    @Query("SELECT * FROM progress WHERE videoKey = :key LIMIT 1")
    suspend fun get(key: String): WatchProgress?

    @Upsert
    suspend fun upsert(p: WatchProgress)

    @Query("DELETE FROM progress WHERE videoKey = :key")
    suspend fun clear(key: String)
}

@Database(entities = [WatchProgress::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun progress(): ProgressDao

    companion object {
        @Volatile
        private var instance: AppDb? = null

        fun get(context: Context): AppDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, AppDb::class.java, "vidhub.db"
            ).build().also { instance = it }
        }
    }
}
