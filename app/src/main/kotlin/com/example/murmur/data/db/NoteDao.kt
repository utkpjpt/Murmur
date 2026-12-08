package com.example.murmur.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
  @Query("SELECT * FROM notes ORDER BY isPinned DESC, createdAtMillis DESC")
  fun observeAll(): Flow<List<NoteEntity>>

  @Query("SELECT * FROM notes ORDER BY isPinned DESC, createdAtMillis DESC")
  suspend fun getAll(): List<NoteEntity>

  @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
  fun observeById(id: String): Flow<NoteEntity?>

  @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): NoteEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: NoteEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(entities: List<NoteEntity>)

  @Query("DELETE FROM notes WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("DELETE FROM notes WHERE id IN (:ids)")
  suspend fun deleteByIds(ids: List<String>)

  @Query("SELECT * FROM saved_views ORDER BY name ASC")
  fun observeSavedViews(): Flow<List<SavedViewEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSavedView(view: SavedViewEntity)

  @Query("DELETE FROM saved_views WHERE id = :id")
  suspend fun deleteSavedView(id: String)
}
