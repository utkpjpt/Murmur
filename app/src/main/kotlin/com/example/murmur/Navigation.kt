package com.example.murmur

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.murmur.ui.detail.NoteDetailScreen
import com.example.murmur.ui.search.SearchScreen
import com.example.murmur.ui.settings.SettingsScreen
import com.example.murmur.ui.stream.StreamScreen

@Composable
fun MainNavigation(
  container: AppContainer,
  initialNoteId: String? = null,
) {
  val backStack = rememberNavBackStack(StreamRoute)

  LaunchedEffect(initialNoteId) {
    if (!initialNoteId.isNullOrBlank()) {
      backStack.add(NoteDetailRoute(initialNoteId))
    }
  }

  NavDisplay(
    backStack = backStack,
    onBack = { backStack.removeLastOrNull() },
    entryProvider = entryProvider {
      entry<StreamRoute> {
        StreamScreen(
          container = container,
          onOpenNote = { noteId -> backStack.add(NoteDetailRoute(noteId)) },
          onOpenSearch = { q, filters ->
            backStack.add(SearchRoute(initialQuery = q, initialFilters = filters.toList()))
          },
          onOpenSettings = { backStack.add(SettingsRoute) },
        )
      }
      entry<NoteDetailRoute> { route ->
        NoteDetailScreen(
          noteId = route.noteId,
          container = container,
          onBack = { backStack.removeLastOrNull() },
        )
      }
      entry<SearchRoute> { route ->
        SearchScreen(
          container = container,
          initialQuery = route.initialQuery,
          initialFilters = route.initialFilters.toSet(),
          onBack = { backStack.removeLastOrNull() },
          onOpenNote = { noteId -> backStack.add(NoteDetailRoute(noteId)) },
        )
      }
      entry<SettingsRoute> {
        SettingsScreen(
          container = container,
          onBack = { backStack.removeLastOrNull() },
        )
      }
    },
  )
}
