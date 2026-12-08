package com.example.murmur.domain.search

import com.example.murmur.domain.model.Note
import com.example.murmur.domain.model.SearchFilter

data class SearchHit(
  val note: Note,
  val matchedRangesInTitle: List<IntRange>,
  val matchedRangesInBody: List<IntRange>,
  val relevanceScore: Int,
)

/**
 * Fast, privacy-preserving in-memory search & filter engine over decrypted notes.
 * Supports multi-term queries, #tag matching, filter chips, and matched-word ranges for highlighting.
 */
object NoteSearchEngine {

  private const val WEEK_MS = 7L * 86_400_000L

  fun search(
    notes: List<Note>,
    query: String,
    activeFilters: Set<SearchFilter>,
    nowMillis: Long = System.currentTimeMillis(),
  ): List<SearchHit> {
    val trimmedQuery = query.trim()
    val terms = trimmedQuery
      .split(Regex("""\s+"""))
      .map { it.trim() }
      .filter { it.isNotEmpty() }

    return notes
      .asSequence()
      .filter { !it.isArchived }
      .filter { note -> matchesFilters(note, activeFilters, nowMillis) }
      .mapNotNull { note ->
        if (terms.isEmpty()) {
          SearchHit(
            note = note,
            matchedRangesInTitle = emptyList(),
            matchedRangesInBody = emptyList(),
            relevanceScore = 1,
          )
        } else {
          scoreMatch(note, terms)
        }
      }
      .sortedWith(compareByDescending<SearchHit> { it.relevanceScore }.thenByDescending { it.note.updatedAtMillis })
      .toList()
  }

  private fun matchesFilters(
    note: Note,
    filters: Set<SearchFilter>,
    nowMillis: Long,
  ): Boolean {
    if (filters.isEmpty()) return true
    for (filter in filters) {
      val passes = when (filter) {
        SearchFilter.TASKS ->
          note.checklistProgress.hasItems ||
            note.tags.any { it.equals("todo", ignoreCase = true) } ||
            note.reminderAtMillis != null
        SearchFilter.IDEAS ->
          note.tags.any { it.equals("idea", ignoreCase = true) } ||
            note.suggestedTags.any { it.equals("idea", ignoreCase = true) }
        SearchFilter.VOICE -> note.hasAudio || note.rawTranscript.isNotBlank()
        SearchFilter.THIS_WEEK -> (nowMillis - note.createdAtMillis) <= WEEK_MS
      }
      if (!passes) return false
    }
    return true
  }

  private fun scoreMatch(note: Note, terms: List<String>): SearchHit? {
    val title = note.title
    val body = note.displayContent
    val tagBlob = (note.tags + note.suggestedTags).joinToString(" ") { "#$it" }

    val titleRanges = mutableListOf<IntRange>()
    val bodyRanges = mutableListOf<IntRange>()
    var score = 0

    for (term in terms) {
      val normalized = term.removePrefix("#")
      var termMatched = false

      findAllRanges(title, normalized).forEach {
        titleRanges += it
        score += 10
        termMatched = true
      }
      findAllRanges(body, normalized).forEach {
        bodyRanges += it
        score += 4
        termMatched = true
      }
      if (tagBlob.contains(normalized, ignoreCase = true)) {
        score += 8
        termMatched = true
      }

      if (!termMatched) return null
    }

    return SearchHit(
      note = note,
      matchedRangesInTitle = mergeRanges(titleRanges),
      matchedRangesInBody = mergeRanges(bodyRanges),
      relevanceScore = score,
    )
  }

  private fun findAllRanges(text: String, needle: String): List<IntRange> {
    if (needle.isEmpty()) return emptyList()
    val ranges = mutableListOf<IntRange>()
    var idx = text.indexOf(needle, ignoreCase = true)
    while (idx >= 0) {
      ranges += idx until (idx + needle.length)
      idx = text.indexOf(needle, startIndex = idx + needle.length, ignoreCase = true)
    }
    return ranges
  }

  private fun mergeRanges(ranges: List<IntRange>): List<IntRange> {
    if (ranges.size <= 1) return ranges
    val sorted = ranges.sortedBy { it.first }
    val merged = mutableListOf(sorted.first())
    for (r in sorted.drop(1)) {
      val last = merged.last()
      if (r.first <= last.last + 1) {
        merged[merged.lastIndex] = last.first..maxOf(last.last, r.last)
      } else {
        merged += r
      }
    }
    return merged
  }
}
