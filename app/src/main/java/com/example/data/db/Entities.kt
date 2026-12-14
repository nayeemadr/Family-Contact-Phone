package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "call_history")
data class CallHistoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val remoteNumber: String,
  val remoteName: String = "",
  val direction: String, // INCOMING, OUTGOING, MISSED
  val timestampMs: Long = System.currentTimeMillis(),
  val durationSeconds: Long = 0L,
  val notes: String = "",
  val tags: String = "",
  val recordingFilePath: String? = null,
  val estimatedCost: Double = 0.0,
)

@Entity(tableName = "contacts")
data class ContactEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val primaryNumber: String,
  val secondaryNumber: String = "",
  val email: String = "",
  val company: String = "",
  val isFavorite: Boolean = false,
  val speedDialSlot: Int? = null,
)

@Entity(tableName = "recordings")
data class RecordingEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val phoneNumber: String,
  val displayName: String = "",
  val filePath: String,
  val timestampMs: Long = System.currentTimeMillis(),
  val durationSeconds: Long = 0L,
  val fileSizeBytes: Long = 0L,
)
