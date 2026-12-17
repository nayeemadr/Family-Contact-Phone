package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.DialerSettings
import com.example.ui.theme.DeepMidnightCenter
import com.example.ui.theme.DeepMidnightTop
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GlassBorderBright
import com.example.ui.theme.GlassBorderSoft
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TertiaryEmerald
import java.util.Locale

private val CURRENCY_OPTIONS = listOf("৳", "$", "€", "£")

@Composable
fun BalanceEditDialog(
  settings: DialerSettings,
  hasLiveBalanceApi: Boolean,
  isRefreshingBalance: Boolean,
  onSyncLiveNow: () -> Unit,
  onSave: (amount: Double, currency: String, ratePerMinute: Double) -> Unit,
  onDismiss: () -> Unit,
) {
  var amountText by
    remember(settings.balanceAmount) {
      mutableStateOf(
        settings.balanceAmount?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()
      )
    }
  var rateText by
    remember(settings.callRatePerMinute) {
      mutableStateOf(
        if (settings.callRatePerMinute > 0.0) {
          String.format(Locale.US, "%.2f", settings.callRatePerMinute)
        } else {
          ""
        }
      )
    }
  var selectedCurrency by
    remember(settings.balanceCurrency) {
      mutableStateOf(
        if (settings.balanceCurrency in CURRENCY_OPTIONS) settings.balanceCurrency else "৳"
      )
    }
  var validationError by remember { mutableStateOf<String?>(null) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 24.dp)
          .widthIn(max = 420.dp)
          .clip(RoundedCornerShape(30.dp))
          .background(
            Brush.verticalGradient(colors = listOf(DeepMidnightCenter, DeepMidnightTop))
          )
          .border(
            width = 1.dp,
            brush =
              Brush.linearGradient(
                colors =
                  listOf(
                    TertiaryEmerald.copy(alpha = 0.65f),
                    GlassBorderBright,
                    GlassBorderSoft,
                  )
              ),
            shape = RoundedCornerShape(30.dp),
          )
          .testTag("balance_edit_dialog"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        // Luminous Emerald Wallet Emblem
        Box(
          modifier =
            Modifier.size(62.dp)
              .clip(CircleShape)
              .background(
                Brush.radialGradient(
                  colors =
                    listOf(
                      TertiaryEmerald.copy(alpha = 0.34f),
                      TertiaryEmerald.copy(alpha = 0.08f),
                    )
                )
              )
              .border(
                width = 1.2.dp,
                color = TertiaryEmerald.copy(alpha = 0.72f),
                shape = CircleShape,
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_balance_wallet),
            contentDescription = stringResource(R.string.balance_dialog_title),
            tint = TertiaryEmerald,
            modifier = Modifier.size(30.dp),
          )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
          text = stringResource(R.string.balance_dialog_title),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onBackground,
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
          text = stringResource(R.string.balance_dialog_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          lineHeight = 18.sp,
        )

        if (hasLiveBalanceApi) {
          Spacer(modifier = Modifier.height(14.dp))
          OutlinedButton(
            onClick = onSyncLiveNow,
            enabled = !isRefreshingBalance,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("balance_sync_now_button"),
          ) {
            if (isRefreshingBalance) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            }
            Spacer(modifier = Modifier.size(8.dp))
            Text(text = stringResource(R.string.balance_sync_now_action))
          }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Currency Selector Row
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = stringResource(R.string.balance_currency_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            CURRENCY_OPTIONS.forEach { symbol ->
              val isSelected = selectedCurrency == symbol
              Box(
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                      if (isSelected) TertiaryEmerald.copy(alpha = 0.24f) else GlassSurface
                    )
                    .border(
                      width = 1.dp,
                      color =
                        if (isSelected) TertiaryEmerald.copy(alpha = 0.85f) else GlassBorderSoft,
                      shape = RoundedCornerShape(14.dp),
                    )
                    .clickable { selectedCurrency = symbol }
                    .testTag("balance_currency_$symbol"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = symbol,
                  fontFamily = JetBrainsMonoFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 16.sp,
                  color =
                    if (isSelected) TertiaryEmerald else MaterialTheme.colorScheme.onBackground,
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
          value = amountText,
          onValueChange = { next ->
            amountText = next
            validationError = null
          },
          label = { Text(stringResource(R.string.balance_amount_label)) },
          prefix = {
            Text(
              text = "$selectedCurrency ",
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.Bold,
              color = TertiaryEmerald,
            )
          },
          placeholder = { Text("0.00") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          shape = RoundedCornerShape(16.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = TertiaryEmerald,
              unfocusedBorderColor = GlassBorderBright,
              focusedLabelColor = TertiaryEmerald,
            ),
          modifier = Modifier.fillMaxWidth().testTag("balance_amount_input"),
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
          value = rateText,
          onValueChange = { next ->
            rateText = next
            validationError = null
          },
          label = { Text(stringResource(R.string.balance_rate_label)) },
          prefix = {
            Text(
              text = "$selectedCurrency ",
              fontFamily = JetBrainsMonoFamily,
              color = MaterialTheme.colorScheme.primary,
            )
          },
          placeholder = { Text("0.40") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          shape = RoundedCornerShape(16.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = MaterialTheme.colorScheme.primary,
              unfocusedBorderColor = GlassBorderSoft,
            ),
          modifier = Modifier.fillMaxWidth().testTag("balance_rate_input"),
        )

        if (validationError != null) {
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = validationError.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = ErrorCrimson,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(
            onClick = onDismiss,
            modifier = Modifier.weight(1f).height(48.dp).testTag("balance_cancel_button"),
          ) {
            Text(
              text = stringResource(R.string.balance_cancel_action),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Button(
            onClick = {
              val parsedAmount = amountText.trim().replace(",", "").toDoubleOrNull()
              if (parsedAmount == null || parsedAmount < 0.0) {
                validationError = "Please enter a valid balance amount."
                return@Button
              }
              val cleanRate = rateText.trim().replace(",", "")
              val parsedRate =
                if (cleanRate.isEmpty()) 0.0
                else cleanRate.toDoubleOrNull()
              if (parsedRate == null || parsedRate < 0.0) {
                validationError = "Please enter a valid per-minute rate."
                return@Button
              }
              onSave(parsedAmount, selectedCurrency, parsedRate)
              onDismiss()
            },
            shape = RoundedCornerShape(16.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = TertiaryEmerald,
                contentColor = Color.Black,
              ),
            modifier = Modifier.weight(1.4f).height(48.dp).testTag("balance_save_button"),
          ) {
            Text(
              text = stringResource(R.string.balance_save_action),
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}
