package com.example.data

import com.example.data.db.AppDatabase
import com.example.data.db.CallHistoryEntity
import com.example.data.db.ContactEntity
import com.example.data.db.RecordingEntity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class SipRepository(private val db: AppDatabase) {

  val callHistory: Flow<List<CallHistoryEntity>> = db.callHistoryDao().observeAll()
  val contacts: Flow<List<ContactEntity>> = db.contactDao().observeAll()
  val recordings: Flow<List<RecordingEntity>> = db.recordingDao().observeAll()

  suspend fun insertCallHistory(entry: CallHistoryEntity): Long =
    withContext(Dispatchers.IO) { db.callHistoryDao().insert(entry) }

  suspend fun updateCallNotesAndTags(id: Long, notes: String, tags: String) =
    withContext(Dispatchers.IO) { db.callHistoryDao().updateNotesAndTags(id, notes, tags) }

  suspend fun deleteCallHistory(id: Long) =
    withContext(Dispatchers.IO) { db.callHistoryDao().deleteById(id) }

  suspend fun deleteCallHistoryIds(ids: List<Long>) =
    withContext(Dispatchers.IO) {
      if (ids.isNotEmpty()) db.callHistoryDao().deleteByIds(ids)
    }

  suspend fun upsertContact(contact: ContactEntity): Long =
    withContext(Dispatchers.IO) { db.contactDao().insert(contact) }

  suspend fun updateContact(contact: ContactEntity) =
    withContext(Dispatchers.IO) { db.contactDao().update(contact) }

  suspend fun deleteContact(id: Long) =
    withContext(Dispatchers.IO) { db.contactDao().deleteById(id) }

  suspend fun findContactByNumber(number: String): ContactEntity? =
    withContext(Dispatchers.IO) { db.contactDao().findByNumber(number) }

  suspend fun insertRecording(recording: RecordingEntity): Long =
    withContext(Dispatchers.IO) { db.recordingDao().insert(recording) }

  suspend fun deleteRecording(recording: RecordingEntity) =
    withContext(Dispatchers.IO) {
      try {
        val file = File(recording.filePath)
        if (file.exists()) file.delete()
      } catch (_: Exception) {
        // Ignore file delete errors
      }
      db.recordingDao().deleteById(recording.id)
    }

  suspend fun deleteAllRecordings(currentList: List<RecordingEntity>) =
    withContext(Dispatchers.IO) {
      currentList.forEach { rec ->
        try {
          val file = File(rec.filePath)
          if (file.exists()) file.delete()
        } catch (_: Exception) {
          // Ignore individual file error
        }
      }
      db.recordingDao().deleteAll()
    }
}
