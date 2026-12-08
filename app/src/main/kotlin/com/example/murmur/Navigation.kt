package com.example.murmur

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.murmur.ui.detail.NoteDetailScreen
import com.example.murmur.ui.search.SearchScreen
import com.example.murmur.ui.settings.SettingsScreen
import com.example.murmur.ui.stream.StreamScreen
import com.example.murmur.ui.theme.IosMotion
import com.example.murmur.ui.theme.rememberReducedMotion

@Composable
fun MainNavigation(
  container: AppContainer,
  initialNoteId: String? = null,
) {
  val backStack = rememberNavBackStack(StreamRoute)
  val reduceMotion = rememberReducedMotion()

  LaunchedEffect(initialNoteId) {
    if (!initialNoteId.isNullOrBlank()) {
      backStack.add(NoteDetailRoute(initialNoteId))
    }
  }

  val pushSpec = IosMotion.gate(reduceMotion, IosMotion.pushOffset())
  val fadeSpec = IosMotion.gate(reduceMotion, IosMotion.fade<Float>())

  NavDisplay(
    backStack = backStack,
    onBack = { backStack.removeLastOrNull() },
    transitionSpec = {
      ContentTransform(
        targetContentEnter = slideInHorizontally(animationSpec = pushSpec) { it } + fadeIn(fadeSpec),
        initialContentExit = slideOutHorizontally(animationSpec = pushSpec) { IosMotion.parallaxOffset(it) } +
          fadeOut(fadeSpec),
      )
    },
    popTransitionSpec = {
      ContentTransform(
        targetContentEnter = slideInHorizontally(animationSpec = pushSpec) { IosMotion.parallaxOffset(it) } +
          fadeIn(fadeSpec),
        initialContentExit = slideOutHorizontally(animationSpec = pushSpec) { it } + fadeOut(fadeSpec),
      )
    },
    predictivePopTransitionSpec = {
      ContentTransform(
        targetContentEnter = slideInHorizontally(animationSpec = pushSpec) { IosMotion.parallaxOffset(it) } +
          fadeIn(fadeSpec),
        initialContentExit = slideOutHorizontally(animationSpec = pushSpec) { it } + fadeOut(fadeSpec),
      )
    },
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
