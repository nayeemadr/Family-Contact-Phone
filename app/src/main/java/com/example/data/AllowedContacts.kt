package com.example.data

enum class ContactAccent {
  AMBER,
  ROSE,
  CYAN,
  EMERALD,
  INDIGO,
  VIOLET,
  TEAL,
}

enum class DialFormatStyle {
  LOCAL_11,
  E164_NO_PLUS,
  E164_PLUS,
}

data class AllowedContact(
  val id: String,
  val name: String,
  val phoneNumber: String,
  val formattedNumber: String,
  val initials: String,
  val accent: ContactAccent,
) {
  /** 11-digit local Bangladesh format (e.g. "01704869661") expected by most BD IPTSP SIP gateways. */
  val localDialNumber: String
    get() {
      val digits = phoneNumber.filter { it.isDigit() }
      return if (digits.startsWith("880") && digits.length == 13) {
        "0${digits.substring(3)}"
      } else {
        digits
      }
    }

  /** 13-digit country-code format without '+' (e.g. "8801704869661"). */
  val countryDialNumber: String
    get() = phoneNumber.filter { it.isDigit() }

  fun dialNumberFor(style: DialFormatStyle): String =
    when (style) {
      DialFormatStyle.LOCAL_11 -> localDialNumber
      DialFormatStyle.E164_NO_PLUS -> countryDialNumber
      DialFormatStyle.E164_PLUS -> phoneNumber
    }

  fun dialCandidates(preferredFirst: DialFormatStyle = DialFormatStyle.LOCAL_11): List<Pair<DialFormatStyle, String>> {
    val orderedStyles =
      listOf(preferredFirst) + DialFormatStyle.entries.filter { it != preferredFirst }
    val seen = mutableSetOf<String>()
    return orderedStyles.mapNotNull { style ->
      val value = dialNumberFor(style)
      if (value.isNotBlank() && seen.add(value)) style to value else null
    }
  }
}

object AllowedContacts {

  val all: List<AllowedContact> =
    listOf(
      AllowedContact(
        id = "baba",
        name = "Baba",
        phoneNumber = "+8801704869661",
        formattedNumber = "+880 1704-869661",
        initials = "B",
        accent = ContactAccent.AMBER,
      ),
      AllowedContact(
        id = "ma",
        name = "Ma",
        phoneNumber = "+8801999015705",
        formattedNumber = "+880 1999-015705",
        initials = "M",
        accent = ContactAccent.ROSE,
      ),
      AllowedContact(
        id = "sujon",
        name = "Sujon",
        phoneNumber = "+8801752825489",
        formattedNumber = "+880 1752-825489",
        initials = "S",
        accent = ContactAccent.CYAN,
      ),
      AllowedContact(
        id = "taslima",
        name = "Taslima",
        phoneNumber = "+8801773422997",
        formattedNumber = "+880 1773-422997",
        initials = "T",
        accent = ContactAccent.TEAL,
      ),
      AllowedContact(
        id = "shohel",
        name = "Shohel",
        phoneNumber = "+8801725163061",
        formattedNumber = "+880 1725-163061",
        initials = "SH",
        accent = ContactAccent.EMERALD,
      ),
      AllowedContact(
        id = "nayeem",
        name = "Nayeem",
        phoneNumber = "+8801603286915",
        formattedNumber = "+880 1603-286915",
        initials = "N",
        accent = ContactAccent.INDIGO,
      ),
      AllowedContact(
        id = "nayeem_ryze",
        name = "Nayeem Ryze",
        phoneNumber = "+8801410118986",
        formattedNumber = "+880 1410-118986",
        initials = "NR",
        accent = ContactAccent.VIOLET,
      ),
    )

  private val byDigitsKey: Map<String, AllowedContact> =
    all.associateBy { normalizeDigitsKey(it.phoneNumber) }

  fun findByNumber(raw: String?): AllowedContact? {
    if (raw.isNullOrBlank()) return null
    val key = normalizeDigitsKey(raw)
    if (key.isEmpty()) return null
    return byDigitsKey[key]
  }

  fun isAllowed(raw: String?): Boolean = findByNumber(raw) != null

  fun canonicalDialNumber(raw: String?): String? = findByNumber(raw)?.phoneNumber

  /**
   * Normalizes phone/SIP strings to a canonical 10-digit BD subscriber key when applicable
   * (e.g., "+8801704869661", "8801704869661", "01704869661" all map to "1704869661"),
   * so SIP server formatting variations still match the approved contact strictly.
   */
  fun normalizeDigitsKey(raw: String): String {
    val trimmed = raw.trim()
    val insideParens =
      Regex("\\(([^)]+)\\)\\s*$").find(trimmed)?.groupValues?.getOrNull(1)?.trim()
    val candidate =
      (insideParens ?: trimmed)
        .removePrefix("sip:")
        .removePrefix("SIP:")
        .substringBefore('@')
        .trim()
    val digits = candidate.filter { it.isDigit() }
    if (digits.isEmpty()) return ""
    return when {
      digits.startsWith("880") && digits.length == 13 -> digits.substring(3)
      digits.startsWith("0") && digits.length == 11 -> digits.substring(1)
      else -> digits
    }
  }
}
