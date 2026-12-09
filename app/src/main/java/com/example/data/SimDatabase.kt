package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.SavedProgram

@Database(entities = [SavedProgram::class], version = 1, exportSchema = false)
abstract class SimDatabase : RoomDatabase() {
  abstract fun programDao(): ProgramDao

  companion object {
    @Volatile
    private var INSTANCE: SimDatabase? = null

    fun getInstance(context: Context): SimDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          SimDatabase::class.java,
          "sim8051_programs.db",
        ).build().also { INSTANCE = it }
      }
    }
  }
}
