package com.example.murmur.domain.search

import com.example.murmur.data.backup.BackupManager
import com.example.murmur.domain.model.Note
import com.example.murmur.domain.model.SavedView
import com.example.murmur.domain.model.SearchFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteSearchAndBackupTest {

  private val now = 1_796_000_000_000L

  @Test
  fun searchMatchesQueryHighlightRangesAndFilters() {
    val notes = listOf(
      Note(
        id = "1",
        title = "Podcast budget idea",
        cleanContent = "Keep microphone budget under 100",
        rawTranscript = "Keep microphone budget under 100",
        tags = listOf("idea"),
        audioFilePath = "/tmp/a.wav",
        audioDurationMs = 5000L,
        createdAtMillis = now - 1000L,
        updatedAtMillis = now - 1000L,
      ),
      Note(
        id = "2",
        title = "Groceries",
        cleanContent = "- [ ] Milk\n- [ ] Eggs",
        rawTranscript = "",
        tags = listOf("shopping"),
        createdAtMillis = now - 20_000_000_000L,
        updatedAtMillis = now - 20_000_000_000L,
      ),
    )

    val hits = NoteSearchEngine.search(
      notes = notes,
      query = "budget",
      activeFilters = setOf(SearchFilter.IDEAS, SearchFilter.VOICE, SearchFilter.THIS_WEEK),
      nowMillis = now,
    )

    assertEquals(1, hits.size)
    assertEquals("1", hits.first().note.id)
    assertTrue(hits.first().matchedRangesInTitle.isNotEmpty())
    assertTrue(hits.first().matchedRangesInBody.isNotEmpty())
  }

  @Test
  fun backupJsonRoundTrip_andMarkdownExport_preserveFields() {
    val note = Note(
      id = "n1",
      title = "Groceries",
      cleanContent = "- [ ] Milk",
      rawTranscript = "um groceries milk",
      tags = listOf("shopping"),
      reminderAtMillis = now + 3600_000L,
      reminderLabel = "Today, 6:00 PM",
      createdAtMillis = now,
      updatedAtMillis = now,
    )
    val view = SavedView(id = "v1", name = "Tasks", query = "", filters = setOf("TASKS"))

    val json = BackupManager.exportBackupJson(listOf(note), listOf(view), now)
    val parsed = BackupManager.parseBackupJson(json).getOrThrow()

    assertEquals(1, parsed.first.size)
    assertEquals("Groceries", parsed.first.first().title)
    assertEquals("Today, 6:00 PM", parsed.first.first().reminderLabel)
    assertEquals(1, parsed.second.size)

    val md = BackupManager.noteToMarkdown(note)
    assertTrue(md.contains("# Groceries"))
    assertTrue(md.contains("- [ ] Milk"))
    assertTrue(md.contains("#shopping"))
  }
}
