package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_programs")
data class SavedProgram(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val title: String,
  val code: String,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)
