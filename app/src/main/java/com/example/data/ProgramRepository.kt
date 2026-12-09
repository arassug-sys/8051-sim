package com.example.data

import android.content.Context
import com.example.model.SavedProgram
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

class ProgramRepository(
  private val programDao: ProgramDao,
) {
  constructor(context: Context) : this(
    SimDatabase.getInstance(context).programDao(),
  )

  fun observePrograms(): Flow<List<SavedProgram>> = programDao.observePrograms()

  suspend fun createProgram(title: String, code: String): Result<SavedProgram> {
    return try {
      val cleanTitle = title.trim()
      require(cleanTitle.length in 1..MAX_TITLE_LENGTH) {
        "Program title must be 1 to $MAX_TITLE_LENGTH characters."
      }
      require(code.isNotBlank() && code.length <= MAX_CODE_LENGTH) {
        "Program code must be 1 to $MAX_CODE_LENGTH characters."
      }
      val now = System.currentTimeMillis()
      val entity = SavedProgram(
        title = cleanTitle,
        code = code,
        createdAt = now,
        updatedAt = now,
      )
      val id = programDao.insertProgram(entity)
      Result.success(entity.copy(id = id))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun updateProgram(programId: Long, title: String, code: String): Result<Unit> {
    return try {
      require(programId > 0L) { "Program ID must be valid for update." }
      val cleanTitle = title.trim()
      require(cleanTitle.length in 1..MAX_TITLE_LENGTH) {
        "Program title must be 1 to $MAX_TITLE_LENGTH characters."
      }
      require(code.isNotBlank() && code.length <= MAX_CODE_LENGTH) {
        "Program code must be 1 to $MAX_CODE_LENGTH characters."
      }
      val rows = programDao.updateProgram(
        id = programId,
        title = cleanTitle,
        code = code,
        updatedAt = System.currentTimeMillis(),
      )
      if (rows == 0) {
        Result.failure(IllegalStateException("Saved program no longer exists."))
      } else {
        Result.success(Unit)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun deleteProgram(programId: Long): Result<Unit> {
    return try {
      require(programId > 0L) { "Program ID must be valid for delete." }
      programDao.deleteProgramById(programId)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  companion object {
    const val MAX_TITLE_LENGTH = 80
    const val MAX_CODE_LENGTH = 32000
  }
}
