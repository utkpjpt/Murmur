package com.example.murmur.ui.search

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.murmur.AppContainer
import com.example.murmur.domain.model.MurmurSettings
import com.example.murmur.domain.model.SavedView
import com.example.murmur.domain.model.SearchFilter
import com.example.murmur.domain.search.NoteSearchEngine
import com.example.murmur.domain.search.SearchHit
import com.example.murmur.ui.components.AmbientLiquidBackground
import com.example.murmur.ui.components.LiquidGlassSurface
import com.example.murmur.ui.components.LocalLiquidGlassBackdrop
import com.example.murmur.ui.components.MurmurIcons
import com.example.murmur.ui.components.liquidGlassBackdropSource
import com.example.murmur.ui.components.rememberLiquidGlassBackdropState
import com.example.murmur.ui.stream.MiniChip
import com.example.murmur.ui.theme.Ember
import com.example.murmur.ui.theme.IosMotion
import com.example.murmur.ui.theme.Mint
import com.example.murmur.ui.theme.MintSoft
import com.example.murmur.ui.theme.iosPressBounce
import com.example.murmur.ui.theme.rememberIosOverscrollEffect
import com.example.murmur.ui.theme.rememberReducedMotion
import java.util.UUID
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
  container: AppContainer,
  initialQuery: String?,
  initialFilters: Set<String>,
  onBack: () -> Unit,
  onOpenNote: (String) -> Unit,
) {
  val scope = rememberCoroutineScope()
  val reduceMotion = rememberReducedMotion()
  val snackbarHostState = remember { SnackbarHostState() }
  val backdropState = rememberLiquidGlassBackdropState()
  val iosOverscroll = rememberIosOverscrollEffect()

  val allNotes by container.noteRepository.notes.collectAsState(initial = emptyList())
  val settings by container.settingsRepository.settings.collectAsState(initial = MurmurSettings())

  var query by remember { mutableStateOf(initialQuery.orEmpty()) }
  var activeFilters by remember {
    mutableStateOf(
      initialFilters.mapNotNull { name ->
        runCatching { SearchFilter.valueOf(name) }.getOrNull()
      }.toSet(),
    )
  }

  val voiceSearchLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.StartActivityForResult(),
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
      if (!spoken.isNullOrBlank()) {
        query = spoken
      }
    }
  }

  val results = remember(allNotes, query, activeFilters) {
    NoteSearchEngine.search(
      notes = allNotes,
      query = query,
      activeFilters = activeFilters,
    )
  }

  CompositionLocalProvider(LocalLiquidGlassBackdrop provides backdropState) {
    Scaffold(
      containerColor = Color.Transparent,
      snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
      Box(modifier = Modifier.fillMaxSize()) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .liquidGlassBackdropSource(
              state = backdropState,
              surfaceColor = MaterialTheme.colorScheme.background,
            ),
        ) {
          AmbientLiquidBackground()

          if (results.isEmpty()) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = if (query.isBlank() && activeFilters.isEmpty()) "Type or speak to search your Stream." else "No matching notes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              overscrollEffect = iosOverscroll,
              contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 132.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
              ),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(results, key = { it.note.id }) { hit ->
                SearchResultCard(
                  hit = hit,
                  onClick = { onOpenNote(hit.note.id) },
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

        // Floating Liquid Glass Search Header
        Column(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            LiquidGlassSurface(
              shape = CircleShape,
              blurRadius = 20.dp,
              enableLensRefraction = true,
              modifier = Modifier
                .size(46.dp)
                .iosPressBounce(),
            ) {
              IconButton(onClick = onBack, modifier = Modifier.size(46.dp)) {
                Icon(MurmurIcons.ArrowBack, contentDescription = "Back")
              }
            }

            LiquidGlassSurface(
              shape = RoundedCornerShape(999.dp),
              blurRadius = 20.dp,
              enableLensRefraction = true,
              modifier = Modifier.weight(1f),
            ) {
              OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search thoughts, #tags, tasks…") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = Color.Transparent,
                  unfocusedBorderColor = Color.Transparent,
                  focusedContainerColor = Color.Transparent,
                  unfocusedContainerColor = Color.Transparent,
                ),
                trailingIcon = {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    if (query.isNotEmpty()) {
                      IconButton(onClick = { query = "" }) {
                        Icon(MurmurIcons.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                      }
                    }
                    IconButton(
                      onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                          putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                          putExtra(RecognizerIntent.EXTRA_LANGUAGE, settings.languageTag)
                          putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                          putExtra(RecognizerIntent.EXTRA_PROMPT, "Search notes by voice")
                        }
                        runCatching { voiceSearchLauncher.launch(intent) }.onFailure {
                          scope.launch {
                            snackbarHostState.showSnackbar("Voice search service unavailable on this device")
                          }
                        }
                      },
                    ) {
                      Icon(
                        imageVector = MurmurIcons.Mic,
                        contentDescription = "Voice search",
                        tint = Ember,
                        modifier = Modifier.size(20.dp),
                      )
                    }
                  }
                },
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 4.dp),
          ) {
            SearchFilter.entries.forEach { filter ->
              val selected = filter in activeFilters
              FilterChip(
                selected = selected,
                onClick = {
                  activeFilters = if (selected) activeFilters - filter else activeFilters + filter
                },
                label = { Text(filter.label) },
                modifier = Modifier.iosPressBounce(),
              )
            }

            if (query.isNotBlank() || activeFilters.isNotEmpty()) {
              AssistChip(
                onClick = {
                  val viewLabel = listOfNotNull(
                    query.trim().takeIf { it.isNotEmpty() },
                    activeFilters.joinToString(" · ") { it.label }.takeIf { it.isNotEmpty() },
                  ).joinToString(" · ").take(28)
                  val savedView = SavedView(
                    id = UUID.randomUUID().toString(),
                    name = viewLabel.ifBlank { "Saved view" },
                    query = query.trim(),
                    filters = activeFilters.map { it.name }.toSet(),
                  )
                  scope.launch {
                    container.noteRepository.savePinnedView(savedView)
                    snackbarHostState.showSnackbar("Pinned \"${savedView.name}\" to Stream")
                  }
                },
                leadingIcon = { Icon(MurmurIcons.Pin, null, tint = Mint, modifier = Modifier.size(16.dp)) },
                label = { Text("Pin as view") },
                modifier = Modifier.iosPressBounce(),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SearchResultCard(
  hit: SearchHit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val note = hit.note
  val highlightedTitle = remember(note.title, hit.matchedRangesInTitle) {
    highlightText(note.title, hit.matchedRangesInTitle, MintSoft, Mint)
  }
  val bodyText = remember(note.displayContent) { note.displayContent.replace('\n', ' ') }
  val highlightedBody = remember(note.displayContent, hit.matchedRangesInBody) {
    highlightText(note.displayContent, hit.matchedRangesInBody, MintSoft, Mint)
  }

  LiquidGlassSurface(
    shape = RoundedCornerShape(18.dp),
    enableBackdropBlur = false,
    modifier = modifier
      .fillMaxWidth()
      .iosPressBounce()
      .clickable(onClick = onClick),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = highlightedTitle,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (note.hasAudio) {
          Spacer(Modifier.width(6.dp))
          Icon(
            MurmurIcons.AudioWave,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      if (bodyText.isNotBlank()) {
        Text(
          text = highlightedBody,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (note.tags.isNotEmpty() || note.checklistProgress.hasItems) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (note.checklistProgress.hasItems) {
            MiniChip(
              text = "☑ ${note.checklistProgress.label}",
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
              contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          note.tags.forEach { tag ->
            MiniChip(
              text = "#$tag",
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
              contentColor = Mint,
            )
          }
        }
      }
    }
  }
}

private fun highlightText(
  text: String,
  ranges: List<IntRange>,
  highlightBg: Color,
  highlightFg: Color,
) = buildAnnotatedString {
  if (ranges.isEmpty()) {
    append(text)
    return@buildAnnotatedString
  }
  var cursor = 0
  for (range in ranges) {
    val start = range.first.coerceIn(0, text.length)
    val end = (range.last + 1).coerceIn(start, text.length)
    if (start > cursor) append(text.substring(cursor, start))
    if (end > start) {
      pushStyle(SpanStyle(background = highlightBg, color = highlightFg, fontWeight = FontWeight.SemiBold))
      append(text.substring(start, end))
      pop()
    }
    cursor = end
  }
  if (cursor < text.length) append(text.substring(cursor))
}
