package com.example.murmur.domain.resurface

import com.example.murmur.domain.model.Note
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResurfaceSelectorTest {

  private val now = 1_796_000_000_000L

  private fun note(
    id: String,
    ageDays: Long,
    content: String = "Some thought",
    tags: List<String> = emptyList(),
    dismissed: Boolean = false,
    snoozedUntil: Long? = null,
    archived: Boolean = false,
  ) = Note(
    id = id,
    title = "Note $id",
    cleanContent = content,
    rawTranscript = content,
    tags = tags,
    resurfaceDismissed = dismissed,
    resurfaceSnoozedUntilMillis = snoozedUntil,
    isArchived = archived,
    createdAtMillis = now - TimeUnit.DAYS.toMillis(ageDays),
    updatedAtMillis = now - TimeUnit.DAYS.toMillis(ageDays),
  )

  @Test
  fun prioritizesUnfinishedTasksAndIgnoresDismissedOrSnoozed() {
    val notes = listOf(
      note("dismissed", ageDays = 3, content = "- [ ] Call plumber", dismissed = true),
      note("snoozed", ageDays = 3, content = "- [ ] Pay rent", snoozedUntil = now + 60_000L),
      note("archived", ageDays = 3, content = "- [ ] Old task", archived = true),
      note("idea", ageDays = 4, content = "App idea", tags = listOf("idea")),
      note("task", ageDays = 2, content = "- [ ] Call plumber\n- [x] Buy tape"),
    )

    val selected = ResurfaceSelector.select(notes, nowMillis = now, maxCards = 3)
    assertEquals(listOf("task", "idea"), selected.map { it.note.id })
    assertTrue(selected.first().reason.contains("1/2"))
  }

  @Test
  fun selectsOneYearAnniversaryNote() {
    val notes = listOf(
      note("last_year", ageDays = 365, content = "Walk by the river"),
    )
    val selected = ResurfaceSelector.select(notes, nowMillis = now)
    assertEquals(1, selected.size)
    assertEquals("From this week last year", selected.first().reason)
  }
}
