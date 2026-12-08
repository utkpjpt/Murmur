package com.example.murmur

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object StreamRoute : NavKey

@Serializable data class NoteDetailRoute(val noteId: String) : NavKey

@Serializable data class SearchRoute(
  val initialQuery: String? = null,
  val initialFilters: List<String> = emptyList(),
) : NavKey

@Serializable data object SettingsRoute : NavKey
