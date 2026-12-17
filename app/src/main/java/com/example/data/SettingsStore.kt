package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "sip_dialer_settings")

data class DialerSettings(
  val voicemailNumber: String = "",
  val speedDialSlots: Map<Int, String> = emptyMap(),
  val emergencyNumbers: Set<String> = DEFAULT_EMERGENCY_NUMBERS,
  val hideCallerIdAlways: Boolean = false,
  val dtmfToneEnabled: Boolean = true,
  val videoEnabled: Boolean = false,
  val autoRecordAllCalls: Boolean = false,
  val lastDialedNumber: String = "",
  val customTags: Set<String> = DEFAULT_TAGS,
  val balanceAmount: Double? = null,
  val balanceCurrency: String = "৳",
  val callRatePerMinute: Double = 0.0,
  val balanceSource: String = "",
  val balanceUpdatedAtMs: Long = 0L,
) {
  fun resolvedSpeedDial(slot: Int): String? {
    val explicit = speedDialSlots[slot]?.trim().orEmpty()
    if (explicit.isNotEmpty()) return explicit
    if (slot == 1 && voicemailNumber.isNotBlank()) return voicemailNumber.trim()
    return null
  }

  companion object {
    val DEFAULT_EMERGENCY_NUMBERS = setOf("999", "112", "911", "000")
    val DEFAULT_TAGS = setOf("Work", "Important", "Personal")
  }
}

class SettingsStore(private val context: Context) {

  private val dataStore = context.applicationContext.settingsDataStore

  val settingsFlow: Flow<DialerSettings> =
    dataStore.data
      .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
      .map { prefs ->
        val speedDialMap = mutableMapOf<Int, String>()
        for (slot in 1..9) {
          val value = prefs[stringPreferencesKey("speed_dial_$slot")].orEmpty()
          if (value.isNotBlank()) {
            speedDialMap[slot] = value
          }
        }
        DialerSettings(
          voicemailNumber = prefs[KEY_VOICEMAIL_NUMBER].orEmpty(),
          speedDialSlots = speedDialMap,
          emergencyNumbers =
            prefs[KEY_EMERGENCY_NUMBERS] ?: DialerSettings.DEFAULT_EMERGENCY_NUMBERS,
          hideCallerIdAlways = prefs[KEY_HIDE_CALLER_ID] ?: false,
          dtmfToneEnabled = prefs[KEY_DTMF_TONE] ?: true,
          videoEnabled = prefs[KEY_VIDEO_ENABLED] ?: false,
          autoRecordAllCalls = prefs[KEY_AUTO_RECORD] ?: false,
          lastDialedNumber = prefs[KEY_LAST_DIALED].orEmpty(),
          customTags = prefs[KEY_CUSTOM_TAGS] ?: DialerSettings.DEFAULT_TAGS,
          balanceAmount = prefs[KEY_BALANCE_AMOUNT],
          balanceCurrency = prefs[KEY_BALANCE_CURRENCY] ?: "৳",
          callRatePerMinute = prefs[KEY_CALL_RATE_PER_MIN] ?: 0.0,
          balanceSource = prefs[KEY_BALANCE_SOURCE].orEmpty(),
          balanceUpdatedAtMs = prefs[KEY_BALANCE_UPDATED_AT] ?: 0L,
        )
      }

  suspend fun setVoicemailNumber(number: String) {
    dataStore.edit { it[KEY_VOICEMAIL_NUMBER] = number.trim() }
  }

  suspend fun setSpeedDial(slot: Int, number: String) {
    if (slot !in 1..9) return
    val key = stringPreferencesKey("speed_dial_$slot")
    dataStore.edit { prefs ->
      val clean = number.trim()
      if (clean.isEmpty()) prefs.remove(key) else prefs[key] = clean
    }
  }

  suspend fun addEmergencyNumber(number: String) {
    val clean = number.trim()
    if (clean.isEmpty()) return
    dataStore.edit { prefs ->
      val current = prefs[KEY_EMERGENCY_NUMBERS] ?: DialerSettings.DEFAULT_EMERGENCY_NUMBERS
      prefs[KEY_EMERGENCY_NUMBERS] = current + clean
    }
  }

  suspend fun removeEmergencyNumber(number: String) {
    dataStore.edit { prefs ->
      val current = prefs[KEY_EMERGENCY_NUMBERS] ?: DialerSettings.DEFAULT_EMERGENCY_NUMBERS
      prefs[KEY_EMERGENCY_NUMBERS] = current - number
    }
  }

  suspend fun setHideCallerIdAlways(enabled: Boolean) {
    dataStore.edit { it[KEY_HIDE_CALLER_ID] = enabled }
  }

  suspend fun setDtmfToneEnabled(enabled: Boolean) {
    dataStore.edit { it[KEY_DTMF_TONE] = enabled }
  }

  suspend fun setVideoEnabled(enabled: Boolean) {
    dataStore.edit { it[KEY_VIDEO_ENABLED] = enabled }
  }

  suspend fun setAutoRecordAllCalls(enabled: Boolean) {
    dataStore.edit { it[KEY_AUTO_RECORD] = enabled }
  }

  suspend fun setLastDialedNumber(number: String) {
    val clean = number.trim()
    if (clean.isNotEmpty()) {
      dataStore.edit { it[KEY_LAST_DIALED] = clean }
    }
  }

  suspend fun addCustomTag(tag: String) {
    val clean = tag.trim()
    if (clean.isEmpty()) return
    dataStore.edit { prefs ->
      val current = prefs[KEY_CUSTOM_TAGS] ?: DialerSettings.DEFAULT_TAGS
      prefs[KEY_CUSTOM_TAGS] = current + clean
    }
  }

  suspend fun setManualBalance(amount: Double, currency: String, ratePerMinute: Double) {
    dataStore.edit { prefs ->
      prefs[KEY_BALANCE_AMOUNT] = amount.coerceAtLeast(0.0)
      prefs[KEY_BALANCE_CURRENCY] = BalanceParser.normalizeCurrency(currency)
      prefs[KEY_CALL_RATE_PER_MIN] = ratePerMinute.coerceAtLeast(0.0)
      prefs[KEY_BALANCE_SOURCE] = "MANUAL"
      prefs[KEY_BALANCE_UPDATED_AT] = System.currentTimeMillis()
    }
  }

  suspend fun setLiveBalance(amount: Double, currency: String, source: String) {
    dataStore.edit { prefs ->
      prefs[KEY_BALANCE_AMOUNT] = amount
      prefs[KEY_BALANCE_CURRENCY] = BalanceParser.normalizeCurrency(currency)
      prefs[KEY_BALANCE_SOURCE] = source
      prefs[KEY_BALANCE_UPDATED_AT] = System.currentTimeMillis()
    }
  }

  suspend fun deductCallCost(durationSeconds: Long) {
    if (durationSeconds <= 0L) return
    dataStore.edit { prefs ->
      val source = prefs[KEY_BALANCE_SOURCE].orEmpty()
      val current = prefs[KEY_BALANCE_AMOUNT] ?: return@edit
      val ratePerMin = prefs[KEY_CALL_RATE_PER_MIN] ?: 0.0
      if (source == "MANUAL" && ratePerMin > 0.0) {
        val cost = (durationSeconds.toDouble() / 60.0) * ratePerMin
        prefs[KEY_BALANCE_AMOUNT] = (current - cost).coerceAtLeast(0.0)
        prefs[KEY_BALANCE_UPDATED_AT] = System.currentTimeMillis()
      }
    }
  }

  suspend fun clearBalance() {
    dataStore.edit { prefs ->
      prefs.remove(KEY_BALANCE_AMOUNT)
      prefs.remove(KEY_BALANCE_SOURCE)
      prefs.remove(KEY_BALANCE_UPDATED_AT)
      prefs[KEY_CALL_RATE_PER_MIN] = 0.0
    }
  }

  companion object {
    private val KEY_VOICEMAIL_NUMBER = stringPreferencesKey("voicemail_number")
    private val KEY_EMERGENCY_NUMBERS = stringSetPreferencesKey("emergency_numbers")
    private val KEY_HIDE_CALLER_ID = booleanPreferencesKey("hide_caller_id_always")
    private val KEY_DTMF_TONE = booleanPreferencesKey("dtmf_tone_enabled")
    private val KEY_VIDEO_ENABLED = booleanPreferencesKey("video_enabled")
    private val KEY_AUTO_RECORD = booleanPreferencesKey("auto_record_all_calls")
    private val KEY_LAST_DIALED = stringPreferencesKey("last_dialed_number")
    private val KEY_CUSTOM_TAGS = stringSetPreferencesKey("custom_tags")
    private val KEY_BALANCE_AMOUNT = doublePreferencesKey("balance_amount")
    private val KEY_BALANCE_CURRENCY = stringPreferencesKey("balance_currency")
    private val KEY_CALL_RATE_PER_MIN = doublePreferencesKey("call_rate_per_minute")
    private val KEY_BALANCE_SOURCE = stringPreferencesKey("balance_source")
    private val KEY_BALANCE_UPDATED_AT = longPreferencesKey("balance_updated_at")
  }
}

