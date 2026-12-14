package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

data class SipCredentials(
  val domain: String,
  val port: Int,
  val username: String,
  val password: String,
)

class CredentialStore(context: Context) {

  private val appContext = context.applicationContext

  private val prefs: SharedPreferences? by lazy {
    try {
      val masterKey =
        MasterKey.Builder(appContext)
          .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
          .build()
      @Suppress("DEPRECATION")
      EncryptedSharedPreferences.create(
        appContext,
        PREFS_FILE_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
      )
    } catch (_: Exception) {
      null
    }
  }

  fun saveCredentials(credentials: SipCredentials): Boolean {
    return try {
      val editor = prefs?.edit() ?: return false
      editor
        .putString(KEY_DOMAIN, credentials.domain.trim())
        .putInt(KEY_PORT, credentials.port)
        .putString(KEY_USERNAME, credentials.username.trim())
        .putString(KEY_PASSWORD, credentials.password)
        .apply()
      true
    } catch (_: Exception) {
      false
    }
  }

  fun getCredentials(): SipCredentials? {
    return try {
      val sharedPrefs = prefs ?: return null
      val domain = sharedPrefs.getString(KEY_DOMAIN, null)?.trim().orEmpty()
      val username = sharedPrefs.getString(KEY_USERNAME, null)?.trim().orEmpty()
      val password = sharedPrefs.getString(KEY_PASSWORD, null).orEmpty()
      val port = sharedPrefs.getInt(KEY_PORT, DEFAULT_SIP_PORT)
      if (domain.isNotEmpty() && username.isNotEmpty() && password.isNotEmpty()) {
        SipCredentials(
          domain = domain,
          port = port,
          username = username,
          password = password,
        )
      } else {
        null
      }
    } catch (_: Exception) {
      null
    }
  }

  fun clearCredentials() {
    try {
      prefs?.edit()?.clear()?.apply()
    } catch (_: Exception) {
      // Ignore cleanup errors
    }
  }

  companion object {
    private const val PREFS_FILE_NAME = "sip_dialer_secure_prefs"
    private const val KEY_DOMAIN = "sip_domain"
    private const val KEY_PORT = "sip_port"
    private const val KEY_USERNAME = "sip_username"
    private const val KEY_PASSWORD = "sip_password"
    const val DEFAULT_SIP_PORT = 5060
  }
}
