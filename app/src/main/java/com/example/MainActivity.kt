package com.example

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sip.SipCallState
import com.example.ui.ActiveScreen
import com.example.ui.MainTab
import com.example.ui.SipDialerViewModel
import com.example.ui.components.BalanceEditDialog
import com.example.ui.components.EmergencyNoticeDialog
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InCallScreen
import com.example.ui.screens.RecordingsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.DeepMidnightBottom
import com.example.ui.theme.PrimaryContainerGlass
import com.example.ui.theme.SipDialerTheme

class MainActivity : ComponentActivity() {

  private val viewModel: SipDialerViewModel by viewModels()
  private var isInPipModeState by mutableStateOf(false)
  private var showEmergencyNoticeState by mutableStateOf(true)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
      navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
    )
    setContent {
      SipDialerTheme {
        SipDialerApp(
          viewModel = viewModel,
          isInPipMode = isInPipModeState,
          showEmergencyNotice = showEmergencyNoticeState,
          onDismissEmergencyNotice = { showEmergencyNoticeState = false },
        )
      }
    }
  }

  override fun onStart() {
    super.onStart()
    if (viewModel.callState.value is SipCallState.Idle) {
      showEmergencyNoticeState = true
    }
  }

  override fun onUserLeaveHint() {
    super.onUserLeaveHint()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val currentCall = viewModel.callState.value
      if (currentCall is SipCallState.Connected || currentCall is SipCallState.Outgoing) {
        try {
          val params =
            PictureInPictureParams.Builder().setAspectRatio(Rational(9, 16)).build()
          enterPictureInPictureMode(params)
        } catch (_: Exception) {
          // Ignore PiP unsupported devices
        }
      }
    }
  }

  override fun onPictureInPictureModeChanged(
    isInPictureInPictureMode: Boolean,
    newConfig: Configuration,
  ) {
    super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    isInPipModeState = isInPictureInPictureMode
  }
}

@Composable
private fun SipDialerApp(
  viewModel: SipDialerViewModel,
  isInPipMode: Boolean,
  showEmergencyNotice: Boolean,
  onDismissEmergencyNotice: () -> Unit,
) {
  val activeScreen by viewModel.activeScreen.collectAsStateWithLifecycle()
  val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
  val loginForm by viewModel.loginForm.collectAsStateWithLifecycle()
  val registrationState by viewModel.registrationState.collectAsStateWithLifecycle()
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val callHistory by viewModel.callHistory.collectAsStateWithLifecycle()
  val recordings by viewModel.recordings.collectAsStateWithLifecycle()

  val callState by viewModel.callState.collectAsStateWithLifecycle()
  val activeCalls by viewModel.activeCalls.collectAsStateWithLifecycle()
  val isInConference by viewModel.isInConference.collectAsStateWithLifecycle()
  val durationSeconds by viewModel.callDurationSeconds.collectAsStateWithLifecycle()
  val recordingSeconds by viewModel.recordingDurationSeconds.collectAsStateWithLifecycle()
  val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
  val isSpeakerOn by viewModel.isSpeakerOn.collectAsStateWithLifecycle()
  val isPaused by viewModel.isPaused.collectAsStateWithLifecycle()
  val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
  val isVideoActive by viewModel.isVideoActive.collectAsStateWithLifecycle()
  val isCameraEnabled by viewModel.isCameraEnabled.collectAsStateWithLifecycle()
  val callQuality by viewModel.callQuality.collectAsStateWithLifecycle()
  val telemetry by viewModel.deviceTelemetry.collectAsStateWithLifecycle()
  val activeCallNotes by viewModel.activeCallNotes.collectAsStateWithLifecycle()
  val activeCallTags by viewModel.activeCallTags.collectAsStateWithLifecycle()
  val isRefreshingBalance by viewModel.isRefreshingBalance.collectAsStateWithLifecycle()

  var showBalanceDialog by remember { mutableStateOf(false) }

  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(Unit) {
    viewModel.snackbarMessages.collect { message ->
      snackbarHostState.currentSnackbarData?.dismiss()
      snackbarHostState.showSnackbar(message)
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    Crossfade(targetState = activeScreen, label = "screen_transition") { screen ->
      when (screen) {
        ActiveScreen.MAIN_TABS -> {
          Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
              NavigationBar(
                containerColor = DeepMidnightBottom.copy(alpha = 0.92f),
              ) {
                NavigationBarItem(
                  selected = selectedTab == MainTab.HOME,
                  onClick = { viewModel.selectTab(MainTab.HOME) },
                  icon = {
                    Icon(
                      Icons.Rounded.Home,
                      contentDescription = stringResource(R.string.tab_home),
                    )
                  },
                  label = { Text(stringResource(R.string.tab_home)) },
                  modifier = Modifier.testTag("nav_home"),
                  colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                  ),
                )
                NavigationBarItem(
                  selected = selectedTab == MainTab.HISTORY,
                  onClick = { viewModel.selectTab(MainTab.HISTORY) },
                  icon = {
                    Icon(
                      Icons.Rounded.History,
                      contentDescription = stringResource(R.string.tab_history),
                    )
                  },
                  label = { Text(stringResource(R.string.tab_history)) },
                  modifier = Modifier.testTag("nav_history"),
                  colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                  ),
                )
                NavigationBarItem(
                  selected = selectedTab == MainTab.SETTINGS,
                  onClick = { viewModel.selectTab(MainTab.SETTINGS) },
                  icon = {
                    Icon(
                      Icons.Rounded.Settings,
                      contentDescription = stringResource(R.string.tab_settings),
                    )
                  },
                  label = { Text(stringResource(R.string.tab_settings)) },
                  modifier = Modifier.testTag("nav_settings"),
                  colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                  ),
                )
              }
            },
          ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
              when (selectedTab) {
                MainTab.HOME -> {
                  HomeScreen(
                    contacts = viewModel.approvedContacts,
                    username = loginForm.username,
                    registrationState = registrationState,
                    settings = settings,
                    isRefreshingBalance = isRefreshingBalance,
                    hasLiveBalanceApi = viewModel.hasLiveBalanceApi,
                    onRefreshBalance = { viewModel.refreshBalance(silent = false) },
                    onOpenBalanceDialog = { showBalanceDialog = true },
                    onCallContact = viewModel::callContact,
                    onReconnectSip = viewModel::reconnectSip,
                    onPermissionMessage = viewModel::showMessage,
                  )
                }
                MainTab.HISTORY -> {
                  HistoryScreen(
                    history = callHistory,
                    availableTags = settings.customTags,
                    onCallNumber = viewModel::dialSpecificNumber,
                    onSaveNotesAndTags = viewModel::updateHistoryNotesAndTags,
                    onAddCustomTag = viewModel::addCustomTag,
                    onDeleteGroup = viewModel::deleteCallHistoryGroup,
                    onOpenRecordings = viewModel::openRecordings,
                  )
                }
                MainTab.SETTINGS -> {
                  SettingsScreen(
                    settings = settings,
                    hasLiveBalanceApi = viewModel.hasLiveBalanceApi,
                    onOpenBalanceDialog = { showBalanceDialog = true },
                    onRefreshBalance = { viewModel.refreshBalance(silent = false) },
                    onToggleHideCallerId = viewModel::setHideCallerIdAlways,
                    onToggleVideo = viewModel::setVideoEnabled,
                    onToggleAutoRecord = viewModel::setAutoRecordAllCalls,
                    onOpenRecordings = viewModel::openRecordings,
                  )
                }
              }
            }
          }
        }
        ActiveScreen.RECORDINGS -> {
          RecordingsScreen(
            recordings = recordings,
            onDeleteRecording = viewModel::deleteRecording,
            onDeleteAll = viewModel::deleteAllRecordings,
            onErrorMessage = viewModel::showMessage,
            onBack = viewModel::closeRecordings,
          )
        }
        ActiveScreen.IN_CALL -> {
          InCallScreen(
            callState = callState,
            activeCalls = activeCalls,
            isInConference = isInConference,
            durationSeconds = durationSeconds,
            recordingSeconds = recordingSeconds,
            isMuted = isMuted,
            isSpeakerOn = isSpeakerOn,
            isPaused = isPaused,
            isRecording = isRecording,
            isVideoActive = isVideoActive,
            isCameraEnabled = isCameraEnabled,
            videoPreferenceEnabled = settings.videoEnabled,
            callQuality = callQuality,
            telemetry = telemetry,
            notes = activeCallNotes,
            selectedTags = activeCallTags,
            availableTags = settings.customTags,
            isInPipMode = isInPipMode,
            onToggleMute = viewModel::toggleMute,
            onToggleSpeaker = viewModel::toggleSpeaker,
            onToggleHold = viewModel::toggleHold,
            onToggleRecording = viewModel::toggleRecording,
            onSwapCalls = viewModel::swapCalls,
            onMergeCalls = viewModel::mergeCallsToConference,
            onToggleVideo = viewModel::toggleVideoInCall,
            onToggleCamera = viewModel::toggleCamera,
            onSwitchCamera = viewModel::switchCamera,
            onNotesChange = viewModel::updateActiveCallNotes,
            onToggleTag = viewModel::toggleActiveCallTag,
            onAddCustomTag = viewModel::addCustomTag,
            onHangUp = viewModel::hangUpCall,
          )
        }
      }
    }

    if (
      showEmergencyNotice &&
        !isInPipMode &&
        activeScreen != ActiveScreen.IN_CALL
    ) {
      EmergencyNoticeDialog(onConfirm = onDismissEmergencyNotice)
    }

    if (showBalanceDialog && !isInPipMode && activeScreen != ActiveScreen.IN_CALL) {
      BalanceEditDialog(
        settings = settings,
        hasLiveBalanceApi = viewModel.hasLiveBalanceApi,
        isRefreshingBalance = isRefreshingBalance,
        onSyncLiveNow = { viewModel.refreshBalance(silent = false) },
        onSave = { amount, currency, rate ->
          viewModel.saveManualBalance(amount = amount, currency = currency, ratePerMinute = rate)
        },
        onDismiss = { showBalanceDialog = false },
      )
    }

    if (!isInPipMode) {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(bottom = 76.dp, start = 16.dp, end = 16.dp),
      ) { data ->
        Snackbar(
          snackbarData = data,
          shape = RoundedCornerShape(18.dp),
          containerColor = PrimaryContainerGlass,
          contentColor = MaterialTheme.colorScheme.onBackground,
        )
      }
    }
  }
}
