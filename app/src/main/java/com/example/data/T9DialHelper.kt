package com.example.data

import com.example.data.db.ContactEntity

object T9DialHelper {

  private fun charToT9Digit(c: Char): Char? {
    return when (c.lowercaseChar()) {
      'a', 'b', 'c' -> '2'
      'd', 'e', 'f' -> '3'
      'g', 'h', 'i' -> '4'
      'j', 'k', 'l' -> '5'
      'm', 'n', 'o' -> '6'
      'p', 'q', 'r', 's' -> '7'
      't', 'u', 'v' -> '8'
      'w', 'x', 'y', 'z' -> '9'
      in '0'..'9' -> c
      else -> null
    }
  }

  fun toT9Digits(name: String): String {
    val sb = StringBuilder()
    for (ch in name) {
      charToT9Digit(ch)?.let { sb.append(it) }
    }
    return sb.toString()
  }

  fun matchContacts(queryDigits: String, contacts: List<ContactEntity>, limit: Int = 5): List<ContactEntity> {
    if (queryDigits.length < 2) return emptyList()
    val cleanQuery = queryDigits.filter { it.isDigit() }
    if (cleanQuery.length < 2) return emptyList()

    return contacts
      .filter { contact ->
        val nameDigits = toT9Digits(contact.name)
        val wordStartsMatch =
          contact.name
            .split(' ', '-', '_')
            .filter { it.isNotBlank() }
            .any { word -> toT9Digits(word).startsWith(cleanQuery) }
        val numberMatches =
          contact.primaryNumber.filter { it.isDigit() }.contains(cleanQuery) ||
            contact.secondaryNumber.filter { it.isDigit() }.contains(cleanQuery)
        nameDigits.contains(cleanQuery) || wordStartsMatch || numberMatches
      }
      .take(limit)
  }
}
