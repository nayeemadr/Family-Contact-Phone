package com.example.ui.screens

import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CallMerge
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SwapCalls
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.AllowedContacts
import com.example.sip.ActiveCallItem
import com.example.sip.CallQualityMetrics
import com.example.sip.SipCallState
import com.example.sip.SipManager
import com.example.ui.DeviceTelemetry
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassCircleButton
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlowEmerald
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PrimaryContainerGlass
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.TertiaryEmerald
import java.util.Locale
import org.linphone.mediastream.video.capture.CaptureTextureView

@Composable
fun InCallScreen(
  callState: SipCallState,
  activeCalls: List<ActiveCallItem>,
  isInConference: Boolean,
  durationSeconds: Long,
  recordingSeconds: Long,
  isMuted: Boolean,
  isSpeakerOn: Boolean,
  isPaused: Boolean,
  isRecording: Boolean,
  isVideoActive: Boolean,
  isCameraEnabled: Boolean,
  videoPreferenceEnabled: Boolean,
  callQuality: CallQualityMetrics,
  telemetry: DeviceTelemetry,
  notes: String,
  selectedTags: Set<String>,
  availableTags: Set<String>,
  isInPipMode: Boolean,
  onToggleMute: () -> Unit,
  onToggleSpeaker: () -> Unit,
  onToggleHold: () -> Unit,
  onToggleRecording: () -> Unit,
  onSwapCalls: () -> Unit,
  onMergeCalls: () -> Unit,
  onToggleVideo: () -> Unit,
  onToggleCamera: () -> Unit,
  onSwitchCamera: () -> Unit,
  onNotesChange: (String) -> Unit,
  onToggleTag: (String) -> Unit,
  onAddCustomTag: (String) -> Unit,
  onHangUp: () -> Unit,
) {
  var showQualityDialog by remember { mutableStateOf(false) }
  var showNotesDialog by remember { mutableStateOf(false) }

  val haptics = LocalHapticFeedback.current

  val (rawRemoteParty, statusText, isConnected) =
    when (callState) {
      is SipCallState.Outgoing -> Triple(callState.remoteParty, callState.statusLabel, false)
      is SipCallState.Connected ->
        Triple(
          if (isInConference) "3-Way Conference" else callState.remoteParty,
          if (isPaused) "On Hold" else if (isInConference) "Conference" else "Connected",
          true,
        )
      else -> Triple("", "", false)
    }

  val matchedContact =
    remember(rawRemoteParty, isInConference) {
      if (isInConference) null else AllowedContacts.findByNumber(rawRemoteParty)
    }
  val remoteDisplayName = matchedContact?.name ?: rawRemoteParty.ifEmpty { "Unknown" }
  val remoteSubNumber = matchedContact?.formattedNumber

  val formattedTimer =
    remember(durationSeconds) {
      String.format(Locale.US, "%02d:%02d", durationSeconds / 60L, durationSeconds % 60L)
    }

  val formattedRecTimer =
    remember(recordingSeconds) {
      String.format(Locale.US, "%02d:%02d", recordingSeconds / 60L, recordingSeconds % 60L)
    }

  val nonWaitingCalls = activeCalls

  // Compact Picture-in-Picture layout when user pressed Home
  if (isInPipMode) {
    LiquidGlassBackground(accentOrbColor = GlowEmerald) {
      Box(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Call,
            contentDescription = "Active Call",
            tint = TertiaryEmerald,
            modifier = Modifier.size(28.dp),
          )
          Text(
            text = remoteDisplayName.ifEmpty { "Call" },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = if (isConnected) formattedTimer else statusText,
            fontFamily = JetBrainsMonoFamily,
            color = TertiaryEmerald,
            fontSize = 14.sp,
          )
        }
      }
    }
    return
  }

  LiquidGlassBackground(
    accentOrbColor = if (isConnected) GlowEmerald else MaterialTheme.colorScheme.primary
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      // Optional Video Render Views when Video Call is active
      if (isVideoActive) {
        VideoCallOverlay(
          isCameraEnabled = isCameraEnabled,
          onToggleCamera = onToggleCamera,
          onSwitchCamera = onSwitchCamera,
        )
      }

      Column(
        modifier =
          Modifier.fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Column(
          modifier = Modifier.widthIn(max = 440.dp).fillMaxSize(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          // Top Telemetry + Call Quality + Silent Recording Badge
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            LiquidGlassCard(shape = CircleShape) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector =
                    if (telemetry.networkType == "Wi-Fi") Icons.Rounded.Wifi
                    else Icons.Rounded.SignalCellularAlt,
                  contentDescription = "Network type",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = telemetry.networkType,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Icon(
                  imageVector = Icons.Rounded.BatteryStd,
                  contentDescription = "Battery level",
                  tint = TertiaryEmerald,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = "${telemetry.batteryPercent}%",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onBackground,
                )
              }
            }

            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (isRecording) {
                LiquidGlassCard(
                  shape = CircleShape,
                  tintColor = ErrorCrimson.copy(alpha = 0.25f),
                  modifier = Modifier.testTag("recording_indicator"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.FiberManualRecord,
                      contentDescription = "Recording active",
                      tint = ErrorCrimson,
                      modifier = Modifier.size(10.dp),
                    )
                    Text(
                      text = "REC $formattedRecTimer",
                      fontFamily = JetBrainsMonoFamily,
                      fontSize = 11.sp,
                      color = Color.White,
                    )
                  }
                }
              }

              val qualityColor =
                when (callQuality.levelLabel) {
                  "Good" -> TertiaryEmerald
                  "Fair" -> StatusAmber
                  else -> ErrorCrimson
                }
              LiquidGlassCard(
                shape = CircleShape,
                modifier =
                  Modifier.clip(CircleShape)
                    .clickable { showQualityDialog = true }
                    .testTag("call_quality_indicator"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.SignalCellularAlt,
                    contentDescription = "Call Quality Details",
                    tint = qualityColor,
                    modifier = Modifier.size(15.dp),
                  )
                  Text(
                    text = callQuality.levelLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = qualityColor,
                  )
                }
              }
            }
          }

          // Multi-call Swap / Merge Banner
          AnimatedVisibility(visible = nonWaitingCalls.size >= 2 && !isInConference) {
            LiquidGlassCard(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(20.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "${nonWaitingCalls.size} Calls Active",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  TextButton(onClick = onSwapCalls, modifier = Modifier.testTag("swap_calls_button")) {
                    Icon(Icons.Rounded.SwapCalls, contentDescription = "Swap", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Swap")
                  }
                  TextButton(onClick = onMergeCalls, modifier = Modifier.testTag("merge_calls_button")) {
                    Icon(Icons.Rounded.CallMerge, contentDescription = "Merge", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Merge")
                  }
                }
              }
            }
          }

          // Center Caller Info (hidden partially when video is active)
          if (!isVideoActive) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              LiquidGlassCard(
                modifier = Modifier.size(88.dp),
                shape = CircleShape,
                tintColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
              ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                  if (matchedContact != null) {
                    Text(
                      text = matchedContact.initials,
                      style = MaterialTheme.typography.headlineMedium,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  } else {
                    Icon(
                      imageVector = if (isInConference) Icons.Rounded.Groups else Icons.Rounded.Person,
                      contentDescription = "Remote caller",
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(40.dp),
                    )
                  }
                }
              }

              Text(
                text = remoteDisplayName,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("incall_remote_party"),
              )

              if (remoteSubNumber != null) {
                Text(
                  text = remoteSubNumber,
                  fontFamily = JetBrainsMonoFamily,
                  fontSize = 14.sp,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              Text(
                text = if (isConnected) "$statusText • $formattedTimer" else statusText,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 17.sp,
                color = if (isConnected) TertiaryEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("incall_timer"),
              )
            }
          } else {
            Spacer(modifier = Modifier.weight(1f))
          }

          // Controls Grid + Red End Call Button (No dialer/keypad/arbitrary-number inputs)
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
              CallControlButton(
                icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                label = if (isMuted) "Unmute" else "Mute",
                active = isMuted,
                onClick = onToggleMute,
                tag = "mute_button",
              )
              CallControlButton(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                label = "Speaker",
                active = isSpeakerOn,
                onClick = onToggleSpeaker,
                tag = "speaker_button",
              )
              CallControlButton(
                icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                label = if (isPaused) "Resume" else "Hold",
                active = isPaused,
                onClick = onToggleHold,
                tag = "hold_button",
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
              CallControlButton(
                icon = Icons.Rounded.FiberManualRecord,
                label = if (isRecording) "Stop Rec" else "Record",
                active = isRecording,
                activeColor = ErrorCrimson,
                onClick = onToggleRecording,
                tag = "record_button",
              )
              CallControlButton(
                icon = Icons.Rounded.EditNote,
                label = "Notes",
                active = notes.isNotBlank() || selectedTags.isNotEmpty(),
                onClick = { showNotesDialog = true },
                tag = "call_notes_button",
              )
              if (videoPreferenceEnabled) {
                CallControlButton(
                  icon = if (isVideoActive) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                  label = "Video",
                  active = isVideoActive,
                  onClick = onToggleVideo,
                  tag = "toggle_video_button",
                )
              }
            }

            LiquidGlassCircleButton(
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onHangUp()
              },
              size = 74.dp,
              containerColor = ErrorCrimson,
              borderColor = Color(0x99FFFFFF),
              modifier = Modifier.testTag("end_call_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.CallEnd,
                contentDescription = "End Call",
                tint = Color.White,
                modifier = Modifier.size(32.dp),
              )
            }
          }
        }
      }
    }
  }

  if (showQualityDialog) {
    AlertDialog(
      onDismissRequest = { showQualityDialog = false },
      containerColor = PrimaryContainerGlass,
      title = { Text("Call Quality (${callQuality.levelLabel})") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          QualityRow("Codec", callQuality.codecName)
          QualityRow("Jitter", String.format(Locale.US, "%.1f ms", callQuality.jitterMs))
          QualityRow("Packet Loss", String.format(Locale.US, "%.2f %%", callQuality.packetLossPercent))
          QualityRow("Latency (RTT)", String.format(Locale.US, "%.0f ms", callQuality.latencyMs))
          QualityRow("Bitrate", String.format(Locale.US, "%.1f kbps", callQuality.bitrateKbps))
        }
      },
      confirmButton = {
        TextButton(onClick = { showQualityDialog = false }) { Text("Close") }
      },
    )
  }

  if (showNotesDialog) {
    CallNotesDialog(
      notes = notes,
      selectedTags = selectedTags,
      availableTags = availableTags,
      onNotesChange = onNotesChange,
      onToggleTag = onToggleTag,
      onAddCustomTag = onAddCustomTag,
      onDismiss = { showNotesDialog = false },
    )
  }
}

@Composable
private fun VideoCallOverlay(
  isCameraEnabled: Boolean,
  onToggleCamera: () -> Unit,
  onSwitchCamera: () -> Unit,
) {
  val remoteViewRef = remember { mutableStateOf<TextureView?>(null) }
  val previewViewRef = remember { mutableStateOf<CaptureTextureView?>(null) }

  DisposableEffect(Unit) {
    onDispose {
      SipManager.attachVideoViews(null, null)
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AndroidView(
      factory = { ctx ->
        TextureView(ctx).also { tv ->
          remoteViewRef.value = tv
          SipManager.attachVideoViews(tv, previewViewRef.value)
        }
      },
      modifier = Modifier.fillMaxSize(),
    )

    AndroidView(
      factory = { ctx ->
        CaptureTextureView(ctx).also { pv ->
          previewViewRef.value = pv
          SipManager.attachVideoViews(remoteViewRef.value, pv)
        }
      },
      modifier =
        Modifier.align(Alignment.TopEnd)
          .statusBarsPadding()
          .padding(top = 64.dp, end = 16.dp)
          .size(width = 100.dp, height = 140.dp)
          .clip(RoundedCornerShape(16.dp)),
    )

    Row(
      modifier =
        Modifier.align(Alignment.TopStart).statusBarsPadding().padding(top = 64.dp, start = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      LiquidGlassCircleButton(onClick = onToggleCamera, size = 48.dp) {
        Icon(
          imageVector = if (isCameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
          contentDescription = "Toggle Camera",
          tint = Color.White,
        )
      }
      LiquidGlassCircleButton(onClick = onSwitchCamera, size = 48.dp) {
        Icon(
          imageVector = Icons.Rounded.Cameraswitch,
          contentDescription = "Switch Camera",
          tint = Color.White,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CallNotesDialog(
  notes: String,
  selectedTags: Set<String>,
  availableTags: Set<String>,
  onNotesChange: (String) -> Unit,
  onToggleTag: (String) -> Unit,
  onAddCustomTag: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var customTag by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = PrimaryContainerGlass,
    title = { Text("Call Notes & Tags") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = notes,
          onValueChange = onNotesChange,
          label = { Text("Notes") },
          minLines = 3,
          modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          (availableTags + selectedTags).forEach { tag ->
            FilterChip(
              selected = tag in selectedTags,
              onClick = { onToggleTag(tag) },
              label = { Text(tag) },
            )
          }
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = customTag,
            onValueChange = { customTag = it },
            label = { Text("Custom Tag") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          TextButton(
            onClick = {
              onAddCustomTag(customTag)
              customTag = ""
            },
            enabled = customTag.isNotBlank(),
          ) {
            Text("Add")
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onDismiss) { Text("Done") }
    },
  )
}

@Composable
private fun QualityRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, fontFamily = JetBrainsMonoFamily, color = MaterialTheme.colorScheme.onBackground)
  }
}

@Composable
private fun CallControlButton(
  icon: ImageVector,
  label: String,
  active: Boolean,
  activeColor: Color? = null,
  onClick: () -> Unit,
  tag: String,
) {
  val highlightColor = activeColor ?: MaterialTheme.colorScheme.primary
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    LiquidGlassCircleButton(
      onClick = onClick,
      size = 58.dp,
      containerColor = if (active) highlightColor.copy(alpha = 0.85f) else GlassSurface,
      borderColor = if (active) Color.White else null,
      modifier = Modifier.testTag(tag),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (active) Color.White else MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.size(24.dp),
      )
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (active) highlightColor else MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
