package com.mexxz.enhancer.core.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "project_drafts")
data class DraftEntity(
    @PrimaryKey val id: String,
    val title: String,
    val uriString: String,
    val mediaType: String, // "VIDEO" or "PHOTO"
    val width: Int,
    val height: Int,
    val fps: Float,
    val durationMs: Long,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val thumbnailPath: String?,
    val stateJson: String,
    val updatedAtMs: Long
)

@Dao
interface DraftDao {
    @Query("SELECT * FROM project_drafts ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<DraftEntity>>

    @Query("SELECT * FROM project_drafts ORDER BY updatedAtMs DESC")
    suspend fun getAll(): List<DraftEntity>

    @Query("SELECT * FROM project_drafts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DraftEntity)

    @Query("DELETE FROM project_drafts WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM project_drafts")
    suspend fun clearAll()
}

@Database(entities = [DraftEntity::class], version = 1, exportSchema = false)
abstract class MexxzDatabase : RoomDatabase() {
    abstract fun draftDao(): DraftDao
}
