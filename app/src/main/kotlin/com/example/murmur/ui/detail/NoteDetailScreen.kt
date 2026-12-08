package com.example.murmur.ui.detail

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.luminance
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
import com.example.murmur.ui.components.AmbientLiquidBackground
import com.example.murmur.ui.components.LiquidGlassSurface
import com.example.murmur.ui.components.LocalLiquidGlassBackdrop
import com.example.murmur.ui.components.MurmurIcons
import com.example.murmur.ui.components.formatElapsed
import com.example.murmur.ui.components.liquidGlassBackdropSource
import com.example.murmur.ui.components.rememberLiquidGlassBackdropState
import com.example.murmur.ui.stream.shareText
import com.example.murmur.ui.theme.IosMotion
import com.example.murmur.ui.theme.Mint
import com.example.murmur.ui.theme.MintSoft
import com.example.murmur.ui.theme.TabularTimerStyle
import com.example.murmur.ui.theme.iosPressBounce
import com.example.murmur.ui.theme.rememberIosOverscrollEffect
import com.example.murmur.ui.theme.rememberReducedMotion
import java.time.DayOfWeek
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
  val reduceMotion = rememberReducedMotion()
  val backdropState = rememberLiquidGlassBackdropState()
  val iosOverscroll = rememberIosOverscrollEffect()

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
      AmbientLiquidBackground()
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

  CompositionLocalProvider(LocalLiquidGlassBackdrop provides backdropState) {
    Scaffold(
      containerColor = Color.Transparent,
    ) { innerPadding ->
      Box(modifier = Modifier.fillMaxSize()) {
        // Scrollable content recorded into Liquid Glass backdrop
        Box(
          modifier = Modifier
            .fillMaxSize()
            .liquidGlassBackdropSource(
              state = backdropState,
              surfaceColor = MaterialTheme.colorScheme.background,
            ),
        ) {
          AmbientLiquidBackground()

          Column(
            modifier = Modifier
              .fillMaxSize()
              .verticalScroll(rememberScrollState(), overscrollEffect = iosOverscroll)
              .padding(
                start = 20.dp,
                end = 20.dp,
                top = innerPadding.calculateTopPadding() + 72.dp,
                bottom = innerPadding.calculateBottomPadding() + 120.dp,
              ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            if (isEditingTitle) {
              OutlinedTextField(
                value = draftTitle,
                onValueChange = { draftTitle = it },
                singleLine = true,
                trailingIcon = {
                  IconButton(onClick = {
                    isEditingTitle = false
                    scope.launch {
                      container.noteRepository.saveNote(note.copy(title = draftTitle.trim().ifBlank { note.title }))
                    }
                  }) {
                    Icon(MurmurIcons.Check, contentDescription = "Save title", tint = Mint)
                  }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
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

            if (note.wasRestructured) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                AssistChip(
                  onClick = { showWhatChanged = !showWhatChanged },
                  leadingIcon = { Icon(MurmurIcons.Sparkles, null, tint = Mint, modifier = Modifier.size(16.dp)) },
                  label = { Text("What changed", style = MaterialTheme.typography.labelMedium) },
                  modifier = Modifier.iosPressBounce(),
                )
                AssistChip(
                  onClick = { scope.launch { container.noteRepository.undoRestructure(note.id) } },
                  leadingIcon = { Icon(MurmurIcons.Undo, null, modifier = Modifier.size(16.dp)) },
                  label = { Text("Undo", style = MaterialTheme.typography.labelMedium) },
                  modifier = Modifier.iosPressBounce(),
                )
              }

              AnimatedVisibility(
                visible = showWhatChanged,
                enter = expandVertically(IosMotion.gate(reduceMotion, IosMotion.appear())) +
                  fadeIn(IosMotion.gate(reduceMotion, IosMotion.fade())),
                exit = shrinkVertically(IosMotion.gate(reduceMotion, IosMotion.appear())) +
                  fadeOut(IosMotion.gate(reduceMotion, IosMotion.fade())),
              ) {
                LiquidGlassSurface(
                  shape = RoundedCornerShape(16.dp),
                  accentTint = Mint,
                  enableBackdropBlur = false,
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

            // Liquid Glass Reminder Row
            LiquidGlassSurface(
              shape = RoundedCornerShape(16.dp),
              accentTint = if (note.reminderLabel != null) Mint else MaterialTheme.colorScheme.primary,
              enableBackdropBlur = false,
              modifier = Modifier
                .fillMaxWidth()
                .iosPressBounce()
                .clickable {
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                      PackageManager.PERMISSION_GRANTED
                  ) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  }
                  showReminderSheet = true
                },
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
                  Text("Change", style = MaterialTheme.typography.labelMedium, color = Mint)
                }
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))

            if (isEditingBody) {
              BasicTextField(
                value = draftBody,
                onValueChange = { draftBody = it },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
                cursorBrush = SolidColor(Mint),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(300.dp),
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
                    modifier = Modifier.iosPressBounce(),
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
                    modifier = Modifier.iosPressBounce(),
                  )
                }
              }
            }
          }
        }

        // Floating Liquid Glass Top Header Bar
        Row(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          LiquidGlassSurface(
            shape = CircleShape,
            blurRadius = 20.dp,
            enableLensRefraction = true,
            modifier = Modifier
              .size(44.dp)
              .iosPressBounce(),
          ) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
              Icon(MurmurIcons.ArrowBack, contentDescription = "Back")
            }
          }

          Spacer(Modifier.weight(1f))

          if (note.rawTranscript.isNotBlank() && note.rawTranscript != note.cleanContent) {
            LiquidCleanRawToggle(
              isClean = note.isCleanViewPreferred,
              onSelect = { clean ->
                scope.launch { container.noteRepository.saveNote(note.copy(isCleanViewPreferred = clean)) }
              },
            )
          }

          LiquidGlassSurface(
            shape = RoundedCornerShape(999.dp),
            blurRadius = 20.dp,
            enableLensRefraction = true,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = {
                  scope.launch { container.noteRepository.saveNote(note.copy(isPinned = !note.isPinned)) }
                },
                modifier = Modifier.size(42.dp),
              ) {
                Icon(
                  imageVector = MurmurIcons.Pin,
                  contentDescription = "Pin note",
                  tint = if (note.isPinned) Mint else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              IconButton(
                onClick = { shareText(context, BackupManager.noteToMarkdown(note), note.title) },
                modifier = Modifier.size(42.dp),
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
                modifier = Modifier.size(42.dp),
              ) {
                Icon(MurmurIcons.Delete, contentDescription = "Delete note")
              }
            }
          }
        }

        // Bottom Floating Bar (Keyboard Formatting Toolbar OR Floating Liquid Glass Audio Player)
        Column(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding(),
        ) {
          AnimatedVisibility(
            visible = isEditingBody,
            enter = slideInVertically(IosMotion.gate(reduceMotion, IosMotion.sheet())) { it } +
              fadeIn(IosMotion.gate(reduceMotion, IosMotion.fade())),
            exit = slideOutVertically(IosMotion.gate(reduceMotion, IosMotion.sheet())) { it } +
              fadeOut(IosMotion.gate(reduceMotion, IosMotion.fade())),
          ) {
            LiquidGlassSurface(
              shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
              blurRadius = 20.dp,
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

          if (note.hasAudio && note.audioFilePath != null) {
            val isThisPlaying = playback.playingNoteId == note.id && playback.isPlaying
            val posMs = if (playback.playingNoteId == note.id) playback.positionMs else 0L
            val durMs = if (playback.playingNoteId == note.id && playback.durationMs > 0L) playback.durationMs else note.audioDurationMs.coerceAtLeast(1L)

            LiquidGlassSurface(
              shape = RoundedCornerShape(999.dp),
              blurRadius = 22.dp,
              enableLensRefraction = true,
              accentTint = Mint,
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                LiquidGlassSurface(
                  shape = CircleShape,
                  tintColor = Mint.copy(alpha = 0.22f),
                  accentTint = Mint,
                  enableBackdropBlur = false,
                  modifier = Modifier
                    .size(40.dp)
                    .iosPressBounce(),
                ) {
                  IconButton(
                    onClick = { container.audioPlayer.playOrToggle(note.id, note.audioFilePath) },
                    modifier = Modifier.size(40.dp),
                  ) {
                    Icon(
                      imageVector = if (isThisPlaying) MurmurIcons.Pause else MurmurIcons.Play,
                      contentDescription = if (isThisPlaying) "Pause audio" else "Play audio",
                      tint = Mint,
                    )
                  }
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
                  style = TabularTimerStyle,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(end = 4.dp),
                )
              }
            }
          }
        }
      }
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

@Composable
private fun LiquidCleanRawToggle(
  isClean: Boolean,
  onSelect: (Boolean) -> Unit,
) {
  val reduceMotion = rememberReducedMotion()
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f

  LiquidGlassSurface(
    shape = RoundedCornerShape(999.dp),
    blurRadius = 20.dp,
    enableLensRefraction = true,
    modifier = Modifier
      .width(128.dp)
      .height(40.dp),
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(3.dp)) {
      val halfW = maxWidth / 2
      val puckOffset by animateDpAsState(
        targetValue = if (isClean) 0.dp else halfW,
        animationSpec = IosMotion.gate(reduceMotion, IosMotion.select()),
        label = "clean_raw_puck",
      )

      Box(
        modifier = Modifier
          .offset(x = puckOffset)
          .width(halfW)
          .fillMaxHeight()
          .clip(RoundedCornerShape(999.dp))
          .background(if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.85f)),
      )

      Row(modifier = Modifier.fillMaxSize()) {
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clickable { onSelect(true) },
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "Clean",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isClean) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isClean) Mint else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clickable { onSelect(false) },
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "Raw",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (!isClean) FontWeight.SemiBold else FontWeight.Medium,
            color = if (!isClean) Mint else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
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
          ChecklistRow(
            checked = true,
            text = trimmed.drop(5).trim(),
            onToggle = { onToggleChecklistLine(idx) },
            onEdit = onStartEdit,
          )
        }
        trimmed.startsWith("- [ ] ") || trimmed == "- [ ]" -> {
          ChecklistRow(
            checked = false,
            text = trimmed.drop(5).trim(),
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
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            note.wordTimestamps.forEach { wts ->
              val isActive = activeAudioPosMs in wts.startMs..wts.endMs
              val bg by animateColorAsState(if (isActive) MintSoft else Color.Transparent, IosMotion.fade(), label = "wbg")
              val fg by animateColorAsState(if (isActive) Mint else MaterialTheme.colorScheme.onBackground, IosMotion.fade(), label = "wfg")
              Text(
                text = wts.word,
                style = MaterialTheme.typography.bodyLarge,
                color = fg,
                modifier = Modifier
                  .clip(RoundedCornerShape(6.dp))
                  .background(bg)
                  .clickable { onWordTap(wts) }
                  .padding(horizontal = 3.dp, vertical = 1.dp),
              )
            }
          }
        }
        else -> {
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
                val bg by animateColorAsState(if (isActive) MintSoft else Color.Transparent, IosMotion.fade(), label = "cwbg")
                val fg by animateColorAsState(if (isActive) Mint else MaterialTheme.colorScheme.onBackground, IosMotion.fade(), label = "cwfg")
                Text(
                  text = word,
                  style = MaterialTheme.typography.bodyLarge,
                  color = fg,
                  modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(bg)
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
        if (startBold > idx) append(text.substring(idx, startBold))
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
        LiquidGlassSurface(
          shape = RoundedCornerShape(14.dp),
          enableBackdropBlur = false,
          modifier = Modifier
            .fillMaxWidth()
            .iosPressBounce()
            .clickable { onPick(zdt.toInstant().toEpochMilli(), label) },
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
        shape = RoundedCornerShape(14.dp),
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
          modifier = Modifier.iosPressBounce(),
        ) {
          Text(parsed?.second ?: "Apply")
        }
      }
    }
  }
}

private fun slideInVertically(spec: androidx.compose.animation.core.FiniteAnimationSpec<androidx.compose.ui.unit.IntOffset>, initialOffsetY: (Int) -> Int) =
  androidx.compose.animation.slideInVertically(animationSpec = spec, initialOffsetY = initialOffsetY)

private fun slideOutVertically(spec: androidx.compose.animation.core.FiniteAnimationSpec<androidx.compose.ui.unit.IntOffset>, targetOffsetY: (Int) -> Int) =
  androidx.compose.animation.slideOutVertically(animationSpec = spec, targetOffsetY = targetOffsetY)
