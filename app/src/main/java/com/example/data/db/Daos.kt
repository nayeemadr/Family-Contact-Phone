package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CallHistoryDao {
  @Query("SELECT * FROM call_history ORDER BY timestampMs DESC")
  fun observeAll(): Flow<List<CallHistoryEntity>>

  @Query("SELECT * FROM call_history WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): CallHistoryEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entry: CallHistoryEntity): Long

  @Update
  suspend fun update(entry: CallHistoryEntity)

  @Query("UPDATE call_history SET notes = :notes, tags = :tags WHERE id = :id")
  suspend fun updateNotesAndTags(id: Long, notes: String, tags: String)

  @Query("DELETE FROM call_history WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM call_history WHERE id IN (:ids)")
  suspend fun deleteByIds(ids: List<Long>)
}

@Dao
interface ContactDao {
  @Query("SELECT * FROM contacts ORDER BY name COLLATE NOCASE ASC")
  fun observeAll(): Flow<List<ContactEntity>>

  @Query("SELECT * FROM contacts WHERE primaryNumber = :number OR secondaryNumber = :number LIMIT 1")
  suspend fun findByNumber(number: String): ContactEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(contact: ContactEntity): Long

  @Update
  suspend fun update(contact: ContactEntity)

  @Query("DELETE FROM contacts WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface RecordingDao {
  @Query("SELECT * FROM recordings ORDER BY timestampMs DESC")
  fun observeAll(): Flow<List<RecordingEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(recording: RecordingEntity): Long

  @Query("DELETE FROM recordings WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM recordings")
  suspend fun deleteAll()
}
