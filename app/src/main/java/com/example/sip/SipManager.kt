package com.example.sip

import android.content.ContentValues
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.view.TextureView
import com.example.data.AllowedContact
import com.example.data.AllowedContacts
import com.example.data.BalanceParser
import com.example.data.DeviceContactsLoader
import com.example.data.DialFormatStyle
import com.example.data.db.AppDatabase
import com.example.data.db.RecordingEntity
import com.example.service.CallService
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.linphone.core.Account
import org.linphone.core.Call
import org.linphone.core.CallStats
import org.linphone.core.ChatMessage
import org.linphone.core.ChatRoom
import org.linphone.core.Content
import org.linphone.core.Core
import org.linphone.core.CoreListenerStub
import org.linphone.core.Event
import org.linphone.core.Factory
import org.linphone.core.MediaEncryption
import org.linphone.core.Privacy
import org.linphone.core.Reason
import org.linphone.core.RegistrationState
import org.linphone.core.StreamType
import org.linphone.core.TransportType
import org.linphone.mediastream.video.capture.CaptureTextureView

sealed interface SipRegistrationState {
  data object Idle : SipRegistrationState
  data object Connecting : SipRegistrationState
  data class Registered(val username: String, val domain: String) : SipRegistrationState
  data class Failed(val reason: String) : SipRegistrationState
}

sealed interface SipCallState {
  data object Idle : SipCallState
  data class Outgoing(val remoteParty: String, val statusLabel: String) : SipCallState
  data class Connected(val remoteParty: String, val connectedAtElapsedMs: Long) : SipCallState
}

data class ActiveCallItem(
  val callId: String,
  val remoteParty: String,
  val statusLabel: String,
  val isPaused: Boolean,
  val isVideoEnabled: Boolean,
)

data class CallQualityMetrics(
  val rating: Float = 5.0f,
  val levelLabel: String = "Good",
  val jitterMs: Float = 0f,
  val packetLossPercent: Float = 0f,
  val latencyMs: Float = 0f,
  val codecName: String = "Opus",
  val bitrateKbps: Float = 0f,
)

data class RecordingCompletedEvent(
  val phoneNumber: String,
  val filePath: String,
  val durationSeconds: Long,
  val fileSizeBytes: Long,
)

data class CallCompletedEvent(
  val remoteNumber: String,
  val direction: String,
  val durationSeconds: Long,
  val recordingFilePath: String?,
)

data class SipBalanceUpdate(
  val amount: Double,
  val currency: String,
  val source: String = "SIP",
)

object SipManager {

  private const val STUN_SERVER = "stun.l.google.com:19302"
  private const val REGISTER_EXPIRES_SECONDS = 600
  private const val MIN_FREE_SPACE_BYTES = 5L * 1024L * 1024L

  private data class RecordingSession(
    val filePath: String,
    val remoteParty: String,
    var startedAtElapsedMs: Long,
    var actuallyStarted: Boolean,
  )

  private data class PendingDialRetry(
    val contact: AllowedContact,
    val attemptedStyle: DialFormatStyle,
    val remainingCandidates: List<Pair<DialFormatStyle, String>>,
    val hideCallerId: Boolean,
    val videoCall: Boolean,
  )

  private data class PendingOutgoingRequest(
    val contact: AllowedContact,
    val hideCallerId: Boolean,
    val videoCall: Boolean,
  )

  private val mainHandler = Handler(Looper.getMainLooper())
  private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private var appContext: Context? = null
  private var core: Core? = null
  private var currentDomain: String = ""
  private var currentUsername: String = ""
  private var preferredDialStyle: DialFormatStyle = DialFormatStyle.LOCAL_11
  private var userInitiatedHangUp: Boolean = false
  private var requiresRegisterForOutgoing: Boolean = false
  private var temporarilyRegisteredForCall: Boolean = false
  private var pendingOutgoingAfterRegister: PendingOutgoingRequest? = null

  private var toneGenerator: ToneGenerator? = null

  private var autoRecordAllCalls: Boolean = false
  private var videoPreferenceEnabled: Boolean = false
  private var requestedVideoForCurrentCall: Boolean = false

  private val recordingSessionsByPtr = mutableMapOf<Long, RecordingSession>()
  private val pendingRecordPtrs = mutableSetOf<Long>()
  private val finalizedRecordingPaths = mutableSetOf<String>()
  private val callDirectionByPtr = mutableMapOf<Long, String>()
  private val callConnectedStartByPtr = mutableMapOf<Long, Long>()
  private val pendingRetriesByPtr = mutableMapOf<Long, PendingDialRetry>()
  private val retriedCallPtrs = mutableSetOf<Long>()
  private val blockedIncomingCallPtrs = mutableSetOf<Long>()

  private val _registrationState = MutableStateFlow<SipRegistrationState>(SipRegistrationState.Idle)
  val registrationState: StateFlow<SipRegistrationState> = _registrationState.asStateFlow()

  private val _callState = MutableStateFlow<SipCallState>(SipCallState.Idle)
  val callState: StateFlow<SipCallState> = _callState.asStateFlow()

  private val _activeCalls = MutableStateFlow<List<ActiveCallItem>>(emptyList())
  val activeCalls: StateFlow<List<ActiveCallItem>> = _activeCalls.asStateFlow()

  private val _isInConference = MutableStateFlow(false)
  val isInConference: StateFlow<Boolean> = _isInConference.asStateFlow()

  private val _isMuted = MutableStateFlow(false)
  val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

  private val _isSpeakerOn = MutableStateFlow(false)
  val isSpeakerOn: StateFlow<Boolean> = _isSpeakerOn.asStateFlow()

  private val _isPaused = MutableStateFlow(false)
  val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

  private val _isRecording = MutableStateFlow(false)
  val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

  private val _recordingStartElapsedMs = MutableStateFlow(0L)
  val recordingStartElapsedMs: StateFlow<Long> = _recordingStartElapsedMs.asStateFlow()

  private val _isVideoActive = MutableStateFlow(false)
  val isVideoActive: StateFlow<Boolean> = _isVideoActive.asStateFlow()

  private val _isCameraEnabled = MutableStateFlow(true)
  val isCameraEnabled: StateFlow<Boolean> = _isCameraEnabled.asStateFlow()

  private val _callQuality = MutableStateFlow(CallQualityMetrics())
  val callQuality: StateFlow<CallQualityMetrics> = _callQuality.asStateFlow()

  private val _mwiUnreadCount = MutableStateFlow(0)
  val mwiUnreadCount: StateFlow<Int> = _mwiUnreadCount.asStateFlow()

  private val _errorMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
  val errorMessages: SharedFlow<String> = _errorMessages.asSharedFlow()

  private val _completedRecordings = MutableSharedFlow<RecordingCompletedEvent>(extraBufferCapacity = 8)
  val completedRecordings: SharedFlow<RecordingCompletedEvent> = _completedRecordings.asSharedFlow()

  private val _completedCalls = MutableSharedFlow<CallCompletedEvent>(extraBufferCapacity = 8)
  val completedCalls: SharedFlow<CallCompletedEvent> = _completedCalls.asSharedFlow()

  private val _balanceUpdates = MutableSharedFlow<SipBalanceUpdate>(extraBufferCapacity = 8)
  val balanceUpdates: SharedFlow<SipBalanceUpdate> = _balanceUpdates.asSharedFlow()

  private val coreListener =
    object : CoreListenerStub() {
      override fun onAccountRegistrationStateChanged(
        core: Core,
        account: Account,
        state: RegistrationState,
        message: String,
      ) {
        val user = account.params.identityAddress?.username ?: currentUsername
        val domain = account.params.identityAddress?.domain ?: currentDomain
        when (state) {
          RegistrationState.Progress -> {
            if (!temporarilyRegisteredForCall) {
              _registrationState.value = SipRegistrationState.Connecting
            }
          }
          RegistrationState.Ok -> {
            _registrationState.value = SipRegistrationState.Registered(user, domain)
            inspectSipBalanceText(message)
            val queued = pendingOutgoingAfterRegister
            if (queued != null) {
              pendingOutgoingAfterRegister = null
              if (userInitiatedHangUp) {
                unregisterForIdle(core)
              } else {
                startCandidateDial(
                  linphoneCore = core,
                  approvedContact = queued.contact,
                  hideCallerId = queued.hideCallerId,
                  videoCall = queued.videoCall,
                )
              }
            } else if (!temporarilyRegisteredForCall) {
              // Ensure we never stay registered when idle so incoming calls hear switched off
              unregisterForIdle(core)
            }
          }
          RegistrationState.Failed -> {
            val detail = message.ifBlank { "Registration failed" }
            if (pendingOutgoingAfterRegister != null || temporarilyRegisteredForCall) {
              pendingOutgoingAfterRegister = null
              unregisterForIdle(core)
              if (core.callsNb == 0) {
                resetAudioAfterCall()
                _callState.value = SipCallState.Idle
                appContext?.let { CallService.stop(it) }
              }
            }
            _registrationState.value = SipRegistrationState.Failed(detail)
            emitError("SIP Registration failed: $detail")
          }
          RegistrationState.Cleared,
          RegistrationState.None -> {
            if (currentDomain.isNotBlank() && currentUsername.isNotBlank() && !temporarilyRegisteredForCall) {
              // Outgoing-only unregistered mode: ready to place calls while unreachable for incoming
              _registrationState.value = SipRegistrationState.Registered(currentUsername, currentDomain)
            } else if (currentDomain.isBlank()) {
              _registrationState.value = SipRegistrationState.Idle
            }
          }
          RegistrationState.Refreshing -> {
            // Keep current state
          }
        }
      }

      override fun onNotifyReceived(
        core: Core,
        linphoneEvent: Event,
        eventName: String,
        content: Content?,
      ) {
        val body = content?.utf8Text.orEmpty()
        if (eventName.equals("message-summary", ignoreCase = true)) {
          val waitingYes =
            Regex("Messages-Waiting\\s*:\\s*yes", RegexOption.IGNORE_CASE).containsMatchIn(body)
          val countMatch =
            Regex("Voice-Message\\s*:\\s*(\\d+)", RegexOption.IGNORE_CASE).find(body)
          val unread = countMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: if (waitingYes) 1 else 0
          _mwiUnreadCount.value = if (waitingYes) unread.coerceAtLeast(1) else 0
        }
        if (
          eventName.contains("balance", ignoreCase = true) ||
            eventName.contains("credit", ignoreCase = true) ||
            eventName.contains("account", ignoreCase = true)
        ) {
          BalanceParser.parseFromText(body)?.let { parsed ->
            _balanceUpdates.tryEmit(SipBalanceUpdate(parsed.amount, parsed.currency, "SIP"))
          }
        } else {
          inspectSipBalanceText(body)
        }
      }

      override fun onMessageReceived(core: Core, chatRoom: ChatRoom, message: ChatMessage) {
        val text = runCatching { message.utf8Text }.getOrNull().orEmpty()
        inspectSipBalanceText(text)
      }

      override fun onCallStatsUpdated(core: Core, call: Call, stats: CallStats) {
        if (stats.type == StreamType.Audio) {
          val codec =
            call.currentParams.usedAudioPayloadType?.mimeType?.uppercase(Locale.US) ?: "OPUS"
          val rating = call.currentQuality
          val loss = stats.receiverLossRate.coerceAtLeast(0f)
          val jitter = stats.jitterBufferSizeMs.coerceAtLeast(0f)
          val latency = (stats.roundTripDelay * 1000f).coerceAtLeast(0f)
          val bitrate = (stats.downloadBandwidth + stats.uploadBandwidth).coerceAtLeast(0f)

          val level =
            when {
              rating >= 3.5f -> "Good"
              rating >= 2.0f -> "Fair"
              rating >= 0f -> "Poor"
              loss < 2f && latency < 150f -> "Good"
              loss < 5f -> "Fair"
              else -> "Poor"
            }

          _callQuality.value =
            CallQualityMetrics(
              rating = if (rating >= 0f) rating else 4.5f,
              levelLabel = level,
              jitterMs = jitter,
              packetLossPercent = loss,
              latencyMs = latency,
              codecName = codec,
              bitrateKbps = bitrate,
            )
        }
      }

      override fun onCallStateChanged(
        core: Core,
        call: Call,
        state: Call.State,
        message: String,
      ) {
        val callPtr = call.nativePointer
        val remoteParty = extractRemoteParty(call)
        val ctx = appContext

        when (state) {
          Call.State.IncomingReceived,
          Call.State.IncomingEarlyMedia -> {
            // Incoming calls are completely disabled: reply 480 Temporarily Unavailable ("switched off")
            blockedIncomingCallPtrs.add(callPtr)
            runCatching { call.decline(Reason.TemporarilyUnavailable) }
            syncActiveCallsSnapshot(core)
            return
          }
          Call.State.OutgoingInit,
          Call.State.OutgoingProgress -> {
            callDirectionByPtr[callPtr] = "OUTGOING"
            _isMuted.value = false
            configureAudioForCall(speaker = false)
            _callState.value = SipCallState.Outgoing(remoteParty, "Calling...")
            ctx?.let { CallService.startOrUpdate(it, remoteParty, "Calling...") }
          }
          Call.State.OutgoingRinging,
          Call.State.OutgoingEarlyMedia -> {
            pendingRetriesByPtr.remove(callPtr)?.let { retry ->
              preferredDialStyle = retry.attemptedStyle
            }
            _callState.value = SipCallState.Outgoing(remoteParty, "Ringing...")
            ctx?.let { CallService.startOrUpdate(it, remoteParty, "Ringing...") }
          }
          Call.State.Connected -> {
            pendingRetriesByPtr.remove(callPtr)?.let { retry ->
              preferredDialStyle = retry.attemptedStyle
            }
            inspectCallBalanceHeaders(call)
            configureAudioForCall(speaker = _isSpeakerOn.value)
            val startAt =
              callConnectedStartByPtr.getOrPut(callPtr) { SystemClock.elapsedRealtime() }
            _callState.value = SipCallState.Connected(remoteParty, startAt)
            ctx?.let { CallService.startOrUpdate(it, remoteParty, "Connected") }
          }
          Call.State.StreamsRunning -> {
            val startAt =
              callConnectedStartByPtr.getOrPut(callPtr) { SystemClock.elapsedRealtime() }
            _callState.value = SipCallState.Connected(remoteParty, startAt)
            _isMuted.value = call.microphoneMuted
            _isPaused.value = false

            val remoteVideoRunning = call.currentParams.isVideoEnabled
            _isVideoActive.value = remoteVideoRunning
            if (requestedVideoForCurrentCall && !remoteVideoRunning) {
              requestedVideoForCurrentCall = false
              emitError("Video is not supported by the remote server or party; using audio only.")
            }
            if (remoteVideoRunning) {
              _isCameraEnabled.value = call.isCameraEnabled
            }

            val shouldAutoOrPendingRecord =
              (autoRecordAllCalls || pendingRecordPtrs.remove(callPtr)) && !call.isRecording
            if (shouldAutoOrPendingRecord) {
              startRecordingInternal(call, remoteParty)
            } else {
              _isRecording.value = call.isRecording || (callPtr in pendingRecordPtrs)
              if (call.isRecording) {
                val startedMs =
                  recordingSessionsByPtr[callPtr]?.startedAtElapsedMs?.takeIf { it > 0L }
                    ?: SystemClock.elapsedRealtime()
                _recordingStartElapsedMs.value = startedMs
              }
            }
          }
          Call.State.Paused,
          Call.State.PausedByRemote -> {
            _isPaused.value = core.currentCall == null && core.callsNb > 0
          }
          Call.State.End,
          Call.State.Released,
          Call.State.Error -> {
            // Silently ignore termination events for blocked incoming calls
            if (callPtr in blockedIncomingCallPtrs) {
              if (state == Call.State.Released) {
                blockedIncomingCallPtrs.remove(callPtr)
              }
              callConnectedStartByPtr.remove(callPtr)
              callDirectionByPtr.remove(callPtr)
              syncActiveCallsSnapshot(core)
              return
            }

            // Suppress duplicate Released cleanup for an already-retried call leg
            if (callPtr in retriedCallPtrs) {
              if (state == Call.State.Released) {
                retriedCallPtrs.remove(callPtr)
              }
              pendingRecordPtrs.remove(callPtr)
              recordingSessionsByPtr.remove(callPtr)
              callConnectedStartByPtr.remove(callPtr)
              callDirectionByPtr.remove(callPtr)
              syncActiveCallsSnapshot(core)
              return
            }

            // If an unregistered INVITE was rejected due to registration requirement, temporarily
            // register ONLY for this outgoing call and immediately unregister once it finishes.
            val pendingRetry = pendingRetriesByPtr[callPtr]
            val neverConnected = callConnectedStartByPtr[callPtr] == null
            if (
              pendingRetry != null &&
                neverConnected &&
                !userInitiatedHangUp &&
                !temporarilyRegisteredForCall &&
                isAuthOrRegistrationRejection(call, state)
            ) {
              pendingRetriesByPtr.remove(callPtr)
              retriedCallPtrs.add(callPtr)
              pendingRecordPtrs.remove(callPtr)
              recordingSessionsByPtr.remove(callPtr)?.let { session ->
                runCatching {
                  val f = File(session.filePath)
                  if (f.exists() && !finalizedRecordingPaths.contains(session.filePath)) {
                    f.delete()
                  }
                }
              }
              callDirectionByPtr.remove(callPtr)
              requiresRegisterForOutgoing = true
              _callState.value = SipCallState.Outgoing(pendingRetry.contact.phoneNumber, "Calling...")
              mainHandler.post {
                registerTemporarilyAndCall(
                  linphoneCore = core,
                  approvedContact = pendingRetry.contact,
                  hideCallerId = pendingRetry.hideCallerId,
                  videoCall = pendingRetry.videoCall,
                )
              }
              syncActiveCallsSnapshot(core)
              return
            }

            // Auto-retry next dial format (e.g. 017... -> 88017... -> +88017...) on immediate dialplan rejection
            if (
              pendingRetry != null &&
                neverConnected &&
                !userInitiatedHangUp &&
                pendingRetry.remainingCandidates.isNotEmpty() &&
                isRetryableDialplanRejection(call, state)
            ) {
              pendingRetriesByPtr.remove(callPtr)
              retriedCallPtrs.add(callPtr)
              pendingRecordPtrs.remove(callPtr)
              recordingSessionsByPtr.remove(callPtr)?.let { session ->
                runCatching {
                  val f = File(session.filePath)
                  if (f.exists() && !finalizedRecordingPaths.contains(session.filePath)) {
                    f.delete()
                  }
                }
              }
              callDirectionByPtr.remove(callPtr)
              val nextCandidate = pendingRetry.remainingCandidates.first()
              val remainingAfterNext = pendingRetry.remainingCandidates.drop(1)
              _callState.value = SipCallState.Outgoing(pendingRetry.contact.phoneNumber, "Calling...")
              mainHandler.post {
                placeCallAttempt(
                  linphoneCore = core,
                  approvedContact = pendingRetry.contact,
                  style = nextCandidate.first,
                  dialNumber = nextCandidate.second,
                  remainingCandidates = remainingAfterNext,
                  hideCallerId = pendingRetry.hideCallerId,
                  videoCall = pendingRetry.videoCall,
                )
              }
              syncActiveCallsSnapshot(core)
              return
            }

            pendingRetriesByPtr.remove(callPtr)
            val previousState = _callState.value
            val failureDetail = extractCallFailureDetail(call, state, message, previousState)
            val savedRecordingPath = finalizeRecordingOnCallTermination(call, state, remoteParty)
            pendingRecordPtrs.remove(callPtr)

            if (state == Call.State.End || state == Call.State.Error) {
              inspectCallBalanceHeaders(call)
              val connectedStart = callConnectedStartByPtr.remove(callPtr)
              val durationSec =
                if (connectedStart != null) {
                  ((SystemClock.elapsedRealtime() - connectedStart) / 1_000L).coerceAtLeast(0L)
                } else {
                  call.duration.toLong().coerceAtLeast(0L)
                }
              callDirectionByPtr.remove(callPtr)

              _completedCalls.tryEmit(
                CallCompletedEvent(
                  remoteNumber = remoteParty,
                  direction = "OUTGOING",
                  durationSeconds = durationSec,
                  recordingFilePath = savedRecordingPath,
                )
              )
            } else {
              callConnectedStartByPtr.remove(callPtr)
              callDirectionByPtr.remove(callPtr)
            }

            if (core.callsNb == 0) {
              userInitiatedHangUp = false
              if (temporarilyRegisteredForCall && pendingOutgoingAfterRegister == null) {
                unregisterForIdle(core)
              }
              resetAudioAfterCall()
              _isMuted.value = false
              _isSpeakerOn.value = false
              _isPaused.value = false
              _isRecording.value = false
              _recordingStartElapsedMs.value = 0L
              _isVideoActive.value = false
              _isInConference.value = false
              _callQuality.value = CallQualityMetrics()
              requestedVideoForCurrentCall = false
              _callState.value = SipCallState.Idle
              ctx?.let { CallService.stop(it) }
            } else {
              // Another call remains (e.g. Call Waiting declined or one leg of 2-call dropped)
              val remaining = core.currentCall ?: core.calls.firstOrNull()
              if (remaining != null) {
                val remPtr = remaining.nativePointer
                val remParty = extractRemoteParty(remaining)
                val remStart =
                  callConnectedStartByPtr.getOrPut(remPtr) { SystemClock.elapsedRealtime() }
                if (remaining.state == Call.State.Paused || remaining.state == Call.State.PausedByRemote) {
                  _isPaused.value = true
                }
                if (
                  remaining.state == Call.State.Connected ||
                    remaining.state == Call.State.StreamsRunning ||
                    remaining.state == Call.State.Paused ||
                    remaining.state == Call.State.PausedByRemote
                ) {
                  _callState.value = SipCallState.Connected(remParty, remStart)
                }
              }
            }

            if (failureDetail != null) {
              emitError(failureDetail)
            }
          }
          else -> {
            // Other transitional states handled via syncActiveCallsSnapshot
          }
        }

        syncActiveCallsSnapshot(core)
      }
    }

  fun init(context: Context) {
    runOnMain {
      try {
        ensureCore(context.applicationContext)
      } catch (e: Exception) {
        emitError("Failed to initialize SIP engine: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  fun syncSettings(autoRecord: Boolean, videoEnabled: Boolean) {
    autoRecordAllCalls = autoRecord
    videoPreferenceEnabled = videoEnabled
    runOnMain {
      try {
        core?.let { linphoneCore ->
          linphoneCore.isVideoCaptureEnabled = videoEnabled
          linphoneCore.isVideoDisplayEnabled = videoEnabled
          if (autoRecord) {
            val active = linphoneCore.currentCall ?: linphoneCore.calls.firstOrNull()
            if (active != null && !active.isRecording) {
              if (active.state == Call.State.StreamsRunning || active.state == Call.State.Connected) {
                startRecordingInternal(active, extractRemoteParty(active))
              } else {
                pendingRecordPtrs.add(active.nativePointer)
              }
            }
          }
        }
      } catch (_: Exception) {
        // Ignore on unsupported devices
      }
    }
  }

  fun login(
    context: Context,
    domain: String,
    port: Int,
    username: String,
    password: String,
  ) {
    runOnMain {
      try {
        val rawDomain = domain.trim().removePrefix("sip:").removePrefix("SIP:")
        val parsedHost = rawDomain.substringBefore(':').trim()
        val embeddedPort = rawDomain.substringAfter(':', "").toIntOrNull()
        val effectivePort =
          if (port == 5060 && embeddedPort != null && embeddedPort in 1..65535) {
            embeddedPort
          } else {
            port
          }
        val cleanDomain = parsedHost
        val cleanUser = username.trim()
        if (cleanDomain.isEmpty() || cleanUser.isEmpty() || password.isEmpty()) {
          val msg = "Domain, username, and password are required"
          _registrationState.value = SipRegistrationState.Failed(msg)
          emitError(msg)
          return@runOnMain
        }
        if (effectivePort !in 1..65535) {
          val msg = "Port must be between 1 and 65535"
          _registrationState.value = SipRegistrationState.Failed(msg)
          emitError(msg)
          return@runOnMain
        }

        val linphoneCore = ensureCore(context.applicationContext)
        val factory = Factory.instance()

        currentDomain = cleanDomain
        currentUsername = cleanUser
        requiresRegisterForOutgoing = false
        temporarilyRegisteredForCall = false
        pendingOutgoingAfterRegister = null

        linphoneCore.clearAccounts()
        linphoneCore.clearAllAuthInfo()

        val identityAddress =
          factory.createAddress("sip:$cleanUser@$cleanDomain")
            ?: throw IllegalArgumentException("Invalid SIP identity: $cleanUser@$cleanDomain")
        val serverAddress =
          factory.createAddress("sip:$cleanDomain")
            ?: throw IllegalArgumentException("Invalid SIP server: $cleanDomain")
        serverAddress.port = effectivePort
        serverAddress.transport = TransportType.Udp

        val natPolicy =
          linphoneCore.createNatPolicy().apply {
            isStunEnabled = true
            stunServer = STUN_SERVER
            isIceEnabled = true
          }
        linphoneCore.natPolicy = natPolicy

        // Keep isRegisterEnabled = false when idle so the SIP server never routes incoming calls
        // to this device (callers always hear switched off / unavailable).
        val accountParams =
          linphoneCore.createAccountParams().apply {
            this.identityAddress = identityAddress
            this.serverAddress = serverAddress
            this.transport = TransportType.Udp
            this.isOutboundProxyEnabled = true
            this.isRtpBundleEnabled = false
            this.isRegisterEnabled = false
            this.expires = REGISTER_EXPIRES_SECONDS
            this.natPolicy = natPolicy
          }

        val authInfo =
          factory.createAuthInfo(cleanUser, null, password, null, null, cleanDomain)
        linphoneCore.addAuthInfo(authInfo)

        val account = linphoneCore.createAccount(accountParams)
        linphoneCore.addAccount(account)
        linphoneCore.defaultAccount = account
        _registrationState.value = SipRegistrationState.Registered(cleanUser, cleanDomain)
      } catch (e: Exception) {
        val reason = e.localizedMessage ?: "Unable to connect to SIP server"
        _registrationState.value = SipRegistrationState.Failed(reason)
        emitError("Login error: $reason")
      }
    }
  }

  fun logout() {
    runOnMain {
      try {
        pendingOutgoingAfterRegister = null
        temporarilyRegisteredForCall = false
        requiresRegisterForOutgoing = false
        val linphoneCore = core
        if (linphoneCore != null) {
          linphoneCore.terminateAllCalls()
          linphoneCore.defaultAccount?.let { account ->
            val params = account.params.clone()
            params.isRegisterEnabled = false
            account.params = params
          }
          linphoneCore.clearAccounts()
          linphoneCore.clearAllAuthInfo()
        }
        resetAudioAfterCall()
        appContext?.let { CallService.stop(it) }
        currentDomain = ""
        currentUsername = ""
        _mwiUnreadCount.value = 0
        _isMuted.value = false
        _isSpeakerOn.value = false
        _isPaused.value = false
        _isRecording.value = false
        _isVideoActive.value = false
        _isInConference.value = false
        _activeCalls.value = emptyList()
        _callState.value = SipCallState.Idle
        _registrationState.value = SipRegistrationState.Idle
      } catch (e: Exception) {
        emitError("Logout failed: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  fun refreshRegistration() {
    runOnMain {
      try {
        val linphoneCore = core ?: return@runOnMain
        if (linphoneCore.defaultAccount != null && currentDomain.isNotBlank() && currentUsername.isNotBlank()) {
          // Outgoing-only mode: keep account unregistered for incoming calls and mark ready
          unregisterForIdle(linphoneCore)
          _registrationState.value = SipRegistrationState.Registered(currentUsername, currentDomain)
        }
      } catch (e: Exception) {
        emitError("Reconnect failed: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  private fun unregisterForIdle(linphoneCore: Core) {
    temporarilyRegisteredForCall = false
    linphoneCore.defaultAccount?.let { account ->
      if (account.params.isRegisterEnabled) {
        val updated = account.params.clone()
        updated.isRegisterEnabled = false
        account.params = updated
      }
    }
  }

  private fun registerTemporarilyAndCall(
    linphoneCore: Core,
    approvedContact: AllowedContact,
    hideCallerId: Boolean,
    videoCall: Boolean,
  ) {
    val account = linphoneCore.defaultAccount
    if (account == null) {
      _callState.value = SipCallState.Idle
      appContext?.let { CallService.stop(it) }
      emitError("SIP account is not configured")
      return
    }
    temporarilyRegisteredForCall = true
    if (account.state == RegistrationState.Ok && account.params.isRegisterEnabled) {
      startCandidateDial(linphoneCore, approvedContact, hideCallerId, videoCall)
      return
    }
    pendingOutgoingAfterRegister =
      PendingOutgoingRequest(
        contact = approvedContact,
        hideCallerId = hideCallerId,
        videoCall = videoCall,
      )
    _callState.value = SipCallState.Outgoing(approvedContact.phoneNumber, "Connecting...")
    appContext?.let { CallService.startOrUpdate(it, approvedContact.phoneNumber, "Connecting...") }
    val updated = account.params.clone()
    updated.isRegisterEnabled = true
    account.params = updated
  }

  private fun startCandidateDial(
    linphoneCore: Core,
    approvedContact: AllowedContact,
    hideCallerId: Boolean,
    videoCall: Boolean,
  ) {
    val candidates = approvedContact.dialCandidates(preferredFirst = preferredDialStyle)
    val firstCandidate = candidates.firstOrNull() ?: return
    placeCallAttempt(
      linphoneCore = linphoneCore,
      approvedContact = approvedContact,
      style = firstCandidate.first,
      dialNumber = firstCandidate.second,
      remainingCandidates = candidates.drop(1),
      hideCallerId = hideCallerId,
      videoCall = videoCall,
    )
  }

  fun call(number: String, hideCallerId: Boolean = false, videoCall: Boolean = false) {
    runOnMain {
      try {
        val linphoneCore =
          core ?: throw IllegalStateException("SIP engine is not initialized")
        val rawTarget = number.trim()
        val cleanTarget =
          if (rawTarget.startsWith("sip:", ignoreCase = true)) {
            rawTarget
          } else {
            rawTarget.replace(Regex("[\\s\\-()]+"), "")
          }
        if (cleanTarget.isEmpty()) {
          emitError("Select a contact to call")
          return@runOnMain
        }
        val approvedContact = AllowedContacts.findByNumber(cleanTarget)
        if (approvedContact == null) {
          emitError("Calls are restricted to approved contacts only.")
          return@runOnMain
        }

        // If a call is already active, pause it before adding a second call
        linphoneCore.currentCall?.let { current ->
          if (current.state == Call.State.StreamsRunning || current.state == Call.State.Connected) {
            current.pause()
          }
        }

        linphoneCore.reloadSoundDevices()
        if (videoCall && videoPreferenceEnabled) {
          linphoneCore.isVideoCaptureEnabled = true
          linphoneCore.isVideoDisplayEnabled = true
          linphoneCore.reloadVideoDevices()
        }

        userInitiatedHangUp = false
        if (requiresRegisterForOutgoing) {
          registerTemporarilyAndCall(
            linphoneCore = linphoneCore,
            approvedContact = approvedContact,
            hideCallerId = hideCallerId,
            videoCall = videoCall,
          )
        } else {
          startCandidateDial(
            linphoneCore = linphoneCore,
            approvedContact = approvedContact,
            hideCallerId = hideCallerId,
            videoCall = videoCall,
          )
        }
      } catch (e: Exception) {
        emitError("Call failed: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  private fun placeCallAttempt(
    linphoneCore: Core,
    approvedContact: AllowedContact,
    style: DialFormatStyle,
    dialNumber: String,
    remainingCandidates: List<Pair<DialFormatStyle, String>>,
    hideCallerId: Boolean,
    videoCall: Boolean,
  ) {
    try {
      val defaultAccount = linphoneCore.defaultAccount
      val domain = defaultAccount?.params?.identityAddress?.domain ?: currentDomain
      if (domain.isBlank()) {
        throw IllegalStateException("Not registered to a SIP domain")
      }
      val serverPort = defaultAccount?.params?.serverAddress?.port ?: 0
      val uriHost = if (serverPort > 0 && serverPort != 5060) "$domain:$serverPort" else domain
      val sipUri = "sip:$dialNumber@$uriHost"

      val address =
        (linphoneCore.interpretUrl(dialNumber)
            ?: linphoneCore.interpretUrl(sipUri)
            ?: Factory.instance().createAddress(sipUri)
            ?: throw IllegalArgumentException("Invalid SIP address: $sipUri"))
          .apply { transport = TransportType.Udp }

      requestedVideoForCurrentCall = videoCall && videoPreferenceEnabled

      val recordPath = prepareRecordPath(approvedContact.phoneNumber)
      val params =
        linphoneCore.createCallParams(null)?.apply {
          isVideoEnabled = requestedVideoForCurrentCall
          isAudioEnabled = true
          mediaEncryption = MediaEncryption.None
          privacy = if (hideCallerId) Privacy.Id.toInt() else Privacy.None.toInt()
          if (recordPath != null) {
            recordFile = recordPath
          }
        }

      val startedCall =
        if (params != null) {
          linphoneCore.inviteAddressWithParams(address, params)
        } else {
          linphoneCore.inviteAddress(address)
        }
      if (startedCall == null) {
        if (remainingCandidates.isNotEmpty()) {
          val next = remainingCandidates.first()
          placeCallAttempt(
            linphoneCore = linphoneCore,
            approvedContact = approvedContact,
            style = next.first,
            dialNumber = next.second,
            remainingCandidates = remainingCandidates.drop(1),
            hideCallerId = hideCallerId,
            videoCall = videoCall,
          )
        } else {
          if (linphoneCore.callsNb == 0) {
            _callState.value = SipCallState.Idle
            appContext?.let { CallService.stop(it) }
          }
          emitError("Could not start SIP call")
        }
      } else {
        pendingRetriesByPtr[startedCall.nativePointer] =
          PendingDialRetry(
            contact = approvedContact,
            attemptedStyle = style,
            remainingCandidates = remainingCandidates,
            hideCallerId = hideCallerId,
            videoCall = videoCall,
          )
        if (recordPath != null) {
          recordingSessionsByPtr[startedCall.nativePointer] =
            RecordingSession(
              filePath = recordPath,
              remoteParty = approvedContact.phoneNumber,
              startedAtElapsedMs = 0L,
              actuallyStarted = false,
            )
        }
      }
    } catch (e: Exception) {
      if (linphoneCore.callsNb == 0) {
        _callState.value = SipCallState.Idle
        appContext?.let { CallService.stop(it) }
      }
      emitError("Call failed: ${e.localizedMessage ?: "Unknown error"}")
    }
  }

  private fun isAuthOrRegistrationRejection(call: Call, state: Call.State): Boolean {
    if (state != Call.State.Error && state != Call.State.End) return false
    val code = call.errorInfo.protocolCode
    val reason = call.reason
    return code in setOf(401, 403, 407) ||
      reason == Reason.Unauthorized ||
      reason == Reason.Forbidden
  }

  private fun isRetryableDialplanRejection(call: Call, state: Call.State): Boolean {
    if (state != Call.State.Error && state != Call.State.End) return false
    val reason = call.reason
    if (reason == Reason.Busy || reason == Reason.Declined || reason == Reason.NoResponse) {
      return false
    }
    val code = call.errorInfo.protocolCode
    return code in setOf(400, 403, 404, 480, 484, 500, 502, 503, 604) ||
      reason == Reason.NotFound ||
      reason == Reason.AddressIncomplete ||
      reason == Reason.NotAcceptable
  }

  fun hangUp() {
    runOnMain {
      try {
        userInitiatedHangUp = true
        pendingRetriesByPtr.clear()
        pendingOutgoingAfterRegister = null
        val linphoneCore = core ?: return@runOnMain
        if (linphoneCore.isInConference) {
          linphoneCore.terminateConference()
          return@runOnMain
        }
        val activeCall = linphoneCore.currentCall ?: linphoneCore.calls.firstOrNull()
        if (activeCall != null) {
          activeCall.terminate()
        } else {
          if (temporarilyRegisteredForCall) {
            unregisterForIdle(linphoneCore)
          }
          resetAudioAfterCall()
          appContext?.let { CallService.stop(it) }
          _callState.value = SipCallState.Idle
        }
      } catch (e: Exception) {
        emitError("Failed to end call: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  fun toggleHold() {
    runOnMain {
      try {
        val linphoneCore = core ?: return@runOnMain
        val activeCall = linphoneCore.currentCall ?: linphoneCore.calls.firstOrNull()
        if (activeCall == null) {
          emitError("No active call")
          return@runOnMain
        }
        if (activeCall.state == Call.State.Paused || activeCall.state == Call.State.Pausing) {
          activeCall.resume()
          _isPaused.value = false
        } else {
          activeCall.pause()
          _isPaused.value = true
        }
      } catch (e: Exception) {
        emitError("Hold toggle failed: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  fun swapCalls() {
    runOnMain {
      try {
        val linphoneCore = core ?: return@runOnMain
        val calls = linphoneCore.calls
        if (calls.size < 2) {
          emitError("Need 2 calls to swap")
          return@runOnMain
        }
        val current = linphoneCore.currentCall
        val paused =
          calls.firstOrNull {
            it != current && (it.state == Call.State.Paused || it.state == Call.State.PausedByRemote)
          }
        current?.pause()
        paused?.resume()
      } catch (e: Exception) {
        emitError("Swap failed: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  fun mergeCallsToConference() {
    runOnMain {
      try {
        val linphoneCore = core ?: return@runOnMain
        if (linphoneCore.callsNb < 2) {
          emitError("Need 2 calls to merge into conference")
          return@runOnMain
        }
        val result = linphoneCore.addAllToConference()
        if (result == 0) {
          linphoneCore.enterConference()
          _isInConference.value = true
          _isPaused.value = false
        } else {
          emitError("Could not merge calls into conference")
        }
      } catch (e: Exception) {
        emitError("Conference failed: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  fun blindTransfer(targetNumber: String) {
    runOnMain {
      try {
        val linphoneCore = core ?: return@runOnMain
        val activeCall = linphoneCore.currentCall ?: linphoneCore.calls.firstOrNull()
        if (activeCall == null) {
          emitError("No active call to transfer")
          return@runOnMain
        }
        val clean = targetNumber.trim().replace(Regex("[\\s\\-()]+"), "")
        val approved = AllowedContacts.findByNumber(clean)
        if (approved == null) {
          emitError("Calls are restricted to approved contacts only.")
          return@runOnMain
        }
        val domain =
          linphoneCore.defaultAccount?.params?.identityAddress?.domain ?: currentDomain
        val sipUri = "sip:${approved.phoneNumber}@$domain"
        val address =
          linphoneCore.interpretUrl(sipUri)
            ?: Factory.instance().createAddress(sipUri)
            ?: throw IllegalArgumentException("Invalid transfer address")
        val res = activeCall.transferTo(address)
        if (res != 0) {
          emitError("Blind transfer failed")
        }
      } catch (e: Exception) {
        emitError("Transfer failed: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  fun attendedTransfer() {
    runOnMain {
      try {
        val linphoneCore = core ?: return@runOnMain
        val calls = linphoneCore.calls
        if (calls.size < 2) {
          emitError("Need 2 active calls for attended transfer")
          return@runOnMain
        }
        val current = linphoneCore.currentCall ?: calls.first()
        val other = calls.firstOrNull { it != current } ?: return@runOnMain
        val res = other.transferToAnother(current)
        if (res != 0) {
          emitError("Attended transfer failed")
        }
      } catch (e: Exception) {
        emitError("Attended transfer error: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  fun toggleRecording() {
    runOnMain {
      try {
        val linphoneCore = core ?: return@runOnMain
        val activeCall = linphoneCore.currentCall ?: linphoneCore.calls.firstOrNull()
        if (activeCall == null) {
          emitError("No active call to record")
          return@runOnMain
        }
        val callPtr = activeCall.nativePointer
        val remote = extractRemoteParty(activeCall)

        when {
          activeCall.isRecording -> {
            activeCall.stopRecording()
            val savedPath = finalizeRecordingMidCall(activeCall, remote)
            _isRecording.value = false
            _recordingStartElapsedMs.value = 0L
            if (savedPath != null) {
              emitError("Recording saved: ${File(savedPath).name}")
            } else {
              emitError("Recording stopped (audio was too short to save)")
            }
          }
          callPtr in pendingRecordPtrs -> {
            pendingRecordPtrs.remove(callPtr)
            _isRecording.value = false
            _recordingStartElapsedMs.value = 0L
            emitError("Recording cancelled")
          }
          activeCall.state != Call.State.StreamsRunning &&
            activeCall.state != Call.State.Connected -> {
            pendingRecordPtrs.add(callPtr)
            _isRecording.value = true
            _recordingStartElapsedMs.value = 0L
            emitError("Recording armed — starts as soon as audio connects")
          }
          else -> {
            startRecordingInternal(activeCall, remote)
          }
        }
      } catch (e: Exception) {
        emitError("Recording failed: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  fun toggleMute() {
    runOnMain {
      try {
        val activeCall = core?.currentCall ?: core?.calls?.firstOrNull()
        if (activeCall == null) {
          emitError("No active call")
          return@runOnMain
        }
        val nextMuted = !activeCall.microphoneMuted
        activeCall.microphoneMuted = nextMuted
        _isMuted.value = activeCall.microphoneMuted
      } catch (e: Exception) {
        emitError("Failed to toggle mute: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  fun toggleSpeaker() {
    runOnMain {
      try {
        val nextSpeaker = !_isSpeakerOn.value
        setSpeakerEnabled(nextSpeaker)
      } catch (e: Exception) {
        emitError("Failed to switch speaker: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  fun sendDtmf(digit: Char, playTone: Boolean = true) {
    if (playTone) {
      playLocalDtmfTone(digit)
    }
    runOnMain {
      try {
        val activeCall = core?.currentCall ?: core?.calls?.firstOrNull() ?: return@runOnMain
        activeCall.sendDtmf(digit)
      } catch (e: Exception) {
        emitError("Failed to send DTMF '$digit': ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  fun playLocalDtmfTone(digit: Char) {
    try {
      val toneType =
        when (digit) {
          '0' -> ToneGenerator.TONE_DTMF_0
          '1' -> ToneGenerator.TONE_DTMF_1
          '2' -> ToneGenerator.TONE_DTMF_2
          '3' -> ToneGenerator.TONE_DTMF_3
          '4' -> ToneGenerator.TONE_DTMF_4
          '5' -> ToneGenerator.TONE_DTMF_5
          '6' -> ToneGenerator.TONE_DTMF_6
          '7' -> ToneGenerator.TONE_DTMF_7
          '8' -> ToneGenerator.TONE_DTMF_8
          '9' -> ToneGenerator.TONE_DTMF_9
          '*' -> ToneGenerator.TONE_DTMF_S
          '#' -> ToneGenerator.TONE_DTMF_P
          else -> return
        }
      if (toneGenerator == null) {
        toneGenerator = ToneGenerator(AudioManager.STREAM_DTMF, 75)
      }
      toneGenerator?.startTone(toneType, 120)
    } catch (_: Exception) {
      // Ignore tone generator errors on devices without audio sink
    }
  }

  fun attachVideoViews(remoteView: TextureView?, previewView: CaptureTextureView?) {
    runOnMain {
      try {
        core?.nativeVideoWindowId = remoteView
        core?.nativePreviewWindowId = previewView
      } catch (_: Exception) {
        // Ignore if video window attach fails
      }
    }
  }

  fun toggleVideoInCall() {
    runOnMain {
      try {
        val linphoneCore = core ?: return@runOnMain
        if (!videoPreferenceEnabled) {
          emitError("Enable Video Call in Settings first")
          return@runOnMain
        }
        val activeCall = linphoneCore.currentCall ?: return@runOnMain
        val nextEnabled = !activeCall.currentParams.isVideoEnabled
        linphoneCore.isVideoCaptureEnabled = nextEnabled
        linphoneCore.isVideoDisplayEnabled = nextEnabled
        linphoneCore.reloadVideoDevices()
        val params = linphoneCore.createCallParams(activeCall) ?: return@runOnMain
        params.isVideoEnabled = nextEnabled
        requestedVideoForCurrentCall = nextEnabled
        activeCall.update(params)
      } catch (e: Exception) {
        emitError("Could not toggle video: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  fun toggleCamera() {
    runOnMain {
      try {
        val activeCall = core?.currentCall ?: return@runOnMain
        val next = !activeCall.isCameraEnabled
        activeCall.isCameraEnabled = next
        _isCameraEnabled.value = next
      } catch (e: Exception) {
        emitError("Camera toggle failed: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  fun switchCamera() {
    runOnMain {
      try {
        val linphoneCore = core ?: return@runOnMain
        val devices =
          linphoneCore.videoDevicesList.filter { !it.contains("StaticImage", ignoreCase = true) }
        if (devices.size < 2) {
          emitError("Only one camera available")
          return@runOnMain
        }
        val current = linphoneCore.videoDevice
        val idx = devices.indexOf(current)
        val next = devices[(idx + 1) % devices.size]
        linphoneCore.videoDevice = next
      } catch (e: Exception) {
        emitError("Could not switch camera: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  private fun startRecordingInternal(call: Call, remoteParty: String) {
    val callPtr = call.nativePointer
    try {
      val existingSession = recordingSessionsByPtr[callPtr]
      val path =
        if (
          existingSession != null &&
            !finalizedRecordingPaths.contains(existingSession.filePath)
        ) {
          existingSession.filePath
        } else {
          prepareRecordPath(remoteParty)
        }
      if (path == null) {
        emitError("Insufficient storage space to record call")
        return
      }

      if (call.params.recordFile != path) {
        val params = core?.createCallParams(call)
        if (params != null) {
          params.recordFile = path
          call.params = params
        }
      }

      call.startRecording()

      if (call.isRecording) {
        val startedAt = SystemClock.elapsedRealtime()
        recordingSessionsByPtr[callPtr] =
          RecordingSession(
            filePath = path,
            remoteParty = remoteParty,
            startedAtElapsedMs = startedAt,
            actuallyStarted = true,
          )
        _isRecording.value = true
        _recordingStartElapsedMs.value = startedAt
      } else {
        // Audio stream may still be transitioning; arm for StreamsRunning and retry once shortly
        recordingSessionsByPtr[callPtr] =
          RecordingSession(
            filePath = path,
            remoteParty = remoteParty,
            startedAtElapsedMs = 0L,
            actuallyStarted = false,
          )
        pendingRecordPtrs.add(callPtr)
        _isRecording.value = true
        _recordingStartElapsedMs.value = 0L
        mainHandler.postDelayed(
          {
            if (
              callPtr in pendingRecordPtrs &&
                !call.isRecording &&
                (call.state == Call.State.StreamsRunning || call.state == Call.State.Connected)
            ) {
              try {
                call.startRecording()
                if (call.isRecording) {
                  pendingRecordPtrs.remove(callPtr)
                  val now = SystemClock.elapsedRealtime()
                  recordingSessionsByPtr[callPtr]?.apply {
                    startedAtElapsedMs = now
                    actuallyStarted = true
                  }
                  _isRecording.value = true
                  _recordingStartElapsedMs.value = now
                }
              } catch (_: Exception) {
                // StreamsRunning callback will handle it or clean up on call end
              }
            }
          },
          300L,
        )
      }
    } catch (e: Exception) {
      pendingRecordPtrs.remove(callPtr)
      _isRecording.value = false
      _recordingStartElapsedMs.value = 0L
      emitError("Recording failed: ${e.localizedMessage ?: "Storage or audio error"}")
    }
  }

  private fun finalizeRecordingMidCall(call: Call, remoteParty: String): String? {
    val callPtr = call.nativePointer
    val session = recordingSessionsByPtr[callPtr]
    val path = session?.filePath ?: call.params.recordFile
    if (path.isNullOrBlank()) {
      recordingSessionsByPtr.remove(callPtr)
      return null
    }
    if (finalizedRecordingPaths.contains(path)) {
      recordingSessionsByPtr.remove(callPtr)
      return path
    }
    val file = File(path)
    return if (file.exists() && file.length() > 44L) {
      recordingSessionsByPtr.remove(callPtr)
      finalizedRecordingPaths.add(path)
      val recStart = session?.startedAtElapsedMs?.takeIf { it > 0L }
      val durationSec =
        if (recStart != null) {
          ((SystemClock.elapsedRealtime() - recStart) / 1_000L).coerceAtLeast(1L)
        } else {
          1L
        }
      persistAndEmitRecording(
        remoteParty = session?.remoteParty ?: remoteParty,
        file = file,
        durationSeconds = durationSec,
      )
      path
    } else {
      recordingSessionsByPtr.remove(callPtr)
      if (file.exists() && !finalizedRecordingPaths.contains(path)) {
        file.delete()
      }
      null
    }
  }

  private fun finalizeRecordingOnCallTermination(
    call: Call,
    state: Call.State,
    remoteParty: String,
  ): String? {
    val callPtr = call.nativePointer
    try {
      if (call.isRecording) {
        call.stopRecording()
      }
    } catch (_: Exception) {
      // Ignore stop error on terminated call
    }

    val session = recordingSessionsByPtr[callPtr] ?: return null
    val path = session.filePath
    if (finalizedRecordingPaths.contains(path)) {
      recordingSessionsByPtr.remove(callPtr)
      return path
    }

    val file = File(path)
    if (!session.actuallyStarted) {
      if (state == Call.State.Released || state == Call.State.Error) {
        recordingSessionsByPtr.remove(callPtr)
        if (file.exists() && !finalizedRecordingPaths.contains(path)) {
          file.delete()
        }
      }
      return null
    }

    return try {
      if (file.exists() && file.length() > 44L) {
        recordingSessionsByPtr.remove(callPtr)
        finalizedRecordingPaths.add(path)
        val recStart = session.startedAtElapsedMs.takeIf { it > 0L }
        val durationSec =
          if (recStart != null) {
            ((SystemClock.elapsedRealtime() - recStart) / 1_000L).coerceAtLeast(1L)
          } else {
            call.duration.toLong().coerceAtLeast(1L)
          }
        persistAndEmitRecording(
          remoteParty = session.remoteParty.ifBlank { remoteParty },
          file = file,
          durationSeconds = durationSec,
        )
        emitError("Recording saved: ${file.name}")
        path
      } else if (state == Call.State.Released || state == Call.State.Error) {
        // Wait until Released before cleaning up empty/unflushed files
        recordingSessionsByPtr.remove(callPtr)
        if (file.exists() && !finalizedRecordingPaths.contains(path)) {
          file.delete()
        }
        emitError("Recording could not be saved (no audio captured)")
        null
      } else {
        // Call.State.End: keep session until Released in case Linphone flushes asynchronously
        null
      }
    } catch (_: Exception) {
      recordingSessionsByPtr.remove(callPtr)
      null
    }
  }

  private fun persistAndEmitRecording(
    remoteParty: String,
    file: File,
    durationSeconds: Long,
  ) {
    val fileSize = file.length()
    val path = file.absolutePath
    val ctx = appContext
    if (ctx != null) {
      ioScope.launch {
        try {
          val db = AppDatabase.getInstance(ctx)
          val contact = db.contactDao().findByNumber(remoteParty)
          val resolvedName =
            contact?.name?.takeIf { it.isNotBlank() }
              ?: DeviceContactsLoader.findContactNameByNumber(ctx, remoteParty).orEmpty()
          db.recordingDao().insert(
            RecordingEntity(
              phoneNumber = remoteParty,
              displayName = resolvedName,
              filePath = path,
              durationSeconds = durationSeconds,
              fileSizeBytes = fileSize,
            )
          )
        } catch (_: Exception) {
          // Ignore DB error
        }
        exportRecordingToPublicMediaStore(ctx, file)
      }
    }
    _completedRecordings.tryEmit(
      RecordingCompletedEvent(
        phoneNumber = remoteParty,
        filePath = path,
        durationSeconds = durationSeconds,
        fileSizeBytes = fileSize,
      )
    )
  }

  private fun exportRecordingToPublicMediaStore(ctx: Context, sourceFile: File) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return

    val candidateFolders =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        listOf(
          "${Environment.DIRECTORY_RECORDINGS}/Sip Cell",
          "${Environment.DIRECTORY_MUSIC}/Sip Cell",
        )
      } else {
        listOf("${Environment.DIRECTORY_MUSIC}/Sip Cell")
      }

    for (relativeDir in candidateFolders) {
      if (tryWriteAudioToMediaStore(ctx, sourceFile, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, relativeDir)) {
        return
      }
    }

    // Fallback to Downloads/Sip Cell if Audio collection rejects directory on an OEM ROM
    tryWriteAudioToMediaStore(
      ctx = ctx,
      sourceFile = sourceFile,
      collectionUri = MediaStore.Downloads.EXTERNAL_CONTENT_URI,
      relativeDir = "${Environment.DIRECTORY_DOWNLOADS}/Sip Cell",
    )
  }

  private fun tryWriteAudioToMediaStore(
    ctx: Context,
    sourceFile: File,
    collectionUri: android.net.Uri,
    relativeDir: String,
  ): Boolean {
    return try {
      val values =
        ContentValues().apply {
          put(MediaStore.MediaColumns.DISPLAY_NAME, sourceFile.name)
          put(MediaStore.MediaColumns.TITLE, sourceFile.nameWithoutExtension)
          put(MediaStore.MediaColumns.MIME_TYPE, "audio/wav")
          put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
          put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
      val resolver = ctx.contentResolver
      val uri = resolver.insert(collectionUri, values) ?: return false
      resolver.openOutputStream(uri)?.use { out ->
        sourceFile.inputStream().use { input -> input.copyTo(out) }
        out.flush()
      }
      val doneValues = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
      resolver.update(uri, doneValues, null, null)
      true
    } catch (_: Exception) {
      false
    }
  }

  private fun prepareRecordPath(remoteParty: String): String? {
    val ctx = appContext ?: return null
    val dir = File(ctx.filesDir, "recordings")
    if (!dir.exists() && !dir.mkdirs()) return null
    if (dir.usableSpace < MIN_FREE_SPACE_BYTES) {
      return null
    }
    val safeNumber =
      remoteParty.replace(Regex("[^A-Za-z0-9+]"), "_").ifBlank { "unknown" }.take(24)
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    return File(dir, "${safeNumber}_${stamp}.wav").absolutePath
  }

  private fun syncActiveCallsSnapshot(linphoneCore: Core) {
    val items =
      linphoneCore.calls
        .filter { c ->
          c.nativePointer !in blockedIncomingCallPtrs &&
            c.state != Call.State.IncomingReceived &&
            c.state != Call.State.IncomingEarlyMedia
        }
        .map { c ->
        val id = c.nativePointer.toString()
        val party = extractRemoteParty(c)
        val paused = c.state == Call.State.Paused || c.state == Call.State.PausedByRemote
        val statusLabel =
          when {
            paused -> "On Hold"
            c.state == Call.State.StreamsRunning || c.state == Call.State.Connected -> "Active"
            else -> "Connecting"
          }
        ActiveCallItem(
          callId = id,
          remoteParty = party,
          statusLabel = statusLabel,
          isPaused = paused,
          isVideoEnabled = c.currentParams.isVideoEnabled,
        )
      }
    _activeCalls.value = items
    _isInConference.value = linphoneCore.isInConference
  }

  private fun ensureCore(context: Context): Core {
    appContext = context.applicationContext
    core?.let { return it }

    val factory = Factory.instance()
    factory.setDebugMode(false, "SipDialer")
    val config =
      factory.createConfig(null).apply {
        setBool("video", "capture", videoPreferenceEnabled)
        setBool("video", "display", videoPreferenceEnabled)
      }
    val createdCore = factory.createCoreWithConfig(config, appContext)

    createdCore.setAutoIterateEnabled(true)
    createdCore.isIpv6Enabled = false

    val transports = createdCore.transports
    transports.udpPort = -1
    transports.tcpPort = 0
    transports.tlsPort = 0
    transports.dtlsPort = 0
    createdCore.transports = transports

    createdCore.isKeepAliveEnabled = true
    createdCore.isEchoCancellationEnabled = true
    createdCore.isVideoCaptureEnabled = videoPreferenceEnabled
    createdCore.isVideoDisplayEnabled = videoPreferenceEnabled

    createdCore.audioPayloadTypes.forEach { payloadType ->
      val mime = payloadType.mimeType.lowercase()
      val shouldEnable =
        mime == "pcmu" || mime == "pcma" || mime == "opus" || mime == "g729" || mime == "gsm"
      payloadType.enable(shouldEnable)
    }

    val natPolicy =
      createdCore.createNatPolicy().apply {
        isStunEnabled = true
        stunServer = STUN_SERVER
        isIceEnabled = true
      }
    createdCore.natPolicy = natPolicy

    createdCore.addListener(coreListener)
    createdCore.start()
    core = createdCore
    return createdCore
  }

  private fun configureAudioForCall(speaker: Boolean) {
    val audioManager =
      appContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    try {
      audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
      setSpeakerEnabled(speaker)
    } catch (_: Exception) {
      // Ignore audio routing errors
    }
  }

  private fun setSpeakerEnabled(enabled: Boolean) {
    val audioManager =
      appContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val targetType =
          if (enabled) AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
          else AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
        val device = audioManager.availableCommunicationDevices.firstOrNull { it.type == targetType }
        if (device != null) {
          audioManager.setCommunicationDevice(device)
        } else if (!enabled) {
          audioManager.clearCommunicationDevice()
        }
      } else {
        @Suppress("DEPRECATION")
        audioManager.isSpeakerphoneOn = enabled
      }
      _isSpeakerOn.value = enabled
    } catch (_: Exception) {
      _isSpeakerOn.value = false
    }
  }

  private fun resetAudioAfterCall() {
    val audioManager =
      appContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        audioManager.clearCommunicationDevice()
      } else {
        @Suppress("DEPRECATION")
        audioManager.isSpeakerphoneOn = false
      }
      audioManager.mode = AudioManager.MODE_NORMAL
    } catch (_: Exception) {
      // Ignore cleanup errors
    }
  }

  private fun extractRemoteParty(call: Call): String {
    val address = call.remoteAddress
    val display = address.displayName?.takeIf { it.isNotBlank() }
    val user = address.username?.takeIf { it.isNotBlank() }
    return when {
      display != null && user != null && display != user -> "$display ($user)"
      user != null -> user
      display != null -> display
      else -> address.asStringUriOnly()
    }
  }

  private fun extractCallFailureDetail(
    call: Call,
    state: Call.State,
    message: String,
    previousState: SipCallState,
  ): String? {
    val errorInfo = call.errorInfo
    val code = errorInfo.protocolCode
    val phrase = errorInfo.phrase?.takeIf { it.isNotBlank() }
    val reason = call.reason
    val isAbnormalReason = reason != Reason.None && reason != Reason.Transferred

    if (state != Call.State.Error && !isAbnormalReason) {
      return null
    }
    if (previousState is SipCallState.Idle && state != Call.State.Error) {
      return null
    }

    return when {
      code > 0 && phrase != null -> "Call failed ($code $phrase)"
      phrase != null -> "Call failed: $phrase"
      message.isNotBlank() -> "Call failed: $message"
      isAbnormalReason -> "Call failed: ${reason.name}"
      else -> "Call failed"
    }
  }

  private fun inspectSipBalanceText(rawText: String?) {
    if (rawText.isNullOrBlank()) return
    BalanceParser.parseFromSipText(rawText)?.let { parsed ->
      _balanceUpdates.tryEmit(SipBalanceUpdate(parsed.amount, parsed.currency, "SIP"))
    }
  }

  private fun inspectCallBalanceHeaders(call: Call) {
    val headerNames =
      listOf(
        "X-Balance",
        "Balance",
        "X-Account-Balance",
        "X-Credit",
        "X-Remaining-Balance",
        "P-Charge-Info",
      )
    val remoteParams = runCatching { call.remoteParams }.getOrNull() ?: return
    for (name in headerNames) {
      val value = runCatching { remoteParams.getCustomHeader(name) }.getOrNull()?.trim()
      if (!value.isNullOrEmpty()) {
        BalanceParser.parseFromText(value)?.let { parsed ->
          _balanceUpdates.tryEmit(SipBalanceUpdate(parsed.amount, parsed.currency, "SIP"))
          return
        }
      }
    }
  }

  private fun emitError(message: String) {
    _errorMessages.tryEmit(message)
  }

  private fun runOnMain(block: () -> Unit) {
    if (Looper.myLooper() == Looper.getMainLooper()) {
      block()
    } else {
      mainHandler.post(block)
    }
  }
}
