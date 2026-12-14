package com.example.ui.screens

import android.content.Intent
import android.media.MediaPlayer
import android.os.Build
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.db.RecordingEntity
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PrimaryContainerGlass
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun RecordingsScreen(
  recordings: List<RecordingEntity>,
  onDeleteRecording: (RecordingEntity) -> Unit,
  onDeleteAll: () -> Unit,
  onErrorMessage: (String) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  var confirmDeleteAll by remember { mutableStateOf(false) }

  var playingId by remember { mutableLongStateOf(-1L) }
  var isPlaying by remember { mutableStateOf(false) }
  var currentPosMs by remember { mutableIntStateOf(0) }
  var totalDurationMs by remember { mutableIntStateOf(1) }

  val mediaPlayer = remember { MediaPlayer() }

  DisposableEffect(Unit) {
    onDispose {
      try {
        if (mediaPlayer.isPlaying) mediaPlayer.stop()
        mediaPlayer.release()
      } catch (_: Exception) {
        // Ignore cleanup errors
      }
    }
  }

  LaunchedEffect(playingId, isPlaying) {
    while (playingId != -1L && isPlaying) {
      try {
        if (mediaPlayer.isPlaying) {
          currentPosMs = mediaPlayer.currentPosition
        } else {
          isPlaying = false
        }
      } catch (_: Exception) {
        isPlaying = false
      }
      delay(250L)
    }
  }

  fun togglePlay(rec: RecordingEntity) {
    try {
      val file = File(rec.filePath)
      if (!file.exists()) {
        onErrorMessage("Recording file not found on storage")
        return
      }
      if (playingId == rec.id) {
        if (mediaPlayer.isPlaying) {
          mediaPlayer.pause()
          isPlaying = false
        } else {
          mediaPlayer.start()
          isPlaying = true
        }
      } else {
        mediaPlayer.reset()
        mediaPlayer.setDataSource(rec.filePath)
        mediaPlayer.setOnCompletionListener {
          isPlaying = false
          currentPosMs = 0
        }
        mediaPlayer.prepare()
        totalDurationMs = mediaPlayer.duration.coerceAtLeast(1)
        currentPosMs = 0
        mediaPlayer.start()
        playingId = rec.id
        isPlaying = true
      }
    } catch (e: Exception) {
      onErrorMessage("Cannot play recording: ${e.localizedMessage ?: "Unsupported file"}")
      isPlaying = false
    }
  }

  fun shareRecording(rec: RecordingEntity) {
    try {
      val file = File(rec.filePath)
      if (!file.exists()) {
        onErrorMessage("Recording file is missing")
        return
      }
      val uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val shareIntent =
        Intent(Intent.ACTION_SEND).apply {
          type = "audio/*"
          putExtra(Intent.EXTRA_STREAM, uri)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      context.startActivity(Intent.createChooser(shareIntent, "Share Call Recording"))
    } catch (e: Exception) {
      onErrorMessage("Share failed: ${e.localizedMessage ?: "Unable to share"}")
    }
  }

  LiquidGlassBackground {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("recordings_back_button")) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back",
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
          Text(
            text = "Recordings",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
        }

        if (recordings.isNotEmpty()) {
          IconButton(
            onClick = { confirmDeleteAll = true },
            modifier = Modifier.testTag("delete_all_recordings_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteSweep,
              contentDescription = "Delete All Recordings",
              tint = ErrorCrimson,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
      ) {
        val storageNote =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            "Saved in File Manager → Recordings/Sip Cell (and in-app storage)."
          } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "Saved in File Manager → Music/Sip Cell (and in-app storage)."
          } else {
            "Saved privately in app storage — tap Share to export any recording."
          }
        Text(
          text = storageNote,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      if (recordings.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.GraphicEq,
              contentDescription = "No recordings",
              tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
              modifier = Modifier.size(56.dp),
            )
            Text(
              text = "No call recordings yet",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "Tap Record during any call or enable Auto-record in Settings.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(recordings, key = { it.id }) { rec ->
            val active = playingId == rec.id
            val dateText =
              remember(rec.timestampMs) {
                SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.US)
                  .format(Date(rec.timestampMs))
              }
            val durText =
              remember(rec.durationSeconds) {
                String.format(
                  Locale.US,
                  "%02d:%02d",
                  rec.durationSeconds / 60L,
                  rec.durationSeconds % 60L,
                )
              }

            val fileName = remember(rec.filePath) { File(rec.filePath).name }
            val sizeText =
              remember(rec.fileSizeBytes) {
                Formatter.formatShortFileSize(context, rec.fileSizeBytes)
              }

            LiquidGlassCard(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(22.dp),
            ) {
              Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = rec.displayName.ifBlank { rec.phoneNumber },
                      style = MaterialTheme.typography.titleMedium,
                      color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                      text = "$dateText • $durText • $sizeText",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                      text = fileName,
                      fontFamily = JetBrainsMonoFamily,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    )
                  }

                  Row {
                    IconButton(onClick = { togglePlay(rec) }) {
                      Icon(
                        imageVector =
                          if (active && isPlaying) Icons.Rounded.Pause
                          else Icons.Rounded.PlayArrow,
                        contentDescription = if (active && isPlaying) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.primary,
                      )
                    }
                    IconButton(onClick = { shareRecording(rec) }) {
                      Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share recording",
                        tint = MaterialTheme.colorScheme.onBackground,
                      )
                    }
                    IconButton(
                      onClick = {
                        if (active) {
                          try {
                            mediaPlayer.reset()
                          } catch (_: Exception) {}
                          playingId = -1L
                          isPlaying = false
                        }
                        onDeleteRecording(rec)
                      }
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete recording",
                        tint = ErrorCrimson,
                      )
                    }
                  }
                }

                if (active) {
                  Slider(
                    value = currentPosMs.toFloat().coerceIn(0f, totalDurationMs.toFloat()),
                    onValueChange = { newPos ->
                      currentPosMs = newPos.toInt()
                      try {
                        mediaPlayer.seekTo(currentPosMs)
                      } catch (_: Exception) {}
                    },
                    valueRange = 0f..totalDurationMs.toFloat(),
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (confirmDeleteAll) {
    AlertDialog(
      onDismissRequest = { confirmDeleteAll = false },
      containerColor = PrimaryContainerGlass,
      title = { Text("Delete All Recordings?") },
      text = { Text("All saved call recording files will be permanently removed.") },
      confirmButton = {
        Button(
          onClick = {
            try {
              mediaPlayer.reset()
            } catch (_: Exception) {}
            playingId = -1L
            isPlaying = false
            onDeleteAll()
            confirmDeleteAll = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
        ) {
          Text("Delete All")
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmDeleteAll = false }) { Text("Cancel") }
      },
    )
  }
}
