package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AllowedContacts
import com.example.data.DeviceContactsLoader
import com.example.data.db.CallHistoryEntity
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PrimaryContainerGlass
import com.example.ui.theme.TertiaryEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class CallHistoryGroup(
  val key: String,
  val dialTarget: String,
  val displayName: String,
  val isAllowedTarget: Boolean,
  val latestEntry: CallHistoryEntity,
  val entries: List<CallHistoryEntity>,
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
  history: List<CallHistoryEntity>,
  availableTags: Set<String>,
  onCallNumber: (String) -> Unit,
  onSaveNotesAndTags: (Long, String, Set<String>) -> Unit,
  onAddCustomTag: (String) -> Unit,
  onDeleteGroup: (List<Long>) -> Unit,
  onOpenRecordings: () -> Unit,
) {
  var selectedGroupKey by remember { mutableStateOf<String?>(null) }
  var editingEntry by remember { mutableStateOf<CallHistoryEntity?>(null) }

  val groupedHistory =
    remember(history) {
      val buckets = linkedMapOf<String, MutableList<CallHistoryEntity>>()
      history.forEach { entry ->
        val approved = AllowedContacts.findByNumber(entry.remoteNumber)
        val normalized =
          approved?.phoneNumber
            ?: DeviceContactsLoader.normalizeNumberForComparison(entry.remoteNumber)
              .ifBlank { entry.remoteNumber.trim() }
        buckets.getOrPut(normalized) { mutableListOf() }.add(entry)
      }

      buckets.entries.map { (key, entries) ->
        val sortedEntries = entries.sortedByDescending { it.timestampMs }
        val latest = sortedEntries.first()
        val approved = AllowedContacts.findByNumber(latest.remoteNumber)
        val dialTarget =
          approved?.phoneNumber ?: extractDialableTarget(latest.remoteNumber).ifBlank { key }
        val resolvedName =
          approved?.name
            ?: sortedEntries.firstNotNullOfOrNull { it.remoteName.takeIf { n -> n.isNotBlank() } }
              .orEmpty()
        CallHistoryGroup(
          key = key,
          dialTarget = dialTarget,
          displayName = resolvedName,
          isAllowedTarget = approved != null,
          latestEntry = latest,
          entries = sortedEntries,
        )
      }
    }

  val selectedGroup =
    remember(selectedGroupKey, groupedHistory) {
      selectedGroupKey?.let { key -> groupedHistory.firstOrNull { it.key == key } }
    }

  BackHandler(enabled = selectedGroup != null) { selectedGroupKey = null }

  LiquidGlassBackground {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Recents",
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        TextButton(
          onClick = onOpenRecordings,
          modifier = Modifier.testTag("history_recordings_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = "Open Recordings",
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text("Recordings")
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      if (groupedHistory.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.History,
              contentDescription = "No calls yet",
              tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
              modifier = Modifier.size(54.dp),
            )
            Text(
              text = "No call history yet",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = 16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(groupedHistory, key = { it.key }) { group ->
            val latest = group.latestEntry
            val (icon, iconTint) = directionIconAndTint(latest.direction)
            val dateText =
              remember(latest.timestampMs) {
                SimpleDateFormat("MMM dd • hh:mm a", Locale.US)
                  .format(Date(latest.timestampMs))
              }
            val durText = remember(latest.durationSeconds) { formatCallDuration(latest.durationSeconds) }
            val titleText = group.displayName.ifBlank { group.dialTarget }

            LiquidGlassCard(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(22.dp))
                  .clickable { selectedGroupKey = group.key }
                  .testTag("history_group_${group.key}"),
              shape = RoundedCornerShape(22.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = icon,
                  contentDescription = latest.direction,
                  tint = iconTint,
                  modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text(
                      text = titleText,
                      style = MaterialTheme.typography.titleMedium,
                      color =
                        if (latest.direction == "MISSED") ErrorCrimson
                        else MaterialTheme.colorScheme.onBackground,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f, fill = false),
                    )
                    if (group.entries.size > 1) {
                      Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                        shape = CircleShape,
                      ) {
                        Text(
                          text = "(${group.entries.size})",
                          fontFamily = JetBrainsMonoFamily,
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                      }
                    }
                  }
                  if (group.displayName.isNotBlank()) {
                    Text(
                      text = group.dialTarget,
                      fontFamily = JetBrainsMonoFamily,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Text(
                    text = "$dateText • $durText",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (group.isAllowedTarget) {
                  IconButton(
                    onClick = { onCallNumber(group.dialTarget) },
                    modifier = Modifier.testTag("history_call_${group.key}"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Call,
                      contentDescription = "Call ${group.displayName.ifBlank { group.dialTarget }}",
                      tint = TertiaryEmerald,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  // Google Dialer-style detail sheet showing all calls for the selected number
  selectedGroup?.let { group ->
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { selectedGroupKey = null },
      sheetState = sheetState,
      containerColor = PrimaryContainerGlass,
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = group.displayName.ifBlank { group.dialTarget },
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onBackground,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = group.dialTarget,
              fontFamily = JetBrainsMonoFamily,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(
              onClick = {
                onDeleteGroup(group.entries.map { it.id })
                selectedGroupKey = null
              }
            ) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Clear history for ${group.dialTarget}",
                tint = ErrorCrimson,
              )
            }
            if (group.isAllowedTarget) {
              Button(
                onClick = {
                  selectedGroupKey = null
                  onCallNumber(group.dialTarget)
                },
                colors = ButtonDefaults.buttonColors(containerColor = TertiaryEmerald),
                shape = CircleShape,
              ) {
                Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Call", color = Color.White)
              }
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))

        Text(
          text = "Call History (${group.entries.size})",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )

        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(group.entries, key = { it.id }) { entry ->
            val (icon, iconTint) = directionIconAndTint(entry.direction)
            val directionLabel =
              when (entry.direction) {
                "MISSED" -> "Missed call"
                "INCOMING" -> "Incoming call"
                else -> "Outgoing call"
              }
            val fullDate =
              remember(entry.timestampMs) {
                SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.US)
                  .format(Date(entry.timestampMs))
              }
            val durText =
              remember(entry.durationSeconds) {
                if (entry.durationSeconds > 0L) formatCallDuration(entry.durationSeconds)
                else "00:00"
              }
            val tagsList =
              remember(entry.tags) {
                entry.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }
              }

            LiquidGlassCard(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(18.dp),
            ) {
              Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = icon,
                    contentDescription = directionLabel,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                  )
                  Spacer(Modifier.width(10.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = directionLabel,
                      style = MaterialTheme.typography.titleSmall,
                      color =
                        if (entry.direction == "MISSED") ErrorCrimson
                        else MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                      text = "$fullDate • $durText",
                      fontFamily = JetBrainsMonoFamily,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  if (!entry.recordingFilePath.isNullOrBlank()) {
                    IconButton(
                      onClick = {
                        selectedGroupKey = null
                        onOpenRecordings()
                      }
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Recorded call",
                        tint = MaterialTheme.colorScheme.primary,
                      )
                    }
                  }
                  IconButton(onClick = { editingEntry = entry }) {
                    Icon(
                      imageVector = Icons.Rounded.EditNote,
                      contentDescription = "Edit call notes",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }

                if (entry.notes.isNotBlank()) {
                  Spacer(Modifier.height(6.dp))
                  Text(
                    text = entry.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                  )
                }

                if (tagsList.isNotEmpty()) {
                  Spacer(Modifier.height(6.dp))
                  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tagsList.forEach { tag ->
                      AssistChip(onClick = { editingEntry = entry }, label = { Text(tag) })
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  editingEntry?.let { entry ->
    var draftNotes by remember(entry.id) { mutableStateOf(entry.notes) }
    var draftTags by remember(entry.id) {
      mutableStateOf(
        entry.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
      )
    }

    CallNotesDialog(
      notes = draftNotes,
      selectedTags = draftTags,
      availableTags = availableTags,
      onNotesChange = { draftNotes = it },
      onToggleTag = { tag ->
        draftTags = if (tag in draftTags) draftTags - tag else draftTags + tag
      },
      onAddCustomTag = { newTag ->
        onAddCustomTag(newTag)
        draftTags = draftTags + newTag.trim()
      },
      onDismiss = {
        onSaveNotesAndTags(entry.id, draftNotes, draftTags)
        editingEntry = null
      },
    )
  }
}

private fun directionIconAndTint(direction: String) =
  when (direction) {
    "MISSED" -> Icons.AutoMirrored.Rounded.CallMissed to ErrorCrimson
    "INCOMING" -> Icons.AutoMirrored.Rounded.CallReceived to TertiaryEmerald
    else -> Icons.AutoMirrored.Rounded.CallMade to Color(0xFF4BA3FF)
  }

private fun formatCallDuration(durationSeconds: Long): String =
  String.format(Locale.US, "%02d:%02d", durationSeconds / 60L, durationSeconds % 60L)

private fun extractDialableTarget(raw: String): String {
  val trimmed = raw.trim()
  val insideParens =
    Regex("\\(([^)]+)\\)\\s*$").find(trimmed)?.groupValues?.getOrNull(1)?.trim()
  return (insideParens ?: trimmed)
    .removePrefix("sip:")
    .removePrefix("SIP:")
    .substringBefore('@')
    .trim()
}
