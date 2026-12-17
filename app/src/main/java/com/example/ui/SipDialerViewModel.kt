package com.example.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AllowedContact
import com.example.data.AllowedContacts
import com.example.data.BalanceRepository
import com.example.data.CredentialStore
import com.example.data.DialerSettings
import com.example.data.SettingsStore
import com.example.data.SipCredentials
import com.example.data.SipRepository
import com.example.data.db.AppDatabase
import com.example.data.db.CallHistoryEntity
import com.example.data.db.RecordingEntity
import com.example.sip.ActiveCallItem
import com.example.sip.CallQualityMetrics
import com.example.sip.SipCallState
import com.example.sip.SipManager
import com.example.sip.SipRegistrationState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ActiveScreen {
  MAIN_TABS,
  RECORDINGS,
  IN_CALL,
}

enum class MainTab {
  HOME,
  HISTORY,
  SETTINGS,
}

data class LoginFormState(
  val domain: String = "",
  val port: String = CredentialStore.DEFAULT_SIP_PORT.toString(),
  val username: String = "",
  val password: String = "",
)

data class DeviceTelemetry(
  val batteryPercent: Int = 100,
  val networkType: String = "Wi-Fi",
)

class SipDialerViewModel(application: Application) : AndroidViewModel(application) {

  private val credentialStore = CredentialStore(application)
  private val settingsStore = SettingsStore(application)
  private val repository = SipRepository(AppDatabase.getInstance(application))
  private val balanceRepository = BalanceRepository()

  val approvedContacts: List<AllowedContact> = AllowedContacts.all

  val hasLiveBalanceApi: Boolean
    get() = resolveConfiguredBalanceUrl() != null

  private val _loginForm = MutableStateFlow(LoginFormState())
  val loginForm: StateFlow<LoginFormState> = _loginForm.asStateFlow()

  private val _hideCallerIdThisCall = MutableStateFlow(false)
  val hideCallerIdThisCall: StateFlow<Boolean> = _hideCallerIdThisCall.asStateFlow()

  private val _callDurationSeconds = MutableStateFlow(0L)
  val callDurationSeconds: StateFlow<Long> = _callDurationSeconds.asStateFlow()

  private val _recordingDurationSeconds = MutableStateFlow(0L)
  val recordingDurationSeconds: StateFlow<Long> = _recordingDurationSeconds.asStateFlow()

  private val _selectedTab = MutableStateFlow(MainTab.HOME)
  val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

  private val _showRecordings = MutableStateFlow(false)

  private val _activeCallNotes = MutableStateFlow("")
  val activeCallNotes: StateFlow<String> = _activeCallNotes.asStateFlow()

  private val _activeCallTags = MutableStateFlow<Set<String>>(emptySet())
  val activeCallTags: StateFlow<Set<String>> = _activeCallTags.asStateFlow()

  private val _deviceTelemetry = MutableStateFlow(readDeviceTelemetry())
  val deviceTelemetry: StateFlow<DeviceTelemetry> = _deviceTelemetry.asStateFlow()

  private val _isRefreshingBalance = MutableStateFlow(false)
  val isRefreshingBalance: StateFlow<Boolean> = _isRefreshingBalance.asStateFlow()

  private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
  val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

  val settings: StateFlow<DialerSettings> =
    settingsStore.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = DialerSettings(),
    )

  val callHistory: StateFlow<List<CallHistoryEntity>> =
    repository.callHistory.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val recordings: StateFlow<List<RecordingEntity>> =
    repository.recordings.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val registrationState: StateFlow<SipRegistrationState> = SipManager.registrationState
  val callState: StateFlow<SipCallState> = SipManager.callState
  val activeCalls: StateFlow<List<ActiveCallItem>> = SipManager.activeCalls
  val isInConference: StateFlow<Boolean> = SipManager.isInConference
  val isMuted: StateFlow<Boolean> = SipManager.isMuted
  val isSpeakerOn: StateFlow<Boolean> = SipManager.isSpeakerOn
  val isPaused: StateFlow<Boolean> = SipManager.isPaused
  val isRecording: StateFlow<Boolean> = SipManager.isRecording
  val isVideoActive: StateFlow<Boolean> = SipManager.isVideoActive
  val isCameraEnabled: StateFlow<Boolean> = SipManager.isCameraEnabled
  val callQuality: StateFlow<CallQualityMetrics> = SipManager.callQuality

  val activeScreen: StateFlow<ActiveScreen> =
    combine(callState, _showRecordings) { call, showRecs ->
        when (call) {
          is SipCallState.Outgoing,
          is SipCallState.Connected -> ActiveScreen.IN_CALL
          SipCallState.Idle -> {
            if (showRecs) {
              ActiveScreen.RECORDINGS
            } else {
              ActiveScreen.MAIN_TABS
            }
          }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ActiveScreen.MAIN_TABS,
      )

  init {
    SipManager.init(application)

    viewModelScope.launch {
      settings.collect { s ->
        SipManager.syncSettings(autoRecord = s.autoRecordAllCalls, videoEnabled = s.videoEnabled)
      }
    }

    viewModelScope.launch {
      SipManager.errorMessages.collect { message ->
        _snackbarMessages.tryEmit(message)
      }
    }

    viewModelScope.launch {
      SipManager.balanceUpdates.collect { update ->
        settingsStore.setLiveBalance(
          amount = update.amount,
          currency = update.currency,
          source = update.source,
        )
      }
    }

    viewModelScope.launch {
      SipManager.completedCalls.collect { event ->
        try {
          val approved = AllowedContacts.findByNumber(event.remoteNumber)
          val resolvedName = approved?.name.orEmpty()
          val savedNumber = approved?.phoneNumber ?: event.remoteNumber
          val notesToSave = _activeCallNotes.value.trim()
          val tagsToSave = _activeCallTags.value.joinToString(",")
          repository.insertCallHistory(
            CallHistoryEntity(
              remoteNumber = savedNumber,
              remoteName = resolvedName,
              direction = event.direction,
              durationSeconds = event.durationSeconds,
              notes = notesToSave,
              tags = tagsToSave,
              recordingFilePath = event.recordingFilePath,
            )
          )
          _activeCallNotes.value = ""
          _activeCallTags.value = emptySet()

          if (hasLiveBalanceApi) {
            refreshBalance(silent = true)
          } else if (event.durationSeconds > 0L) {
            settingsStore.deductCallCost(event.durationSeconds)
          }
        } catch (e: Exception) {
          _snackbarMessages.tryEmit("Failed to save call log: ${e.localizedMessage}")
        }
      }
    }

    // Call duration + recording timer + device telemetry ticker
    viewModelScope.launch {
      callState.collect { state ->
        if (state is SipCallState.Connected || state is SipCallState.Outgoing) {
          while (true) {
            _deviceTelemetry.value = readDeviceTelemetry()
            if (state is SipCallState.Connected) {
              _callDurationSeconds.value =
                ((SystemClock.elapsedRealtime() - state.connectedAtElapsedMs) / 1_000L)
                  .coerceAtLeast(0L)
            }
            val recStart = SipManager.recordingStartElapsedMs.value
            _recordingDurationSeconds.value =
              if (SipManager.isRecording.value && recStart > 0L) {
                ((SystemClock.elapsedRealtime() - recStart) / 1_000L).coerceAtLeast(0L)
              } else {
                0L
              }
            delay(500L)
          }
        } else {
          _callDurationSeconds.value = 0L
          _recordingDurationSeconds.value = 0L
        }
      }
    }

    autoLoginIfSaved()
    if (hasLiveBalanceApi) {
      refreshBalance(silent = true)
    }
  }

  private fun autoLoginIfSaved() {
    try {
      val credentials = credentialStore.getCredentials() ?: loadBuildConfigCredentials() ?: return
      _loginForm.value =
        LoginFormState(
          domain = credentials.domain,
          port = credentials.port.toString(),
          username = credentials.username,
          password = credentials.password,
        )
      SipManager.login(
        context = getApplication(),
        domain = credentials.domain,
        port = credentials.port,
        username = credentials.username,
        password = credentials.password,
      )
    } catch (e: Exception) {
      _snackbarMessages.tryEmit("Auto-login failed: ${e.localizedMessage ?: "Unknown error"}")
    }
  }

  private fun loadBuildConfigCredentials(): SipCredentials? {
    val domain = BuildConfig.SIP_DOMAIN.trim()
    val username = BuildConfig.SIP_USERNAME.trim()
    val password = BuildConfig.SIP_PASSWORD.trim()
    if (
      domain.isEmpty() ||
        username.isEmpty() ||
        password.isEmpty() ||
        domain == PLACEHOLDER_SIP_DOMAIN ||
        username == PLACEHOLDER_SIP_USERNAME ||
        password == PLACEHOLDER_SIP_PASSWORD
    ) {
      return null
    }
    return SipCredentials(
      domain = domain,
      port = CredentialStore.DEFAULT_SIP_PORT,
      username = username,
      password = password,
    )
  }

  fun selectTab(tab: MainTab) {
    _showRecordings.value = false
    _selectedTab.value = tab
  }

  fun openRecordings() {
    _showRecordings.value = true
  }

  fun closeRecordings() {
    _showRecordings.value = false
  }

  fun toggleHideCallerIdThisCall() {
    _hideCallerIdThisCall.update { !it }
  }

  fun reconnectSip() {
    val current = registrationState.value
    if (current is SipRegistrationState.Registered || current is SipRegistrationState.Connecting) {
      return
    }
    val form = _loginForm.value
    if (form.domain.isNotBlank() && form.username.isNotBlank() && form.password.isNotBlank()) {
      val port = form.port.toIntOrNull() ?: CredentialStore.DEFAULT_SIP_PORT
      SipManager.login(
        context = getApplication(),
        domain = form.domain.trim(),
        port = port,
        username = form.username.trim(),
        password = form.password,
      )
    } else {
      SipManager.refreshRegistration()
    }
  }

  fun callContact(contact: AllowedContact, isVideo: Boolean = false) {
    dialSpecificNumber(contact.phoneNumber, isVideo = isVideo)
  }

  fun dialSpecificNumber(targetNumber: String, isVideo: Boolean = false) {
    val approved = AllowedContacts.findByNumber(targetNumber)
    if (approved == null) {
      _snackbarMessages.tryEmit("Calls are restricted to approved contacts only.")
      return
    }

    val regState = registrationState.value
    if (regState !is SipRegistrationState.Registered) {
      if (regState is SipRegistrationState.Failed || regState is SipRegistrationState.Idle) {
        reconnectSip()
        _snackbarMessages.tryEmit("Reconnecting to SIP server... Please try again in a moment.")
      } else {
        _snackbarMessages.tryEmit("Connecting to SIP server... Please wait.")
      }
      return
    }

    viewModelScope.launch { settingsStore.setLastDialedNumber(approved.phoneNumber) }

    val hideId = settings.value.hideCallerIdAlways || _hideCallerIdThisCall.value
    SipManager.call(approved.phoneNumber, hideCallerId = hideId, videoCall = isVideo)
  }

  fun hangUpCall() = SipManager.hangUp()
  fun toggleMute() = SipManager.toggleMute()
  fun toggleSpeaker() = SipManager.toggleSpeaker()
  fun toggleHold() = SipManager.toggleHold()
  fun swapCalls() = SipManager.swapCalls()
  fun mergeCallsToConference() = SipManager.mergeCallsToConference()
  fun toggleRecording() = SipManager.toggleRecording()
  fun toggleVideoInCall() = SipManager.toggleVideoInCall()
  fun toggleCamera() = SipManager.toggleCamera()
  fun switchCamera() = SipManager.switchCamera()

  fun updateActiveCallNotes(notes: String) {
    _activeCallNotes.value = notes
  }

  fun toggleActiveCallTag(tag: String) {
    _activeCallTags.update { current -> if (tag in current) current - tag else current + tag }
  }

  fun addCustomTag(tag: String) {
    val clean = tag.trim()
    if (clean.isEmpty()) return
    viewModelScope.launch { settingsStore.addCustomTag(clean) }
    _activeCallTags.update { it + clean }
  }

  fun updateHistoryNotesAndTags(entryId: Long, notes: String, tags: Set<String>) {
    viewModelScope.launch {
      try {
        repository.updateCallNotesAndTags(entryId, notes.trim(), tags.joinToString(","))
        _snackbarMessages.tryEmit("Call note saved")
      } catch (e: Exception) {
        _snackbarMessages.tryEmit("Failed to save note: ${e.localizedMessage}")
      }
    }
  }

  fun deleteCallHistoryGroup(ids: List<Long>) {
    viewModelScope.launch {
      try {
        repository.deleteCallHistoryIds(ids)
        _snackbarMessages.tryEmit("Removed call history for contact")
      } catch (e: Exception) {
        _snackbarMessages.tryEmit("Failed to delete history: ${e.localizedMessage}")
      }
    }
  }

  fun deleteRecording(recording: RecordingEntity) {
    viewModelScope.launch {
      try {
        repository.deleteRecording(recording)
        _snackbarMessages.tryEmit("Recording deleted")
      } catch (e: Exception) {
        _snackbarMessages.tryEmit("Could not delete recording: ${e.localizedMessage}")
      }
    }
  }

  fun deleteAllRecordings() {
    viewModelScope.launch {
      try {
        repository.deleteAllRecordings(recordings.value)
        _snackbarMessages.tryEmit("All recordings deleted")
      } catch (e: Exception) {
        _snackbarMessages.tryEmit("Failed to delete recordings: ${e.localizedMessage}")
      }
    }
  }

  // Settings updaters
  fun setHideCallerIdAlways(enabled: Boolean) =
    viewModelScope.launch { settingsStore.setHideCallerIdAlways(enabled) }

  fun setVideoEnabled(enabled: Boolean) =
    viewModelScope.launch { settingsStore.setVideoEnabled(enabled) }

  fun setAutoRecordAllCalls(enabled: Boolean) =
    viewModelScope.launch { settingsStore.setAutoRecordAllCalls(enabled) }

  fun refreshBalance(silent: Boolean = false) {
    val balanceUrl = resolveConfiguredBalanceUrl()
    if (balanceUrl == null) {
      if (!silent) {
        _snackbarMessages.tryEmit("Tap Balance to update your amount or set SIP_BALANCE_URL in Secrets.")
      }
      return
    }
    if (_isRefreshingBalance.value) return
    val form = _loginForm.value
    val fallbackCurrency = settings.value.balanceCurrency
    viewModelScope.launch {
      _isRefreshingBalance.value = true
      try {
        val result =
          balanceRepository.fetchFromApi(
            urlTemplate = balanceUrl,
            username = form.username,
            password = form.password,
            domain = form.domain,
            fallbackCurrency = fallbackCurrency,
          )
        result
          .onSuccess { parsed ->
            settingsStore.setLiveBalance(
              amount = parsed.amount,
              currency = parsed.currency,
              source = "API",
            )
            if (!silent) {
              _snackbarMessages.tryEmit("Balance updated")
            }
          }
          .onFailure { err ->
            if (!silent) {
              _snackbarMessages.tryEmit(
                "Balance refresh failed: ${err.localizedMessage ?: "Check connection"}"
              )
            }
          }
      } finally {
        _isRefreshingBalance.value = false
      }
    }
  }

  fun saveManualBalance(amount: Double, currency: String, ratePerMinute: Double) {
    viewModelScope.launch {
      settingsStore.setManualBalance(
        amount = amount,
        currency = currency,
        ratePerMinute = ratePerMinute,
      )
      _snackbarMessages.tryEmit("Account balance updated")
    }
  }

  fun clearBalance() {
    viewModelScope.launch {
      settingsStore.clearBalance()
      _snackbarMessages.tryEmit("Balance cleared")
    }
  }

  private fun resolveConfiguredBalanceUrl(): String? {
    val raw = BuildConfig.SIP_BALANCE_URL.trim()
    if (raw.isEmpty() || raw == PLACEHOLDER_SIP_BALANCE_URL) return null
    return raw
  }

  fun showMessage(message: String) {
    _snackbarMessages.tryEmit(message)
  }

  private fun readDeviceTelemetry(): DeviceTelemetry {
    val ctx = getApplication<Application>()
    val batteryPercent =
      try {
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 100
      } catch (_: Exception) {
        100
      }

    val netType =
      try {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val network = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(network)
        when {
          caps == null -> "Offline"
          caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
          caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile"
          caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
          else -> "Online"
        }
      } catch (_: Exception) {
        "Online"
      }

    return DeviceTelemetry(batteryPercent = batteryPercent, networkType = netType)
  }

  companion object {
    private const val PLACEHOLDER_SIP_DOMAIN = "YOUR_SIP_DOMAIN"
    private const val PLACEHOLDER_SIP_USERNAME = "YOUR_SIP_USERNAME"
    private const val PLACEHOLDER_SIP_PASSWORD = "YOUR_SIP_PASSWORD"
    private const val PLACEHOLDER_SIP_BALANCE_URL = "YOUR_SIP_BALANCE_URL"
  }
}
