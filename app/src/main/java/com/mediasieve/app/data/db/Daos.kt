package com.mediasieve.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<CategoryEntity>)

    @Update
    suspend fun update(entity: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE categories SET gestureDirection = NULL WHERE gestureDirection = :direction AND id != :exceptId")
    suspend fun clearGestureDirection(direction: String, exceptId: Long)
}

@Dao
interface AiAnalysisDao {
    @Query("SELECT * FROM ai_cache WHERE filePath = :path LIMIT 1")
    suspend fun getByPath(path: String): AiAnalysisEntity?

    @Query("SELECT * FROM ai_cache")
    suspend fun getAll(): List<AiAnalysisEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AiAnalysisEntity)

    @Query("DELETE FROM ai_cache WHERE filePath = :path")
    suspend fun deleteByPath(path: String)

    @Query("DELETE FROM ai_cache")
    suspend fun clearAll()
}

@Dao
interface TrashDao {
    @Query("SELECT * FROM trash_entries ORDER BY deletedAtMs DESC")
    fun observeAll(): Flow<List<TrashEntity>>

    @Query("SELECT * FROM trash_entries ORDER BY deletedAtMs DESC")
    suspend fun getAll(): List<TrashEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: TrashEntity): Long

    @Query("DELETE FROM trash_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM trash_entries WHERE trashPath = :trashPath")
    suspend fun deleteByTrashPath(trashPath: String)

    @Query("DELETE FROM trash_entries")
    suspend fun clearAll()
}

@Dao
interface OperationDao {
    @Query("SELECT * FROM operation_records ORDER BY timestampMs DESC, id DESC LIMIT 400")
    fun observeRecent(): Flow<List<OperationEntity>>

    @Query("SELECT * FROM operation_records WHERE undone = 0 ORDER BY timestampMs DESC, id DESC LIMIT 1")
    suspend fun getLatestUndoable(): OperationEntity?

    @Query("SELECT * FROM operation_records WHERE batchId = :batchId AND undone = 0 ORDER BY id DESC")
    suspend fun getUndoableByBatch(batchId: String): List<OperationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: OperationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<OperationEntity>)

    @Query("UPDATE operation_records SET undone = 1 WHERE id = :id")
    suspend fun markUndone(id: Long)

    @Query("DELETE FROM operation_records")
    suspend fun clearAll()
}

@Dao
interface RecentFolderDao {
    @Query("SELECT * FROM recent_folders ORDER BY lastOpenedMs DESC LIMIT 20")
    fun observeRecent(): Flow<List<RecentFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentFolderEntity)

    @Query("DELETE FROM recent_folders WHERE path = :path")
    suspend fun deleteByPath(path: String)
}

@Dao
interface PinnedFolderDao {
    @Query("SELECT * FROM pinned_folders ORDER BY sortOrder ASC, pinnedAtMs DESC")
    fun observeAll(): Flow<List<PinnedFolderEntity>>

    @Query("SELECT * FROM pinned_folders ORDER BY sortOrder ASC, pinnedAtMs DESC")
    suspend fun getAll(): List<PinnedFolderEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM pinned_folders WHERE path = :path)")
    suspend fun isPinned(path: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PinnedFolderEntity)

    @Query("DELETE FROM pinned_folders WHERE path = :path")
    suspend fun deleteByPath(path: String)
}
