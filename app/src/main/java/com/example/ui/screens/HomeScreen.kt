package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AllowedContact
import com.example.data.BalanceParser
import com.example.data.ContactAccent
import com.example.data.DialerSettings
import com.example.sip.SipRegistrationState
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassCircleButton
import kotlin.math.floor
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentRose
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GlassBorderBright
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.TertiaryEmerald

@Composable
fun HomeScreen(
  contacts: List<AllowedContact>,
  username: String,
  registrationState: SipRegistrationState,
  settings: DialerSettings,
  isRefreshingBalance: Boolean,
  hasLiveBalanceApi: Boolean,
  onRefreshBalance: () -> Unit,
  onOpenBalanceDialog: () -> Unit,
  onCallContact: (AllowedContact, Boolean) -> Unit,
  onReconnectSip: () -> Unit,
  onPermissionMessage: (String) -> Unit,
) {
  val context = LocalContext.current
  val haptics = LocalHapticFeedback.current

  var pendingContact by remember { mutableStateOf<AllowedContact?>(null) }
  var pendingVideoCall by remember { mutableStateOf(false) }

  var hasMicPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var micDeniedNotice by remember { mutableStateOf(false) }

  val micPermissionMessage = stringResource(R.string.mic_permission_required)
  val videoPermissionMessage = stringResource(R.string.video_permission_required)

  val audioPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasMicPermission = granted
      val target = pendingContact
      pendingContact = null
      if (granted) {
        micDeniedNotice = false
        if (target != null) {
          onCallContact(target, false)
        }
      } else {
        micDeniedNotice = true
        onPermissionMessage(micPermissionMessage)
      }
    }

  val videoPermissionsLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
      val micOk = result[Manifest.permission.RECORD_AUDIO] == true || hasMicPermission
      val camOk = result[Manifest.permission.CAMERA] == true
      hasMicPermission = micOk
      val target = pendingContact
      pendingContact = null
      if (target != null) {
        if (micOk && camOk) {
          micDeniedNotice = false
          onCallContact(target, true)
        } else if (micOk) {
          micDeniedNotice = false
          onPermissionMessage("Camera permission declined; placing audio-only call.")
          onCallContact(target, false)
        } else {
          micDeniedNotice = true
          onPermissionMessage(micPermissionMessage)
        }
      }
    }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

  LaunchedEffect(Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val notifGranted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!notifGranted) {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  fun initiateCall(contact: AllowedContact, video: Boolean) {
    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    val micOk =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    hasMicPermission = micOk

    if (video) {
      val camOk =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
          PackageManager.PERMISSION_GRANTED
      if (micOk && camOk) {
        onCallContact(contact, true)
      } else {
        pendingContact = contact
        pendingVideoCall = true
        onPermissionMessage(videoPermissionMessage)
        videoPermissionsLauncher.launch(
          arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        )
      }
    } else {
      if (micOk) {
        onCallContact(contact, false)
      } else {
        pendingContact = contact
        pendingVideoCall = false
        onPermissionMessage(micPermissionMessage)
        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
      }
    }
  }

  LiquidGlassBackground {
    BoxWithConstraints(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .padding(horizontal = 20.dp),
      contentAlignment = Alignment.TopCenter,
    ) {
      val isWideScreen = maxWidth >= 600.dp

      Column(
        modifier =
          Modifier.widthIn(max = if (isWideScreen) 840.dp else 520.dp)
            .fillMaxSize()
            .padding(top = 10.dp),
      ) {
        // Top Account Balance Bar
        HomeBalanceTopCard(
          settings = settings,
          isRefreshingBalance = isRefreshingBalance,
          hasLiveBalanceApi = hasLiveBalanceApi,
          onRefreshClick = onRefreshBalance,
          onEditClick = onOpenBalanceDialog,
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Centered Hero Header: Quick Call, Approved contacts & Online status
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = stringResource(R.string.home_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(12.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            HomeStatusIndicatorPill(
              username = username,
              registrationState = registrationState,
              onReconnectClick = onReconnectSip,
            )
            LiquidGlassCard(
              shape = CircleShape,
              tintColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            ) {
              Text(
                text = "${contacts.size} Contacts",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              )
            }
          }
        }

        // Microphone permission banner when denied
        AnimatedVisibility(visible = micDeniedNotice && !hasMicPermission) {
          LiquidGlassCard(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            shape = RoundedCornerShape(18.dp),
            tintColor = StatusAmber.copy(alpha = 0.14f),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.MicOff,
                contentDescription = "Microphone access required",
                tint = StatusAmber,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = micPermissionMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
              )
              TextButton(
                onClick = { audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
              ) {
                Text(
                  text = stringResource(R.string.allow_action),
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Approved Contact Cards (Adaptive: list on phones, 2-column grid on tablets)
        if (isWideScreen) {
          LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize().testTag("home_contacts_list"),
            contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            items(contacts, key = { it.id }) { contact ->
              QuickCallContactCard(
                contact = contact,
                videoEnabled = settings.videoEnabled,
                onAudioCall = { initiateCall(contact, video = false) },
                onVideoCall = { initiateCall(contact, video = true) },
              )
            }
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("home_contacts_list"),
            contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(contacts, key = { it.id }) { contact ->
              QuickCallContactCard(
                contact = contact,
                videoEnabled = settings.videoEnabled,
                onAudioCall = { initiateCall(contact, video = false) },
                onVideoCall = { initiateCall(contact, video = true) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun QuickCallContactCard(
  contact: AllowedContact,
  videoEnabled: Boolean,
  onAudioCall: () -> Unit,
  onVideoCall: () -> Unit,
) {
  val accentColor = accentColorFor(contact.accent)
  val cardInteraction = remember { MutableInteractionSource() }

  LiquidGlassCard(
    shape = RoundedCornerShape(24.dp),
    tintColor = accentColor.copy(alpha = 0.08f),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(24.dp))
        .clickable(
          interactionSource = cardInteraction,
          indication = ripple(bounded = true, color = Color.White),
          onClick = onAudioCall,
        )
        .testTag("contact_card_${contact.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Luminous Monogram Avatar
      Box(
        modifier =
          Modifier.size(54.dp)
            .clip(CircleShape)
            .background(
              Brush.linearGradient(
                colors = listOf(accentColor.copy(alpha = 0.34f), accentColor.copy(alpha = 0.14f))
              )
            )
            .border(
              width = 1.2.dp,
              brush =
                Brush.linearGradient(
                  colors = listOf(accentColor.copy(alpha = 0.78f), GlassBorderBright)
                ),
              shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = contact.initials,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          fontSize = if (contact.initials.length > 1) 17.sp else 20.sp,
          color = Color.White,
        )
      }

      Spacer(modifier = Modifier.width(14.dp))

      // Contact Name & Monospace Phone Number
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = contact.name,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          fontSize = 18.sp,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = contact.formattedNumber,
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.Normal,
          fontSize = 13.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Spacer(modifier = Modifier.width(10.dp))

      // Optional Video Call Button
      if (videoEnabled) {
        LiquidGlassCircleButton(
          onClick = onVideoCall,
          size = 48.dp,
          containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
          borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
          modifier = Modifier.testTag("video_call_contact_${contact.id}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Videocam,
            contentDescription = stringResource(R.string.video_call_contact_cd, contact.name),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
      }

      // Primary Emerald One-Tap Call Button
      LiquidGlassCircleButton(
        onClick = onAudioCall,
        size = 52.dp,
        containerColor = TertiaryEmerald,
        borderColor = GlassBorderBright,
        modifier = Modifier.testTag("call_contact_${contact.id}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Call,
          contentDescription = stringResource(R.string.call_contact_cd, contact.name),
          tint = Color.White,
          modifier = Modifier.size(24.dp),
        )
      }
    }
  }
}

@Composable
private fun HomeStatusIndicatorPill(
  username: String,
  registrationState: SipRegistrationState,
  onReconnectClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isOffline =
    registrationState is SipRegistrationState.Failed || registrationState is SipRegistrationState.Idle
  val (dotColor, statusText, displayUser) =
    when (registrationState) {
      is SipRegistrationState.Registered ->
        Triple(TertiaryEmerald, "Online", registrationState.username)
      SipRegistrationState.Connecting ->
        Triple(StatusAmber, "Connecting", username.ifBlank { "Account" })
      is SipRegistrationState.Failed,
      SipRegistrationState.Idle ->
        Triple(ErrorCrimson, "Offline • Tap to Retry", username.ifBlank { "Account" })
    }

  LiquidGlassCard(
    shape = CircleShape,
    modifier =
      modifier
        .clip(CircleShape)
        .then(if (isOffline) Modifier.clickable(onClick = onReconnectClick) else Modifier)
        .testTag("registration_status_pill"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(dotColor))
      Text(
        text = if (isOffline) statusText else "$statusText • $displayUser",
        style = MaterialTheme.typography.labelLarge,
        fontSize = 13.sp,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun HomeBalanceTopCard(
  settings: DialerSettings,
  isRefreshingBalance: Boolean,
  hasLiveBalanceApi: Boolean,
  onRefreshClick: () -> Unit,
  onEditClick: () -> Unit,
) {
  val amount = settings.balanceAmount
  val isLowBalance = amount != null && amount < 10.0
  val accentColor =
    when {
      isLowBalance -> StatusAmber
      amount != null -> TertiaryEmerald
      else -> MaterialTheme.colorScheme.primary
    }
  val isLiveSource = settings.balanceSource == "API" || settings.balanceSource == "SIP"
  val isTrackedSource = settings.balanceSource == "MANUAL" && settings.callRatePerMinute > 0.0
  val cardInteraction = remember { MutableInteractionSource() }

  LiquidGlassCard(
    shape = RoundedCornerShape(22.dp),
    tintColor = accentColor.copy(alpha = 0.12f),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .clickable(
          interactionSource = cardInteraction,
          indication = ripple(bounded = true, color = Color.White),
          onClick = onEditClick,
        )
        .testTag("home_balance_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Glowing Wallet Emblem
      Box(
        modifier =
          Modifier.size(42.dp)
            .clip(CircleShape)
            .background(
              Brush.linearGradient(
                colors = listOf(accentColor.copy(alpha = 0.34f), accentColor.copy(alpha = 0.12f))
              )
            )
            .border(
              width = 1.dp,
              color = accentColor.copy(alpha = 0.65f),
              shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          painter = painterResource(R.drawable.ic_balance_wallet),
          contentDescription = stringResource(R.string.balance_label),
          tint = accentColor,
          modifier = Modifier.size(20.dp),
        )
      }

      Spacer(modifier = Modifier.width(12.dp))

      // Balance Label + Value + Optional Remaining Minutes
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = stringResource(R.string.balance_label),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (isLiveSource || isTrackedSource) {
            Box(
              modifier =
                Modifier.clip(CircleShape)
                  .background(accentColor.copy(alpha = 0.18f))
                  .border(0.8.dp, accentColor.copy(alpha = 0.45f), CircleShape)
                  .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
              Text(
                text =
                  if (isLiveSource) stringResource(R.string.balance_live_badge)
                  else stringResource(R.string.balance_tracked_badge),
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                color = accentColor,
              )
            }
          }
        }

        if (amount != null) {
          Text(
            text = BalanceParser.formatBalance(amount, settings.balanceCurrency),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("home_balance_value"),
          )
          if (settings.callRatePerMinute > 0.0) {
            val estMinutes = floor((amount / settings.callRatePerMinute).coerceAtLeast(0.0)).toInt()
            val rateFormatted =
              BalanceParser.formatBalance(settings.callRatePerMinute, settings.balanceCurrency)
            Text(
              text = "~$estMinutes min • $rateFormatted/min",
              fontFamily = JetBrainsMonoFamily,
              fontSize = 11.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        } else {
          Text(
            text =
              if (isRefreshingBalance) "Syncing..."
              else stringResource(R.string.balance_not_set),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("home_balance_value"),
          )
        }
      }

      if (hasLiveBalanceApi) {
        IconButton(
          onClick = onRefreshClick,
          enabled = !isRefreshingBalance,
          modifier = Modifier.testTag("home_balance_refresh_button"),
        ) {
          if (isRefreshingBalance) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = accentColor,
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = stringResource(R.string.balance_refresh_cd),
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      IconButton(
        onClick = onEditClick,
        modifier = Modifier.testTag("home_balance_edit_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Edit,
          contentDescription = stringResource(R.string.balance_edit_cd),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(19.dp),
        )
      }
    }
  }
}

private fun accentColorFor(accent: ContactAccent): Color =
  when (accent) {
    ContactAccent.AMBER -> AccentAmber
    ContactAccent.ROSE -> AccentRose
    ContactAccent.CYAN -> AccentCyan
    ContactAccent.EMERALD -> AccentEmerald
    ContactAccent.INDIGO -> AccentIndigo
    ContactAccent.VIOLET -> AccentViolet
    ContactAccent.TEAL -> AccentTeal
  }
