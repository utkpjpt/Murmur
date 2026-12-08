package com.example.murmur.domain.resurface

import com.example.murmur.domain.model.Note
import java.util.concurrent.TimeUnit

data class ResurfaceCandidate(
  val note: Note,
  val reason: String,
  val score: Int,
)

/**
 * Selects up to [maxCards] notes worth bringing back in the Stream's "Remember this?" Resurface card.
 * Respects dismissed ("Not useful") and snoozed ("Later") states so Murmur never nags.
 */
object ResurfaceSelector {

  private const val MIN_AGE_HOURS = 8L
  private const val DAY_MS = 86_400_000L

  fun select(
    notes: List<Note>,
    nowMillis: Long = System.currentTimeMillis(),
    maxCards: Int = 3,
  ): List<ResurfaceCandidate> {
    return notes
      .asSequence()
      .filter { note ->
        !note.isArchived &&
          !note.isCompleted &&
          !note.resurfaceDismissed &&
          (note.resurfaceSnoozedUntilMillis == null || note.resurfaceSnoozedUntilMillis <= nowMillis) &&
          (nowMillis - note.createdAtMillis) >= TimeUnit.HOURS.toMillis(MIN_AGE_HOURS)
      }
      .mapNotNull { note -> scoreNote(note, nowMillis) }
      .sortedWith(compareByDescending<ResurfaceCandidate> { it.score }.thenByDescending { it.note.createdAtMillis })
      .take(maxCards)
      .toList()
  }

  private fun scoreNote(note: Note, nowMillis: Long): ResurfaceCandidate? {
    val ageMs = nowMillis - note.createdAtMillis
    val ageDays = (ageMs / DAY_MS).toInt()
    val progress = note.checklistProgress
    val hasUnfinishedTasks = progress.hasItems && !progress.isAllDone
    val isIdea = note.tags.any { it.equals("idea", ignoreCase = true) } ||
      note.suggestedTags.any { it.equals("idea", ignoreCase = true) }
    val isOneYearAnniversary = ageDays in 358..372

    val baseScore: Int
    val reason: String

    when {
      hasUnfinishedTasks -> {
        baseScore = 100 - (note.resurfaceCount * 10)
        val ageLabel = formatAge(ageMs)
        reason = "Unfinished task (${progress.label}) · $ageLabel"
      }
      isOneYearAnniversary -> {
        baseScore = 95 - (note.resurfaceCount * 10)
        reason = "From this week last year"
      }
      isIdea && ageDays >= 2 -> {
        baseScore = 80 - (note.resurfaceCount * 10)
        reason = "Idea from ${formatAge(ageMs)}"
      }
      ageDays >= 3 -> {
        baseScore = 60 - (note.resurfaceCount * 10)
        reason = "Captured ${formatAge(ageMs)}"
      }
      else -> return null
    }

    if (baseScore <= 0) return null
    return ResurfaceCandidate(note = note, reason = reason, score = baseScore)
  }

  fun formatAge(ageMs: Long): String {
    val hours = TimeUnit.MILLISECONDS.toHours(ageMs)
    val days = TimeUnit.MILLISECONDS.toDays(ageMs)
    return when {
      hours < 24 -> "${hours.coerceAtLeast(1)}h ago"
      days == 1L -> "yesterday"
      days < 30 -> "$days days ago"
      days < 365 -> "${days / 30} mo ago"
      else -> "${days / 365}y ago"
    }
  }
}
