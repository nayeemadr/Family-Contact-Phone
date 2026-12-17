package com.example.data

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class ParsedBalance(
  val amount: Double,
  val currency: String,
)

object BalanceParser {

  private val JSON_AMOUNT_KEYS =
    listOf(
      "balance",
      "credit",
      "amount",
      "money",
      "remaining_balance",
      "remainingBalance",
      "account_balance",
      "accountBalance",
      "wallet",
      "funds",
    )

  private val JSON_CURRENCY_KEYS =
    listOf("currency_symbol", "currencySymbol", "currency", "unit", "symbol")

  private val JSON_NESTED_KEYS = listOf("data", "account", "result", "user", "wallet")

  private val XML_AMOUNT_REGEX =
    Regex(
      "<(?:balance|credit|amount|money|remaining_balance)[^>]*>\\s*([^<]+?)\\s*</",
      RegexOption.IGNORE_CASE,
    )

  private val XML_CURRENCY_REGEX =
    Regex("<(?:currency|unit|symbol)[^>]*>\\s*([^<]+?)\\s*</", RegexOption.IGNORE_CASE)

  private val LABELED_BALANCE_REGEX =
    Regex(
      "(?:balance|credit|remaining|amount|fund|account\\s*balance)\\s*[:=\\-]?\\s*(?:is\\s+)?([৳$€£₹]|BDT|USD|EUR|GBP|INR|TK|TAKA)?\\s*(-?\\d+(?:[.,]\\d+)?)\\s*(BDT|USD|EUR|GBP|INR|TK|TAKA|[৳$€£₹])?",
      RegexOption.IGNORE_CASE,
    )

  private val CURRENCY_FIRST_REGEX =
    Regex("([৳$€£₹]|BDT|USD|EUR|GBP|INR|TK|TAKA)\\s*(-?\\d+(?:[.,]\\d+)?)", RegexOption.IGNORE_CASE)

  private val NUMBER_FIRST_REGEX =
    Regex("(-?\\d+(?:[.,]\\d+)?)\\s*(BDT|USD|EUR|GBP|INR|TK|TAKA|[৳$€£₹])", RegexOption.IGNORE_CASE)

  private val PLAIN_NUMBER_REGEX = Regex("^\\s*(-?\\d+(?:\\.\\d+)?)\\s*$")

  fun parseFromText(rawText: String, defaultCurrency: String = "৳"): ParsedBalance? {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty()) return null

    // 1. JSON payload
    if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
      parseFromJson(trimmed, defaultCurrency)?.let { return it }
    }

    // 2. XML payload
    XML_AMOUNT_REGEX.find(trimmed)?.let { match ->
      val inner = match.groupValues[1].trim()
      val xmlCurrency = XML_CURRENCY_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
      val fallback = xmlCurrency?.let(::normalizeCurrency) ?: defaultCurrency
      parseAmountChunk(inner, fallback)?.let { return it }
    }

    // 3. Labeled balance text (SIP MESSAGE / NOTIFY / plain API)
    LABELED_BALANCE_REGEX.find(trimmed)?.let { match ->
      val prefixCur = match.groupValues[1]
      val numStr = match.groupValues[2].replace(",", "")
      val suffixCur = match.groupValues[3]
      val amount = numStr.toDoubleOrNull()
      if (amount != null) {
        val currency =
          normalizeCurrency(prefixCur.ifBlank { suffixCur }.ifBlank { defaultCurrency })
        return ParsedBalance(amount = amount, currency = currency)
      }
    }

    // 4. Currency + number or number + currency
    CURRENCY_FIRST_REGEX.find(trimmed)?.let { match ->
      val amount = match.groupValues[2].replace(",", "").toDoubleOrNull()
      if (amount != null) {
        return ParsedBalance(
          amount = amount,
          currency = normalizeCurrency(match.groupValues[1]),
        )
      }
    }
    NUMBER_FIRST_REGEX.find(trimmed)?.let { match ->
      val amount = match.groupValues[1].replace(",", "").toDoubleOrNull()
      if (amount != null) {
        return ParsedBalance(
          amount = amount,
          currency = normalizeCurrency(match.groupValues[2]),
        )
      }
    }

    // 5. Bare numeric string (e.g., "125.50")
    PLAIN_NUMBER_REGEX.find(trimmed)?.let { match ->
      val amount = match.groupValues[1].toDoubleOrNull()
      if (amount != null) {
        return ParsedBalance(amount = amount, currency = normalizeCurrency(defaultCurrency))
      }
    }

    return null
  }

  /** Stricter parser for unsolicited SIP MESSAGE/NOTIFY text so normal messages aren't misread. */
  fun parseFromSipText(rawText: String, defaultCurrency: String = "৳"): ParsedBalance? {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty()) return null
    val looksLikeBalance =
      trimmed.contains("balance", ignoreCase = true) ||
        trimmed.contains("credit", ignoreCase = true) ||
        trimmed.contains("taka", ignoreCase = true) ||
        trimmed.contains("bdt", ignoreCase = true) ||
        trimmed.contains("৳") ||
        trimmed.contains("usd", ignoreCase = true)
    if (!looksLikeBalance) return null
    return parseFromText(trimmed, defaultCurrency)
  }

  private fun parseFromJson(jsonString: String, defaultCurrency: String): ParsedBalance? {
    return try {
      val root = JSONObject(jsonString)
      extractFromJsonObject(root, defaultCurrency)
    } catch (_: Exception) {
      null
    }
  }

  private fun extractFromJsonObject(obj: JSONObject, defaultCurrency: String): ParsedBalance? {
    var detectedCurrency = defaultCurrency
    for (curKey in JSON_CURRENCY_KEYS) {
      val rawCur = obj.optString(curKey, "").trim()
      if (rawCur.isNotEmpty() && !rawCur.equals("null", ignoreCase = true)) {
        detectedCurrency = normalizeCurrency(rawCur)
        break
      }
    }

    for (key in JSON_AMOUNT_KEYS) {
      if (!obj.has(key) || obj.isNull(key)) continue
      val value = obj.opt(key)
      when (value) {
        is Number -> {
          return ParsedBalance(amount = value.toDouble(), currency = detectedCurrency)
        }
        is String -> {
          parseAmountChunk(value, detectedCurrency)?.let { return it }
        }
      }
    }

    for (nestedKey in JSON_NESTED_KEYS) {
      val nested = obj.optJSONObject(nestedKey) ?: continue
      extractFromJsonObject(nested, detectedCurrency)?.let { return it }
    }

    return null
  }

  private fun parseAmountChunk(chunk: String, defaultCurrency: String): ParsedBalance? {
    val clean = chunk.trim()
    clean.toDoubleOrNull()?.let {
      return ParsedBalance(amount = it, currency = normalizeCurrency(defaultCurrency))
    }
    CURRENCY_FIRST_REGEX.find(clean)?.let { m ->
      val num = m.groupValues[2].replace(",", "").toDoubleOrNull()
      if (num != null) {
        return ParsedBalance(amount = num, currency = normalizeCurrency(m.groupValues[1]))
      }
    }
    NUMBER_FIRST_REGEX.find(clean)?.let { m ->
      val num = m.groupValues[1].replace(",", "").toDoubleOrNull()
      if (num != null) {
        return ParsedBalance(amount = num, currency = normalizeCurrency(m.groupValues[2]))
      }
    }
    return null
  }

  fun normalizeCurrency(raw: String): String {
    return when (raw.trim().uppercase(Locale.US)) {
      "", "৳", "BDT", "TK", "TAKA" -> "৳"
      "$", "USD" -> "$"
      "€", "EUR" -> "€"
      "£", "GBP" -> "£"
      "₹", "INR" -> "₹"
      else -> raw.trim().take(4)
    }
  }

  fun formatBalance(amount: Double, currency: String): String {
    val safeCurrency = normalizeCurrency(currency)
    val formattedNumber = String.format(Locale.US, "%.2f", amount)
    return if (safeCurrency.length == 1) {
      "$safeCurrency $formattedNumber"
    } else {
      "$formattedNumber $safeCurrency"
    }
  }
}

class BalanceRepository {

  suspend fun fetchFromApi(
    urlTemplate: String,
    username: String,
    password: String,
    domain: String,
    fallbackCurrency: String = "৳",
  ): Result<ParsedBalance> =
    withContext(Dispatchers.IO) {
      try {
        val resolvedUrl =
          urlTemplate
            .trim()
            .replace("{username}", URLEncoder.encode(username.trim(), "UTF-8"))
            .replace("{password}", URLEncoder.encode(password, "UTF-8"))
            .replace("{domain}", URLEncoder.encode(domain.trim(), "UTF-8"))

        if (
          !resolvedUrl.startsWith("https://", ignoreCase = true) &&
            !resolvedUrl.startsWith("http://", ignoreCase = true)
        ) {
          return@withContext Result.failure(
            IllegalArgumentException("Balance URL must start with https:// or http://")
          )
        }

        val connection =
          (URL(resolvedUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json, text/plain, */*")
          }

        try {
          val code = connection.responseCode
          val stream =
            if (code in 200..299) connection.inputStream else connection.errorStream
          val body =
            stream?.use { input ->
              val reader = BufferedReader(InputStreamReader(input))
              val sb = StringBuilder()
              val buf = CharArray(1024)
              var total = 0
              while (total < MAX_RESPONSE_CHARS) {
                val read = reader.read(buf)
                if (read <= 0) break
                sb.append(buf, 0, read)
                total += read
              }
              sb.toString()
            }.orEmpty()

          if (code !in 200..299) {
            return@withContext Result.failure(
              IllegalStateException("Balance server returned HTTP $code")
            )
          }

          val parsed =
            BalanceParser.parseFromText(body, fallbackCurrency)
              ?: return@withContext Result.failure(
                IllegalStateException("Could not parse balance from server response")
              )
          Result.success(parsed)
        } finally {
          connection.disconnect()
        }
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  companion object {
    private const val MAX_RESPONSE_CHARS = 16_384
  }
}
