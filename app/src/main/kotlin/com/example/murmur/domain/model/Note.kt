package com.example.murmur.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class WordTimestamp(
  val word: String,
  val startMs: Long,
  val endMs: Long,
)

data class ChecklistProgress(
  val checked: Int,
  val total: Int,
) {
  val hasItems: Boolean get() = total > 0
  val isAllDone: Boolean get() = total > 0 && checked == total
  val label: String get() = "$checked/$total"
}

enum class CleanupStyle(val label: String, val description: String) {
  LIGHT("Light", "Remove fillers and fix punctuation"),
  FULL("Full", "Clean up, format checklists, and extract reminders"),
}

enum class AudioRetention(val label: String, val days: Int?) {
  OFF("Off (text only)", 0),
  DAYS_7("7 days", 7),
  DAYS_30("30 days", 30),
  FOREVER("Forever", null),
}

enum class ThemeMode(val label: String) {
  DARK("Dark (Ink)"),
  LIGHT("Light (Paper)"),
  SYSTEM("System"),
}

enum class SearchFilter(val label: String) {
  TASKS("Tasks"),
  IDEAS("Ideas"),
  VOICE("Voice"),
  THIS_WEEK("This week"),
}

@Serializable
data class SavedView(
  val id: String,
  val name: String,
  val query: String,
  val filters: Set<String> = emptySet(),
)

data class MurmurSettings(
  val languageTag: String = "en-US",
  val audioRetention: AudioRetention = AudioRetention.DAYS_7,
  val cleanupStyle: CleanupStyle = CleanupStyle.FULL,
  val resurfaceEnabled: Boolean = true,
  val resurfaceHour: Int = 9,
  val resurfaceMinute: Int = 0,
  val themeMode: ThemeMode = ThemeMode.DARK,
  val dynamicColor: Boolean = false,
  val hasAskedNotificationPermission: Boolean = false,
)

data class Note(
  val id: String,
  val title: String,
  val cleanContent: String,
  val rawTranscript: String,
  val isCleanViewPreferred: Boolean = true,
  val restructureSummary: String? = null,
  val wasRestructured: Boolean = false,
  val tags: List<String> = emptyList(),
  val suggestedTags: List<String> = emptyList(),
  val audioFilePath: String? = null,
  val audioDurationMs: Long = 0L,
  val wordTimestamps: List<WordTimestamp> = emptyList(),
  val reminderAtMillis: Long? = null,
  val reminderLabel: String? = null,
  val isArchived: Boolean = false,
  val isCompleted: Boolean = false,
  val isPinned: Boolean = false,
  val resurfaceCount: Int = 0,
  val resurfaceDismissed: Boolean = false,
  val resurfaceSnoozedUntilMillis: Long? = null,
  val createdAtMillis: Long,
  val updatedAtMillis: Long,
) {
  val displayContent: String
    get() = if (isCleanViewPreferred) cleanContent else rawTranscript

  val hasAudio: Boolean
    get() = !audioFilePath.isNullOrBlank() && audioDurationMs > 0L

  val checklistProgress: ChecklistProgress
    get() {
      val lines = displayContent.lines()
      var checked = 0
      var total = 0
      for (line in lines) {
        val trimmed = line.trimStart()
        when {
          trimmed.startsWith("- [x] ", ignoreCase = true) || trimmed == "- [x]" -> {
            checked++
            total++
          }
          trimmed.startsWith("- [ ] ") || trimmed == "- [ ]" -> {
            total++
          }
        }
      }
      return ChecklistProgress(checked = checked, total = total)
    }

  val previewText: String
    get() =
      displayContent
        .lines()
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .joinToString(" · ") { line ->
          line
            .removePrefix("- [x] ")
            .removePrefix("- [X] ")
            .removePrefix("- [ ] ")
            .removePrefix("- ")
            .replace("**", "")
        }
}
