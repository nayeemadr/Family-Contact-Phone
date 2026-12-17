package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.BalanceParser
import com.example.data.DialerSettings
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.GlassBorderSoft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TertiaryEmerald

@Composable
fun SettingsScreen(
  settings: DialerSettings,
  hasLiveBalanceApi: Boolean,
  onOpenBalanceDialog: () -> Unit,
  onRefreshBalance: () -> Unit,
  onToggleHideCallerId: (Boolean) -> Unit,
  onToggleVideo: (Boolean) -> Unit,
  onToggleAutoRecord: (Boolean) -> Unit,
  onOpenRecordings: () -> Unit,
) {
  LiquidGlassBackground {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = "Settings",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )

      // Account Balance Card
      LiquidGlassCard(
        modifier = Modifier.fillMaxWidth().testTag("settings_balance_card"),
        shape = RoundedCornerShape(22.dp),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                painter = painterResource(R.drawable.ic_balance_wallet),
                contentDescription = stringResource(R.string.balance_settings_title),
                tint = TertiaryEmerald,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = stringResource(R.string.balance_settings_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Text(
              text =
                settings.balanceAmount?.let {
                  BalanceParser.formatBalance(it, settings.balanceCurrency)
                } ?: "Not set",
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.Bold,
              style = MaterialTheme.typography.titleMedium,
              color =
                if (settings.balanceAmount != null) TertiaryEmerald
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenBalanceDialog)
                .padding(vertical = 10.dp)
                .testTag("settings_manage_balance_row"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.Edit,
              contentDescription = stringResource(R.string.balance_edit_cd),
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
              text = stringResource(R.string.balance_settings_manage),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
          if (hasLiveBalanceApi) {
            HorizontalDivider(color = GlassBorderSoft)
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .clickable(onClick = onRefreshBalance)
                  .padding(vertical = 10.dp)
                  .testTag("settings_sync_balance_row"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.balance_refresh_cd),
                tint = TertiaryEmerald,
                modifier = Modifier.size(20.dp),
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = stringResource(R.string.balance_sync_now_action),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
              )
            }
          }
        }
      }

      // Call Recording (Prominent Auto Call Record option)
      val folderPathHint =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "Recordings/Sip Cell"
        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "Music/Sip Cell"
        else "App Recordings"
      LiquidGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Auto Call Record",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          SettingToggleRow(
            title = "Auto Call Record",
            subtitle = "Automatically record all calls & save inside $folderPathHint",
            checked = settings.autoRecordAllCalls,
            onCheckedChange = onToggleAutoRecord,
            switchTestTag = "auto_record_switch",
          )
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenRecordings)
                .padding(vertical = 8.dp)
                .testTag("manage_recordings_row"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.GraphicEq,
              contentDescription = "Open Recordings",
              tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(10.dp))
            Text(
              text = "Manage Call Recordings",
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
        }
      }

      // Calling & Privacy
      LiquidGlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Calling & Privacy",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          SettingToggleRow(
            title = "Hide My Caller ID Always",
            subtitle = "Send Privacy: id on outgoing SIP calls",
            checked = settings.hideCallerIdAlways,
            onCheckedChange = onToggleHideCallerId,
            switchTestTag = "hide_caller_id_switch",
          )
          SettingToggleRow(
            title = "Enable Video Calls",
            subtitle = "Show Video Call button on Home cards and In-Call controls",
            checked = settings.videoEnabled,
            onCheckedChange = onToggleVideo,
            switchTestTag = "enable_video_switch",
          )
        }
      }

      // App Info & Credit
      LiquidGlassCard(
        modifier = Modifier.fillMaxWidth().testTag("app_info_card"),
        shape = RoundedCornerShape(22.dp),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Info,
              contentDescription = stringResource(R.string.app_info_section_title),
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = stringResource(R.string.app_info_section_title),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.app_info_credit_label),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = stringResource(R.string.app_info_credit_name),
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onBackground,
              modifier = Modifier.testTag("app_info_credit_value"),
            )
          }
          HorizontalDivider(color = GlassBorderSoft)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.app_info_version_label),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "v${BuildConfig.VERSION_NAME}",
              fontFamily = JetBrainsMonoFamily,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@Composable
private fun SettingToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  switchTestTag: String? = null,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier,
    )
  }
}
