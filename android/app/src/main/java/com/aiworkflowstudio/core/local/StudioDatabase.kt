package com.aiworkflowstudio.core.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Database
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_workflows")
data class WorkflowEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val schemaVersion: String,
    val isActive: Boolean,
    val tagsCsv: String,
    val version: Int,
    val nodeCount: Int,
    val edgeCount: Int,
    val updatedAt: String,
)

@Dao
interface WorkflowDao {
    @Query("SELECT * FROM cached_workflows ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<WorkflowEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<WorkflowEntity>)

    @Query("DELETE FROM cached_workflows")
    suspend fun clearAll()

    @Query("DELETE FROM cached_workflows WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [WorkflowEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class StudioDatabase : RoomDatabase() {
    abstract fun workflowDao(): WorkflowDao
}
