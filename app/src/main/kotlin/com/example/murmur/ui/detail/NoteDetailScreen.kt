package com.example.murmur.ui.detail

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.murmur.AppContainer
import com.example.murmur.data.backup.BackupManager
import com.example.murmur.domain.model.Note
import com.example.murmur.domain.model.WordTimestamp
import com.example.murmur.domain.structuring.VoiceStructurer
import com.example.murmur.ui.components.MurmurIcons
import com.example.murmur.ui.components.formatElapsed
import com.example.murmur.ui.stream.shareText
import com.example.murmur.ui.theme.Mint
import com.example.murmur.ui.theme.MintSoft
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteDetailScreen(
  noteId: String,
  container: AppContainer,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val noteState by container.noteRepository.observeNote(noteId).collectAsState(initial = null)
  val playback by container.audioPlayer.state.collectAsState()

  val note = noteState
  var isEditingBody by remember { mutableStateOf(false) }
  var isEditingTitle by remember { mutableStateOf(false) }
  var showWhatChanged by remember { mutableStateOf(false) }
  var showReminderSheet by remember { mutableStateOf(false) }
  var draftTitle by remember(note?.id, note?.title) { mutableStateOf(note?.title.orEmpty()) }
  var draftBody by remember(note?.id, note?.displayContent) { mutableStateOf(note?.displayContent.orEmpty()) }

  val notificationLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) { _ ->
    scope.launch { container.settingsRepository.markNotificationPermissionAsked() }
  }

  DisposableEffect(noteId) {
    onDispose {
      if (playback.playingNoteId == noteId) {
        container.audioPlayer.stop()
      }
    }
  }

  if (note == null) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      Text("Loading note…", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    return
  }

  fun commitBodyEdit(newBody: String) {
    val updated = if (note.isCleanViewPreferred) {
      note.copy(cleanContent = newBody)
    } else {
      note.copy(rawTranscript = newBody)
    }
    scope.launch { container.noteRepository.saveNote(updated) }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 8.dp, vertical = 6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = onBack) {
            Icon(MurmurIcons.ArrowBack, contentDescription = "Back")
          }
          Spacer(Modifier.weight(1f))

          if (note.rawTranscript.isNotBlank() && note.rawTranscript != note.cleanContent) {
            SingleChoiceSegmentedButtonRow {
              SegmentedButton(
                selected = note.isCleanViewPreferred,
                onClick = {
                  scope.launch {
                    container.noteRepository.saveNote(note.copy(isCleanViewPreferred = true))
                  }
                },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                label = { Text("Clean", style = MaterialTheme.typography.labelMedium) },
              )
              SegmentedButton(
                selected = !note.isCleanViewPreferred,
                onClick = {
                  scope.launch {
                    container.noteRepository.saveNote(note.copy(isCleanViewPreferred = false))
                  }
                },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                label = { Text("Raw", style = MaterialTheme.typography.labelMedium) },
              )
            }
          }

          IconButton(
            onClick = {
              scope.launch { container.noteRepository.saveNote(note.copy(isPinned = !note.isPinned)) }
            },
          ) {
            Icon(
              imageVector = MurmurIcons.Pin,
              contentDescription = "Pin note",
              tint = if (note.isPinned) Mint else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          IconButton(
            onClick = { shareText(context, BackupManager.noteToMarkdown(note), note.title) },
          ) {
            Icon(MurmurIcons.Share, contentDescription = "Share as Markdown")
          }

          IconButton(
            onClick = {
              scope.launch {
                container.noteRepository.deleteNote(note.id)
                onBack()
              }
            },
          ) {
            Icon(MurmurIcons.Delete, contentDescription = "Delete note")
          }
        }
      }
    },
    bottomBar = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .imePadding()
          .navigationBarsPadding(),
      ) {
        // Minimal formatting toolbar above keyboard when editing
        AnimatedVisibility(visible = isEditingBody) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = {
                  draftBody += "**bold**"
                  commitBodyEdit(draftBody)
                }) {
                  Text("B", fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = {
                  val prefix = if (draftBody.isEmpty() || draftBody.endsWith("\n")) "- " else "\n- "
                  draftBody += prefix
                  commitBodyEdit(draftBody)
                }) {
                  Icon(MurmurIcons.BulletList, contentDescription = "Bullet")
                }
                IconButton(onClick = {
                  val prefix = if (draftBody.isEmpty() || draftBody.endsWith("\n")) "- [ ] " else "\n- [ ] "
                  draftBody += prefix
                  commitBodyEdit(draftBody)
                }) {
                  Icon(MurmurIcons.CheckboxIcon, contentDescription = "Checkbox")
                }
              }
              TextButton(onClick = {
                commitBodyEdit(draftBody)
                isEditingBody = false
              }) {
                Text("Done", color = Mint)
              }
            }
          }
        }

        // Floating audio play bar when audio is attached
        if (note.hasAudio && note.audioFilePath != null) {
          val isThisPlaying = playback.playingNoteId == note.id && playback.isPlaying
          val posMs = if (playback.playingNoteId == note.id) playback.positionMs else 0L
          val durMs = if (playback.playingNoteId == note.id && playback.durationMs > 0L) playback.durationMs else note.audioDurationMs.coerceAtLeast(1L)

          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 10.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              FilledTonalIconButton(
                onClick = { container.audioPlayer.playOrToggle(note.id, note.audioFilePath) },
                modifier = Modifier.size(40.dp),
              ) {
                Icon(
                  imageVector = if (isThisPlaying) MurmurIcons.Pause else MurmurIcons.Play,
                  contentDescription = if (isThisPlaying) "Pause audio" else "Play audio",
                )
              }

              Slider(
                value = (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f),
                onValueChange = { fraction ->
                  container.audioPlayer.seekTo((fraction * durMs).toLong())
                },
                modifier = Modifier.weight(1f),
              )

              Text(
                text = "${formatElapsed(posMs)} / ${formatElapsed(durMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Editable Title
      if (isEditingTitle) {
        OutlinedTextField(
          value = draftTitle,
          onValueChange = { draftTitle = it },
          singleLine = true,
          trailingIcon = {
            IconButton(onClick = {
              isEditingTitle = false
              scope.launch { container.noteRepository.saveNote(note.copy(title = draftTitle.trim().ifBlank { note.title })) }
            }) {
              Icon(MurmurIcons.Check, contentDescription = "Save title", tint = Mint)
            }
          },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
        )
      } else {
        Text(
          text = note.title,
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier
            .fillMaxWidth()
            .clickable { isEditingTitle = true },
        )
      }

      // "What changed" chip + one-tap Undo when restructured
      if (note.wasRestructured) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AssistChip(
            onClick = { showWhatChanged = !showWhatChanged },
            leadingIcon = {
              Icon(MurmurIcons.Sparkles, null, tint = Mint, modifier = Modifier.size(16.dp))
            },
            label = { Text("What changed", style = MaterialTheme.typography.labelMedium) },
          )
          AssistChip(
            onClick = { scope.launch { container.noteRepository.undoRestructure(note.id) } },
            leadingIcon = {
              Icon(MurmurIcons.Undo, null, modifier = Modifier.size(16.dp))
            },
            label = { Text("Undo", style = MaterialTheme.typography.labelMedium) },
          )
        }

        AnimatedVisibility(visible = showWhatChanged) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              note.restructureSummary?.let {
                Text(it, style = MaterialTheme.typography.labelMedium, color = Mint)
              }
              Text(
                text = "Original: \"${note.rawTranscript}\"",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Reminder Row
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .clickable {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
              ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
              notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            showReminderSheet = true
          },
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = MurmurIcons.Bell,
            contentDescription = null,
            tint = if (note.reminderLabel != null) Mint else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = note.reminderLabel ?: "Add reminder",
            style = MaterialTheme.typography.bodyMedium,
            color = if (note.reminderLabel != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
          )
          if (note.reminderLabel != null) {
            Text(
              text = "Change",
              style = MaterialTheme.typography.labelMedium,
              color = Mint,
            )
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

      // Body: Edit mode vs Interactive Checklist + Audio-linked word mode
      if (isEditingBody) {
        BasicTextField(
          value = draftBody,
          onValueChange = { draftBody = it },
          textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
          cursorBrush = SolidColor(Mint),
          modifier = Modifier
            .fillMaxWidth()
            .height(280.dp),
        )
      } else {
        NoteInteractiveBody(
          note = note,
          activeAudioPosMs = if (playback.playingNoteId == note.id && playback.isPlaying) playback.positionMs else -1L,
          onToggleChecklistLine = { lineIdx ->
            scope.launch { container.noteRepository.toggleChecklistLine(note.id, lineIdx) }
          },
          onWordTap = { wordTs ->
            val path = note.audioFilePath ?: return@NoteInteractiveBody
            container.audioPlayer.playFromWord(note.id, path, wordTs.startMs)
          },
          onStartEdit = {
            draftBody = note.displayContent
            isEditingBody = true
          },
        )
      }

      // Accepted & Suggested Tags
      if (note.tags.isNotEmpty() || note.suggestedTags.isNotEmpty()) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          note.tags.forEach { tag ->
            FilterChip(
              selected = true,
              onClick = {
                scope.launch { container.noteRepository.saveNote(note.copy(tags = note.tags - tag)) }
              },
              label = { Text("#$tag") },
            )
          }
          note.suggestedTags.forEach { tag ->
            AssistChip(
              onClick = {
                scope.launch { container.noteRepository.acceptSuggestedTag(note.id, tag) }
              },
              label = { Text("+ #$tag") },
              trailingIcon = {
                Icon(
                  imageVector = MurmurIcons.Close,
                  contentDescription = "Ignore tag",
                  modifier = Modifier
                    .size(14.dp)
                    .clickable {
                      scope.launch { container.noteRepository.dismissSuggestedTag(note.id, tag) }
                    },
                )
              },
            )
          }
        }
      }

      Spacer(Modifier.height(80.dp))
    }
  }

  if (showReminderSheet) {
    ReminderPickerSheet(
      currentLabel = note.reminderLabel,
      onDismiss = { showReminderSheet = false },
      onPick = { targetMillis, label ->
        showReminderSheet = false
        scope.launch {
          container.noteRepository.saveNote(
            note.copy(reminderAtMillis = targetMillis, reminderLabel = label),
          )
          if (targetMillis != null) {
            container.reminderScheduler.scheduleReminder(note.id, targetMillis)
          } else {
            container.reminderScheduler.cancelReminder(note.id)
          }
        }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteInteractiveBody(
  note: Note,
  activeAudioPosMs: Long,
  onToggleChecklistLine: (Int) -> Unit,
  onWordTap: (WordTimestamp) -> Unit,
  onStartEdit: () -> Unit,
) {
  val lines = note.displayContent.lines()

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    lines.forEachIndexed { idx, rawLine ->
      val trimmed = rawLine.trimStart()
      when {
        trimmed.startsWith("- [x] ", ignoreCase = true) || trimmed.equals("- [x]", ignoreCase = true) -> {
          val label = trimmed.drop(5).trim()
          ChecklistRow(
            checked = true,
            text = label,
            onToggle = { onToggleChecklistLine(idx) },
            onEdit = onStartEdit,
          )
        }
        trimmed.startsWith("- [ ] ") || trimmed == "- [ ]" -> {
          val label = trimmed.drop(5).trim()
          ChecklistRow(
            checked = false,
            text = label,
            onToggle = { onToggleChecklistLine(idx) },
            onEdit = onStartEdit,
          )
        }
        trimmed.startsWith("- ") -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable(onClick = onStartEdit),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text("•", style = MaterialTheme.typography.bodyLarge, color = Mint)
            FormattedText(
              text = trimmed.removePrefix("- "),
              modifier = Modifier.weight(1f),
            )
          }
        }
        note.hasAudio && note.wordTimestamps.isNotEmpty() && !note.isCleanViewPreferred -> {
          // Audio-linked tappable words in Raw view (or when word timestamps align)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            note.wordTimestamps.forEach { wts ->
              val isActive = activeAudioPosMs in wts.startMs..wts.endMs
              Text(
                text = wts.word,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isActive) Mint else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                  .clip(RoundedCornerShape(6.dp))
                  .background(if (isActive) MintSoft else Color.Transparent)
                  .clickable { onWordTap(wts) }
                  .padding(horizontal = 3.dp, vertical = 1.dp),
              )
            }
          }
        }
        else -> {
          // In Clean view with audio, also allow tapping any matching word to jump audio!
          if (note.hasAudio && note.wordTimestamps.isNotEmpty() && rawLine.isNotBlank()) {
            val words = rawLine.replace("**", "").split(Regex("""\s+""")).filter { it.isNotBlank() }
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              words.forEach { word ->
                val cleanToken = word.trim(',', '.', '!', '?', ':', ';').lowercase(Locale.ROOT)
                val match = note.wordTimestamps.firstOrNull {
                  it.word.trim(',', '.', '!', '?', ':', ';').lowercase(Locale.ROOT) == cleanToken
                }
                val isActive = match != null && activeAudioPosMs in match.startMs..match.endMs
                Text(
                  text = word,
                  style = MaterialTheme.typography.bodyLarge,
                  color = if (isActive) Mint else MaterialTheme.colorScheme.onBackground,
                  modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isActive) MintSoft else Color.Transparent)
                    .clickable {
                      if (match != null) onWordTap(match) else onStartEdit()
                    }
                    .padding(horizontal = 2.dp, vertical = 1.dp),
                )
              }
            }
          } else {
            FormattedText(
              text = rawLine,
              modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onStartEdit),
            )
          }
        }
      }
    }

    TextButton(
      onClick = onStartEdit,
      contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
    ) {
      Text(
        text = "Tap to edit text",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun ChecklistRow(
  checked: Boolean,
  text: String,
  onToggle: () -> Unit,
  onEdit: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onToggle),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Checkbox(
      checked = checked,
      onCheckedChange = { onToggle() },
      colors = CheckboxDefaults.colors(checkedColor = Mint),
    )
    Text(
      text = text,
      style = MaterialTheme.typography.bodyLarge.copy(
        textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
      ),
      color = if (checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
      modifier = Modifier
        .weight(1f)
        .clickable(onClick = onEdit)
        .padding(vertical = 6.dp),
    )
  }
}

@Composable
private fun FormattedText(
  text: String,
  modifier: Modifier = Modifier,
) {
  val annotated = remember(text) {
    buildAnnotatedString {
      var idx = 0
      while (idx < text.length) {
        val startBold = text.indexOf("**", idx)
        if (startBold < 0) {
          append(text.substring(idx))
          break
        }
        val endBold = text.indexOf("**", startBold + 2)
        if (endBold < 0) {
          append(text.substring(idx))
          break
        }
        if (startBold > idx) {
          append(text.substring(idx, startBold))
        }
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
          append(text.substring(startBold + 2, endBold))
        }
        idx = endBold + 2
      }
    }
  }
  Text(
    text = annotated,
    style = MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onBackground,
    modifier = modifier,
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderPickerSheet(
  currentLabel: String?,
  onDismiss: () -> Unit,
  onPick: (Long?, String?) -> Unit,
) {
  var customPhrase by remember { mutableStateOf("") }
  val zone = ZoneId.systemDefault()
  val now = ZonedDateTime.now(zone)

  val quickOptions = remember(now) {
    val laterToday = now.plusHours(3)
    val tomorrow9am = now.toLocalDate().plusDays(1).atTime(LocalTime.of(9, 0)).atZone(zone)
    val tomorrow6pm = now.toLocalDate().plusDays(1).atTime(LocalTime.of(18, 0)).atZone(zone)
    val nextFriday6pm = now.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.FRIDAY)).atTime(LocalTime.of(18, 0)).atZone(zone)
    listOf(
      "In 3 hours" to laterToday,
      "Tomorrow, 9:00 AM" to tomorrow9am,
      "Tomorrow, 6:00 PM" to tomorrow6pm,
      "Friday, 6:00 PM" to nextFriday6pm,
    )
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = 20.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text("Set reminder", style = MaterialTheme.typography.titleMedium)

      quickOptions.forEach { (label, zdt) ->
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onPick(zdt.toInstant().toEpochMilli(), label) },
          color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
          Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
          )
        }
      }

      OutlinedTextField(
        value = customPhrase,
        onValueChange = { customPhrase = it },
        placeholder = { Text("Or type e.g. \"Monday at 10 am\" or \"in 2 hours\"") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        if (currentLabel != null) {
          TextButton(onClick = { onPick(null, null) }) {
            Text("Clear reminder", color = MaterialTheme.colorScheme.error)
          }
        } else {
          Spacer(Modifier.width(1.dp))
        }

        val parsed = remember(customPhrase) {
          VoiceStructurer.parseReminderTime(customPhrase, System.currentTimeMillis(), zone)
        }
        Button(
          onClick = { parsed?.let { onPick(it.first, it.second) } },
          enabled = parsed != null,
          colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Color(0xFF14141A)),
          shape = RoundedCornerShape(999.dp),
        ) {
          Text(parsed?.second ?: "Apply")
        }
      }
    }
  }
}
