package com.example.murmur.ui.stream

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.murmur.AppContainer
import com.example.murmur.capture.CapturePhase
import com.example.murmur.capture.VoiceCaptureService
import com.example.murmur.data.backup.BackupManager
import com.example.murmur.domain.model.AudioRetention
import com.example.murmur.domain.model.MurmurSettings
import com.example.murmur.domain.model.Note
import com.example.murmur.domain.model.SavedView
import com.example.murmur.domain.resurface.ResurfaceCandidate
import com.example.murmur.domain.resurface.ResurfaceSelector
import com.example.murmur.ui.components.AmbientLiquidBackground
import com.example.murmur.ui.components.LiquidGlassSurface
import com.example.murmur.ui.components.LocalLiquidGlassBackdrop
import com.example.murmur.ui.components.MurmurIcons
import com.example.murmur.ui.components.OrbButton
import com.example.murmur.ui.components.RecordingSheetContent
import com.example.murmur.ui.components.liquidGlassBackdropSource
import com.example.murmur.ui.components.rememberLiquidGlassBackdropState
import com.example.murmur.ui.theme.DangerRed
import com.example.murmur.ui.theme.Ember
import com.example.murmur.ui.theme.IosMotion
import com.example.murmur.ui.theme.Mint
import com.example.murmur.ui.theme.MintSoft
import com.example.murmur.ui.theme.iosPressBounce
import com.example.murmur.ui.theme.rememberIosOverscrollEffect
import com.example.murmur.ui.theme.rememberReducedMotion
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreamScreen(
  container: AppContainer,
  onOpenNote: (String) -> Unit,
  onOpenSearch: (initialQuery: String?, initialFilters: Set<String>) -> Unit,
  onOpenSettings: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val reduceMotion = rememberReducedMotion()
  val snackbarHostState = remember { SnackbarHostState() }
  val backdropState = rememberLiquidGlassBackdropState()
  val iosOverscroll = rememberIosOverscrollEffect()

  val allNotes by container.noteRepository.notes.collectAsState(initial = emptyList())
  val savedViews by container.noteRepository.savedViews.collectAsState(initial = emptyList())
  val settings by container.settingsRepository.settings.collectAsState(initial = MurmurSettings())
  val captureState by container.captureController.state.collectAsState()

  val activeNotes = remember(allNotes) { allNotes.filter { !it.isArchived } }
  val resurfaceCandidate = remember(activeNotes, settings.resurfaceEnabled) {
    if (settings.resurfaceEnabled) ResurfaceSelector.select(activeNotes, maxCards = 1).firstOrNull() else null
  }

  var showMenu by remember { mutableStateOf(false) }
  var showTypedCompose by remember { mutableStateOf(false) }
  var showMicRationale by remember { mutableStateOf(false) }
  var showRecordingOverlay by remember { mutableStateOf(false) }
  var selectedNoteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
  val inSelectionMode = selectedNoteIds.isNotEmpty()

  var hasMicPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED,
    )
  }

  fun startCapture(handsFreeLocked: Boolean) {
    showRecordingOverlay = true
    container.captureController.start(
      languageTag = settings.languageTag,
      keepAudio = settings.audioRetention != AudioRetention.OFF,
      handsFreeLocked = handsFreeLocked,
    )
  }

  val micPermissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) { granted ->
    hasMicPermission = granted
    if (granted) {
      startCapture(handsFreeLocked = false)
    } else {
      showMicRationale = true
    }
  }

  fun requestOrStartCapture(handsFreeLocked: Boolean) {
    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
      PackageManager.PERMISSION_GRANTED
    hasMicPermission = granted
    if (granted) {
      startCapture(handsFreeLocked)
    } else {
      micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
  }

  fun stopAndSaveCapture() {
    val snapshot = container.captureController.stopAndCollect()
    val rawText = snapshot.fullLiveTranscript.trim()
    if (rawText.isBlank()) {
      container.captureController.cancelAndDiscard()
      showRecordingOverlay = false
      return
    }
    scope.launch {
      val savedNote = container.noteRepository.createVoiceNote(
        rawTranscript = rawText,
        cleanupStyle = settings.cleanupStyle,
        audioFilePath = snapshot.audioFilePath,
        audioDurationMs = snapshot.elapsedMs,
        wordTimestamps = snapshot.wordTimestamps,
      )
      savedNote.reminderAtMillis?.let { at ->
        container.reminderScheduler.scheduleReminder(savedNote.id, at)
      }
      delay(200L)
      container.captureController.resetToIdle()
      showRecordingOverlay = false

      if (savedNote.wasRestructured) {
        val result = snackbarHostState.showSnackbar(
          message = savedNote.restructureSummary ?: "Structured note saved",
          actionLabel = "Undo",
          duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) {
          container.noteRepository.undoRestructure(savedNote.id)
        }
      }
    }
  }

  DisposableEffect(Unit) {
    val receiver = object : BroadcastReceiver() {
      override fun onReceive(ctx: Context?, intent: Intent?) {
        if (showRecordingOverlay) stopAndSaveCapture()
      }
    }
    ContextCompat.registerReceiver(
      context,
      receiver,
      IntentFilter(VoiceCaptureService.BROADCAST_STOP_CAPTURE),
      ContextCompat.RECEIVER_NOT_EXPORTED,
    )
    onDispose { runCatching { context.unregisterReceiver(receiver) } }
  }

  val isListening = showRecordingOverlay && captureState.phase == CapturePhase.LISTENING

  CompositionLocalProvider(LocalLiquidGlassBackdrop provides backdropState) {
    Scaffold(
      containerColor = Color.Transparent,
      snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
      Box(modifier = Modifier.fillMaxSize()) {
        // Backdrop source layer: ambient mesh + scrollable Stream cards
        Box(
          modifier = Modifier
            .fillMaxSize()
            .liquidGlassBackdropSource(
              state = backdropState,
              surfaceColor = MaterialTheme.colorScheme.background,
            ),
        ) {
          AmbientLiquidBackground(isRecording = isListening)

          if (activeNotes.isEmpty() && savedViews.isEmpty()) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 32.dp)
                .padding(bottom = 110.dp),
              contentAlignment = Alignment.Center,
            ) {
              LiquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                enableBackdropBlur = false,
                modifier = Modifier.padding(horizontal = 8.dp),
              ) {
                Text(
                  text = "Press the glowing circle and say something.",
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
                )
              }
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              overscrollEffect = iosOverscroll,
              contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 78.dp,
                bottom = innerPadding.calculateBottomPadding() + 152.dp,
              ),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              if (savedViews.isNotEmpty()) {
                item(key = "saved_views") {
                  SavedViewsRow(
                    views = savedViews,
                    onOpenView = { view -> onOpenSearch(view.query, view.filters) },
                    onRemoveView = { id -> scope.launch { container.noteRepository.deleteSavedView(id) } },
                  )
                }
              }

              if (resurfaceCandidate != null) {
                item(key = "resurface_${resurfaceCandidate.note.id}") {
                  ResurfaceCard(
                    candidate = resurfaceCandidate,
                    onOpen = { onOpenNote(resurfaceCandidate.note.id) },
                    onDone = {
                      scope.launch { container.noteRepository.handleResurfaceDone(resurfaceCandidate.note.id) }
                    },
                    onLater = {
                      scope.launch { container.noteRepository.handleResurfaceLater(resurfaceCandidate.note.id) }
                    },
                    onNotUseful = {
                      scope.launch { container.noteRepository.handleResurfaceNotUseful(resurfaceCandidate.note.id) }
                    },
                    modifier = Modifier.animateItem(
                      fadeInSpec = IosMotion.gate(reduceMotion, IosMotion.fade()),
                      placementSpec = IosMotion.gate(reduceMotion, IosMotion.expressive()),
                      fadeOutSpec = IosMotion.gate(reduceMotion, IosMotion.fade()),
                    ),
                  )
                }
              }

              items(activeNotes, key = { it.id }) { note ->
                SwipeableNoteCard(
                  note = note,
                  isSelected = note.id in selectedNoteIds,
                  inSelectionMode = inSelectionMode,
                  onClick = {
                    if (inSelectionMode) {
                      selectedNoteIds = if (note.id in selectedNoteIds) selectedNoteIds - note.id else selectedNoteIds + note.id
                    } else {
                      onOpenNote(note.id)
                    }
                  },
                  onLongClick = {
                    selectedNoteIds = selectedNoteIds + note.id
                  },
                  onSwipeComplete = {
                    scope.launch {
                      container.noteRepository.markCompletedOrArchived(note.id, true)
                      val res = snackbarHostState.showSnackbar(
                        message = "Completed \"${note.title}\"",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short,
                      )
                      if (res == SnackbarResult.ActionPerformed) {
                        container.noteRepository.markCompletedOrArchived(note.id, false)
                      }
                    }
                  },
                  onSwipeDelete = {
                    scope.launch {
                      container.noteRepository.deleteNote(note.id)
                      val res = snackbarHostState.showSnackbar(
                        message = "Deleted \"${note.title}\"",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short,
                      )
                      if (res == SnackbarResult.ActionPerformed) {
                        container.noteRepository.restoreDeletedNote(note)
                      }
                    }
                  },
                  modifier = Modifier.animateItem(
                    fadeInSpec = IosMotion.gate(reduceMotion, IosMotion.fade()),
                    placementSpec = IosMotion.gate(reduceMotion, IosMotion.expressive()),
                    fadeOutSpec = IosMotion.gate(reduceMotion, IosMotion.fade()),
                  ),
                )
              }
            }
          }
        }

        // Floating Liquid Glass Top Bar (refracts scrolling cards behind it)
        if (inSelectionMode) {
          SelectionTopBar(
            count = selectedNoteIds.size,
            onClear = { selectedNoteIds = emptySet() },
            onArchiveSelected = {
              val ids = selectedNoteIds.toList()
              selectedNoteIds = emptySet()
              scope.launch { container.noteRepository.archiveNotes(ids) }
            },
            onDeleteSelected = {
              val ids = selectedNoteIds.toList()
              selectedNoteIds = emptySet()
              scope.launch { container.noteRepository.deleteNotes(ids) }
            },
            onShareSelected = {
              val selectedNotes = activeNotes.filter { it.id in selectedNoteIds }
              val md = BackupManager.exportAllMarkdown(selectedNotes)
              shareText(context, md, "Murmur notes")
              selectedNoteIds = emptySet()
            },
            modifier = Modifier.align(Alignment.TopCenter),
          )
        } else {
          Row(
            modifier = Modifier
              .align(Alignment.TopCenter)
              .fillMaxWidth()
              .statusBarsPadding()
              .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            LiquidGlassSurface(
              shape = RoundedCornerShape(999.dp),
              blurRadius = 20.dp,
              enableLensRefraction = true,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .iosPressBounce()
                .clickable { onOpenSearch(null, emptySet()) },
            ) {
              Row(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = MurmurIcons.Search,
                  contentDescription = "Search notes",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(19.dp),
                )
                Text(
                  text = "Search Murmur",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.weight(1f),
                )
              }
            }

            Box {
              LiquidGlassSurface(
                shape = CircleShape,
                blurRadius = 20.dp,
                enableLensRefraction = true,
                modifier = Modifier
                  .size(48.dp)
                  .iosPressBounce(),
              ) {
                IconButton(
                  onClick = { showMenu = true },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(
                    imageVector = MurmurIcons.MoreVert,
                    contentDescription = "More options",
                    tint = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
              DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
              ) {
                DropdownMenuItem(
                  text = { Text("Settings") },
                  leadingIcon = { Icon(MurmurIcons.Settings, null, modifier = Modifier.size(20.dp)) },
                  onClick = {
                    showMenu = false
                    onOpenSettings()
                  },
                )
                DropdownMenuItem(
                  text = { Text("Export all as Markdown") },
                  leadingIcon = { Icon(MurmurIcons.Share, null, modifier = Modifier.size(20.dp)) },
                  onClick = {
                    showMenu = false
                    val md = BackupManager.exportAllMarkdown(activeNotes)
                    shareText(context, md, "Murmur Export")
                  },
                )
              }
            }
          }
        }

        // Bottom thumb-first Liquid Glass Orb Dock + Keyboard glass circle
        AnimatedVisibility(
          visible = !showRecordingOverlay,
          enter = fadeIn(IosMotion.gate(reduceMotion, IosMotion.fade())) +
            scaleIn(IosMotion.gate(reduceMotion, IosMotion.expressive()), initialScale = 0.88f),
          exit = fadeOut(IosMotion.gate(reduceMotion, IosMotion.fade())) +
            scaleOut(IosMotion.gate(reduceMotion, IosMotion.fade()), targetScale = 0.88f),
          modifier = Modifier.align(Alignment.BottomCenter),
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .background(
                Brush.verticalGradient(
                  colors = listOf(
                    Color.Transparent,
                    MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                  ),
                ),
              )
              .navigationBarsPadding()
              .padding(bottom = 12.dp, top = 16.dp),
          ) {
            OrbButton(
              isRecording = isListening,
              isSaving = captureState.phase == CapturePhase.CLEANING_UP,
              rmsLevel = captureState.rmsLevel,
              onTapToggle = {
                if (showRecordingOverlay) {
                  stopAndSaveCapture()
                } else {
                  requestOrStartCapture(handsFreeLocked = true)
                }
              },
              onHoldStart = {
                if (!showRecordingOverlay) {
                  requestOrStartCapture(handsFreeLocked = false)
                }
              },
              onHoldReleaseSave = {
                if (showRecordingOverlay && !captureState.isHandsFreeLocked) {
                  stopAndSaveCapture()
                }
              },
              onSwipeUpLock = {
                container.captureController.setHandsFreeLocked(true)
              },
              onSwipeLeftCancel = {
                container.captureController.cancelAndDiscard()
                showRecordingOverlay = false
              },
              modifier = Modifier.align(Alignment.Center),
            )

            LiquidGlassSurface(
              shape = CircleShape,
              blurRadius = 20.dp,
              enableLensRefraction = true,
              modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 28.dp)
                .size(50.dp)
                .iosPressBounce(),
            ) {
              IconButton(
                onClick = { showTypedCompose = true },
                modifier = Modifier.size(50.dp),
              ) {
                Icon(
                  imageVector = MurmurIcons.Keyboard,
                  contentDescription = "Type a note",
                  tint = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        // Live Liquid Glass Recording Bottom Sheet Overlay
        AnimatedVisibility(
          visible = showRecordingOverlay,
          enter = slideInVertically(IosMotion.gate(reduceMotion, IosMotion.sheet())) { it } +
            fadeIn(IosMotion.gate(reduceMotion, IosMotion.fade())),
          exit = slideOutVertically(IosMotion.gate(reduceMotion, IosMotion.sheet())) { it } +
            fadeOut(IosMotion.gate(reduceMotion, IosMotion.fade())),
          modifier = Modifier.align(Alignment.BottomCenter),
        ) {
          RecordingSheetContent(
            state = captureState,
            onPauseResume = {
              if (captureState.phase == CapturePhase.LISTENING) {
                container.captureController.pause()
              } else {
                container.captureController.resume()
              }
            },
            onStopAndSave = { stopAndSaveCapture() },
            onDiscard = {
              container.captureController.cancelAndDiscard()
              showRecordingOverlay = false
            },
            onToggleHandsFreeLock = {
              container.captureController.setHandsFreeLocked(!captureState.isHandsFreeLocked)
            },
            onManualTranscriptChange = {
              container.captureController.updateManualTranscript(it)
            },
          )
        }
      }
    }
  }

  if (showTypedCompose) {
    TypedNoteBottomSheet(
      onDismiss = { showTypedCompose = false },
      onSave = { title, content ->
        showTypedCompose = false
        scope.launch {
          val created = container.noteRepository.createTypedNote(title = title, content = content)
          onOpenNote(created.id)
        }
      },
    )
  }

  if (showMicRationale) {
    ModalBottomSheet(
      onDismissRequest = { showMicRationale = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp, vertical = 16.dp)
          .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text("Microphone permission needed", style = MaterialTheme.typography.headlineSmall)
        Text(
          "Murmur captures and transcribes your voice directly on this phone. Nothing leaves your device.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(onClick = { showMicRationale = false }) { Text("Not now") }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = {
              showMicRationale = false
              micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            colors = ButtonDefaults.buttonColors(containerColor = Ember, contentColor = Color.White),
            shape = RoundedCornerShape(999.dp),
          ) {
            Text("Allow mic")
          }
        }
      }
    }
  }
}

@Composable
private fun SelectionTopBar(
  count: Int,
  onClear: () -> Unit,
  onArchiveSelected: () -> Unit,
  onDeleteSelected: () -> Unit,
  onShareSelected: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LiquidGlassSurface(
    shape = RoundedCornerShape(999.dp),
    blurRadius = 20.dp,
    enableLensRefraction = true,
    modifier = modifier
      .fillMaxWidth()
      .statusBarsPadding()
      .padding(horizontal = 16.dp, vertical = 10.dp),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onClear) {
        Icon(MurmurIcons.Close, contentDescription = "Cancel selection")
      }
      Text(
        text = "$count selected",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.weight(1f),
      )
      IconButton(onClick = onShareSelected) {
        Icon(MurmurIcons.Share, contentDescription = "Share selected")
      }
      IconButton(onClick = onArchiveSelected) {
        Icon(MurmurIcons.Archive, contentDescription = "Archive selected")
      }
      IconButton(onClick = onDeleteSelected) {
        Icon(MurmurIcons.Delete, contentDescription = "Delete selected")
      }
    }
  }
}

@Composable
private fun SavedViewsRow(
  views: List<SavedView>,
  onOpenView: (SavedView) -> Unit,
  onRemoveView: (String) -> Unit,
) {
  LazyRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    items(views, key = { it.id }) { view ->
      FilterChip(
        selected = true,
        onClick = { onOpenView(view) },
        label = { Text(view.name) },
        trailingIcon = {
          Icon(
            imageVector = MurmurIcons.Close,
            contentDescription = "Unpin view",
            modifier = Modifier
              .size(14.dp)
              .clickable { onRemoveView(view.id) },
          )
        },
        modifier = Modifier.iosPressBounce(),
      )
    }
  }
}

@Composable
private fun ResurfaceCard(
  candidate: ResurfaceCandidate,
  onOpen: () -> Unit,
  onDone: () -> Unit,
  onLater: () -> Unit,
  onNotUseful: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LiquidGlassSurface(
    shape = RoundedCornerShape(22.dp),
    tintColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
    accentTint = Mint,
    enableBackdropBlur = false,
    modifier = modifier
      .fillMaxWidth()
      .iosPressBounce()
      .clickable(onClick = onOpen),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Remember this?",
          style = MaterialTheme.typography.labelMedium,
          color = Mint,
        )
        Text(
          text = candidate.reason,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = candidate.note.title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (candidate.note.previewText.isNotBlank()) {
        Text(
          text = candidate.note.previewText,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onDone,
          colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Color(0xFF14141A)),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier
            .height(34.dp)
            .iosPressBounce(),
        ) {
          Text("Done", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
        OutlinedButton(
          onClick = onLater,
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier
            .height(34.dp)
            .iosPressBounce(),
        ) {
          Text("Later", style = MaterialTheme.typography.labelMedium)
        }
        TextButton(
          onClick = onNotUseful,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier = Modifier.height(34.dp),
        ) {
          Text("Not useful", style = MaterialTheme.typography.labelMedium)
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun SwipeableNoteCard(
  note: Note,
  isSelected: Boolean,
  inSelectionMode: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onSwipeComplete: () -> Unit,
  onSwipeDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val dismissState = rememberSwipeToDismissBoxState()

  LaunchedEffect(dismissState.currentValue) {
    when (dismissState.currentValue) {
      SwipeToDismissBoxValue.StartToEnd -> onSwipeComplete()
      SwipeToDismissBoxValue.EndToStart -> onSwipeDelete()
      SwipeToDismissBoxValue.Settled -> Unit
    }
  }

  SwipeToDismissBox(
    state = dismissState,
    modifier = modifier,
    enableDismissFromStartToEnd = !inSelectionMode,
    enableDismissFromEndToStart = !inSelectionMode,
    backgroundContent = {
      val dir = dismissState.dismissDirection
      val bgColor = when (dir) {
        SwipeToDismissBoxValue.StartToEnd -> MintSoft
        SwipeToDismissBoxValue.EndToStart -> DangerRed.copy(alpha = 0.22f)
        SwipeToDismissBoxValue.Settled -> Color.Transparent
      }
      Box(
        modifier = Modifier
          .fillMaxSize()
          .clip(RoundedCornerShape(20.dp))
          .background(bgColor)
          .padding(horizontal = 20.dp),
        contentAlignment = if (dir == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd,
      ) {
        if (dir == SwipeToDismissBoxValue.StartToEnd) {
          Icon(MurmurIcons.Check, contentDescription = "Complete", tint = Mint)
        } else if (dir == SwipeToDismissBoxValue.EndToStart) {
          Icon(MurmurIcons.Delete, contentDescription = "Delete", tint = DangerRed)
        }
      }
    },
  ) {
    LiquidGlassSurface(
      shape = RoundedCornerShape(20.dp),
      tintColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f) else null,
      accentTint = if (note.isPinned) Mint else MaterialTheme.colorScheme.primary,
      enableBackdropBlur = false,
      modifier = Modifier
        .fillMaxWidth()
        .iosPressBounce(enabled = !inSelectionMode)
        .combinedClickable(
          onClick = onClick,
          onLongClick = onLongClick,
        ),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = note.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          if (note.hasAudio) {
            Spacer(Modifier.width(8.dp))
            Icon(
              imageVector = MurmurIcons.AudioWave,
              contentDescription = "Has audio",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp),
            )
          }
          if (note.isPinned) {
            Spacer(Modifier.width(6.dp))
            Icon(
              imageVector = MurmurIcons.Pin,
              contentDescription = "Pinned",
              tint = Mint,
              modifier = Modifier.size(15.dp),
            )
          }
        }

        if (note.previewText.isNotBlank()) {
          Text(
            text = note.previewText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }

        val progress = note.checklistProgress
        val hasChips = note.tags.isNotEmpty() || note.suggestedTags.isNotEmpty() || progress.hasItems || !note.reminderLabel.isNullOrBlank()
        if (hasChips) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (progress.hasItems) {
              MiniChip(
                text = "☑ ${progress.label}",
                containerColor = if (progress.isAllDone) MintSoft else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                contentColor = if (progress.isAllDone) Mint else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (!note.reminderLabel.isNullOrBlank()) {
              MiniChip(
                text = "⏰ ${note.reminderLabel}",
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                contentColor = MaterialTheme.colorScheme.onSurface,
              )
            }
            note.tags.forEach { tag ->
              MiniChip(
                text = "#$tag",
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                contentColor = MaterialTheme.colorScheme.primary,
              )
            }
            if (note.tags.isEmpty()) {
              note.suggestedTags.take(2).forEach { tag ->
                MiniChip(
                  text = "+ #$tag",
                  containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                  contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        Text(
          text = formatRelativeTimestamp(note.createdAtMillis),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
        )
      }
    }
  }
}

@Composable
fun MiniChip(
  text: String,
  containerColor: Color,
  contentColor: Color,
) {
  Surface(
    color = containerColor,
    shape = RoundedCornerShape(999.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = contentColor,
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TypedNoteBottomSheet(
  onDismiss: () -> Unit,
  onSave: (title: String, content: String) -> Unit,
) {
  var title by remember { mutableStateOf("") }
  var body by remember { mutableStateOf("") }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .imePadding()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text("Quick note", style = MaterialTheme.typography.titleMedium)

      OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        placeholder = { Text("Title (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
      )

      OutlinedTextField(
        value = body,
        onValueChange = { body = it },
        placeholder = { Text("Write a thought, bullet list, or checklist…") },
        minLines = 4,
        maxLines = 10,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          TextButton(onClick = { body = "$body**bold**" }) {
            Text("B", fontWeight = FontWeight.Bold)
          }
          IconButton(onClick = {
            val prefix = if (body.isEmpty() || body.endsWith("\n")) "- " else "\n- "
            body += prefix
          }) {
            Icon(MurmurIcons.BulletList, contentDescription = "Insert bullet")
          }
          IconButton(onClick = {
            val prefix = if (body.isEmpty() || body.endsWith("\n")) "- [ ] " else "\n- [ ] "
            body += prefix
          }) {
            Icon(MurmurIcons.CheckboxIcon, contentDescription = "Insert checkbox")
          }
        }

        Button(
          onClick = { if (body.isNotBlank() || title.isNotBlank()) onSave(title, body) },
          enabled = body.isNotBlank() || title.isNotBlank(),
          colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Color(0xFF14141A)),
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier.iosPressBounce(),
        ) {
          Text("Save")
        }
      }
    }
  }
}

fun formatRelativeTimestamp(millis: Long): String {
  val now = System.currentTimeMillis()
  val diff = (now - millis).coerceAtLeast(0L)
  val mins = diff / 60_000L
  val hours = diff / 3_600_000L
  return when {
    mins < 1 -> "Just now"
    mins < 60 -> "${mins}m ago"
    hours < 24 -> "${hours}h ago"
    else -> {
      val fmt = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US)
      Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(fmt)
    }
  }
}

fun shareText(context: Context, text: String, subject: String) {
  val sendIntent = Intent(Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(Intent.EXTRA_SUBJECT, subject)
    putExtra(Intent.EXTRA_TEXT, text)
  }
  context.startActivity(Intent.createChooser(sendIntent, "Share via"))
}
