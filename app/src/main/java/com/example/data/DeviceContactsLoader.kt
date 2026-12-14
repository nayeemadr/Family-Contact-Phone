package com.example.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.example.data.db.ContactEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DevicePhoneNumber(
  val number: String,
  val label: String,
)

data class DeviceContact(
  val id: Long,
  val name: String,
  val numbers: List<DevicePhoneNumber>,
) {
  val primaryNumber: String
    get() = numbers.firstOrNull()?.number.orEmpty()

  fun toVirtualContactEntity(): ContactEntity =
    ContactEntity(
      id = -id,
      name = name,
      primaryNumber = numbers.getOrNull(0)?.number.orEmpty(),
      secondaryNumber = numbers.getOrNull(1)?.number.orEmpty(),
    )
}

object DeviceContactsLoader {

  fun hasContactsPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
      PackageManager.PERMISSION_GRANTED

  suspend fun loadContacts(context: Context): List<DeviceContact> =
    withContext(Dispatchers.IO) {
      if (!hasContactsPermission(context)) return@withContext emptyList()

      val grouped = linkedMapOf<Long, Pair<String, MutableList<DevicePhoneNumber>>>()
      val seenNumbersPerContact = mutableMapOf<Long, MutableSet<String>>()

      val projection =
        arrayOf(
          ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
          ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
          ContactsContract.CommonDataKinds.Phone.NUMBER,
          ContactsContract.CommonDataKinds.Phone.TYPE,
          ContactsContract.CommonDataKinds.Phone.LABEL,
        )

      try {
        context.contentResolver
          .query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC",
          )
          ?.use { cursor ->
            val idIdx =
              cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val nameIdx =
              cursor.getColumnIndexOrThrow(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY
              )
            val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val typeIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.TYPE)
            val labelIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.LABEL)

            while (cursor.moveToNext()) {
              val contactId = cursor.getLong(idIdx)
              val rawName = cursor.getString(nameIdx)?.trim().orEmpty()
              val rawNumber = cursor.getString(numIdx)?.trim().orEmpty()
              if (rawNumber.isBlank()) continue

              val normalizedKey = normalizeNumberForComparison(rawNumber)
              if (normalizedKey.isEmpty()) continue

              val seenSet = seenNumbersPerContact.getOrPut(contactId) { mutableSetOf() }
              if (!seenSet.add(normalizedKey)) continue

              val type = cursor.getInt(typeIdx)
              val customLabel = cursor.getString(labelIdx)
              val typeLabel =
                ContactsContract.CommonDataKinds.Phone.getTypeLabel(
                    context.resources,
                    type,
                    customLabel,
                  )
                  ?.toString()
                  .orEmpty()

              val displayName = rawName.ifBlank { rawNumber }
              val entry =
                grouped.getOrPut(contactId) { displayName to mutableListOf() }
              entry.second.add(DevicePhoneNumber(number = rawNumber, label = typeLabel))
            }
          }
      } catch (_: Exception) {
        return@withContext emptyList()
      }

      grouped.entries.map { (id, pair) ->
        DeviceContact(id = id, name = pair.first, numbers = pair.second)
      }
    }

  fun findContactNameByNumber(context: Context, phoneNumber: String): String? {
    if (!hasContactsPermission(context)) return null
    val targetDigits = normalizeNumberForComparison(phoneNumber)
    if (targetDigits.isEmpty()) return null

    try {
      val uri =
        android.net.Uri.withAppendedPath(
          ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
          android.net.Uri.encode(phoneNumber.trim()),
        )
      context.contentResolver
        .query(
          uri,
          arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
          null,
          null,
          null,
        )
        ?.use { cursor ->
          if (cursor.moveToFirst()) {
            val name = cursor.getString(0)?.trim()
            if (!name.isNullOrBlank()) return name
          }
        }
    } catch (_: Exception) {
      // Ignore lookup failure
    }
    return null
  }

  fun normalizeNumberForComparison(raw: String): String {
    val trimmed = raw.trim()
    // Handle "DisplayName (1001)" format extracted by SipManager
    val insideParens =
      Regex("\\(([^)]+)\\)\\s*$").find(trimmed)?.groupValues?.getOrNull(1)?.trim()
    val candidate = (insideParens ?: trimmed).removePrefix("sip:").removePrefix("SIP:")
    val beforeAt = candidate.substringBefore('@').trim()
    return beforeAt.replace(Regex("[\\s\\-()]+"), "")
  }
}
