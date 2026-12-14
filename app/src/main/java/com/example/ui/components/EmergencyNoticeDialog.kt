package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.DeepMidnightCenter
import com.example.ui.theme.DeepMidnightTop
import com.example.ui.theme.GlassBorderBright
import com.example.ui.theme.GlassBorderSoft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAmber

@Composable
fun EmergencyNoticeDialog(
  onConfirm: () -> Unit,
) {
  val haptics = LocalHapticFeedback.current

  Dialog(
    onDismissRequest = {},
    properties =
      DialogProperties(
        dismissOnBackPress = false,
        dismissOnClickOutside = false,
        usePlatformDefaultWidth = false,
      ),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 24.dp)
          .widthIn(max = 400.dp)
          .clip(RoundedCornerShape(30.dp))
          .background(
            Brush.verticalGradient(
              colors = listOf(DeepMidnightCenter, DeepMidnightTop)
            )
          )
          .border(
            width = 1.dp,
            brush =
              Brush.linearGradient(
                colors = listOf(StatusAmber.copy(alpha = 0.65f), GlassBorderBright, GlassBorderSoft)
              ),
            shape = RoundedCornerShape(30.dp),
          )
          .testTag("emergency_notice_dialog"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        // Luminous Amber Emblem
        Box(
          modifier =
            Modifier.size(72.dp)
              .clip(CircleShape)
              .background(
                Brush.radialGradient(
                  colors = listOf(StatusAmber.copy(alpha = 0.34f), StatusAmber.copy(alpha = 0.08f))
                )
              )
              .border(
                width = 1.2.dp,
                color = StatusAmber.copy(alpha = 0.72f),
                shape = CircleShape,
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Warning,
            contentDescription = stringResource(R.string.emergency_notice_title),
            tint = StatusAmber,
            modifier = Modifier.size(34.dp),
          )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Pill Badge
        Box(
          modifier =
            Modifier.clip(CircleShape)
              .background(StatusAmber.copy(alpha = 0.16f))
              .border(1.dp, StatusAmber.copy(alpha = 0.35f), CircleShape)
              .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
          Text(
            text = stringResource(R.string.emergency_notice_badge),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 1.sp,
            color = StatusAmber,
          )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
          text = stringResource(R.string.emergency_notice_title),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onBackground,
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
          text = stringResource(R.string.emergency_notice_message),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          lineHeight = 22.sp,
        )

        Spacer(modifier = Modifier.height(22.dp))

        Button(
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onConfirm()
          },
          shape = RoundedCornerShape(18.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = StatusAmber,
              contentColor = Color.Black,
            ),
          modifier =
            Modifier.fillMaxWidth()
              .height(52.dp)
              .testTag("emergency_notice_confirm_button"),
        ) {
          Text(
            text = stringResource(R.string.emergency_notice_confirm),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }

        Spacer(modifier = Modifier.height(16.dp))

        HorizontalDivider(color = GlassBorderSoft)

        Spacer(modifier = Modifier.height(10.dp))

        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.app_info_credit_label),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "•",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = stringResource(R.string.app_info_credit_name),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}
