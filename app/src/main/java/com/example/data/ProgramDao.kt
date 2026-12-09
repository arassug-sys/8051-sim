package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.model.SavedProgram
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgramDao {
  @Query("SELECT * FROM saved_programs ORDER BY updatedAt DESC")
  fun observePrograms(): Flow<List<SavedProgram>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertProgram(program: SavedProgram): Long

  @Query("UPDATE saved_programs SET title = :title, code = :code, updatedAt = :updatedAt WHERE id = :id")
  suspend fun updateProgram(id: Long, title: String, code: String, updatedAt: Long): Int

  @Query("DELETE FROM saved_programs WHERE id = :id")
  suspend fun deleteProgramById(id: Long)
}
