package com.example.murmur.data.backup

import com.example.murmur.domain.model.Note
import com.example.murmur.domain.model.SavedView
import com.example.murmur.domain.model.WordTimestamp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupNoteDto(
  val id: String,
  val title: String,
  val cleanContent: String,
  val rawTranscript: String,
  val isCleanViewPreferred: Boolean = true,
  val restructureSummary: String? = null,
  val wasRestructured: Boolean = false,
  val tags: List<String> = emptyList(),
  val suggestedTags: List<String> = emptyList(),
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
)

@Serializable
data class MurmurBackupPayload(
  val version: Int = 1,
  val exportedAtMillis: Long,
  val notes: List<BackupNoteDto>,
  val savedViews: List<SavedView> = emptyList(),
)

object BackupManager {
  private val json = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)

  fun noteToMarkdown(note: Note): String = buildString {
    appendLine("# ${note.title}")
    val created = Instant.ofEpochMilli(note.createdAtMillis).atZone(ZoneId.systemDefault()).format(dateFormatter)
    appendLine("_Captured ${created}_")
    if (note.tags.isNotEmpty()) {
      appendLine()
      appendLine(note.tags.joinToString(" ") { "#$it" })
    }
    if (!note.reminderLabel.isNullOrBlank()) {
      appendLine()
      appendLine("Reminder: ${note.reminderLabel}")
    }
    appendLine()
    appendLine(note.displayContent)
    if (note.rawTranscript.isNotBlank() && note.rawTranscript != note.cleanContent) {
      appendLine()
      appendLine("---")
      appendLine("<details><summary>Raw transcript</summary>")
      appendLine()
      appendLine(note.rawTranscript)
      appendLine("</details>")
    }
  }

  fun exportAllMarkdown(notes: List<Note>): String {
    if (notes.isEmpty()) return "# Murmur Notes\n\n_No notes yet._\n"
    return buildString {
      appendLine("# Murmur Export")
      appendLine()
      notes.forEachIndexed { index, note ->
        if (index > 0) appendLine("\n---\n")
        append(noteToMarkdown(note))
      }
    }
  }

  fun exportBackupJson(
    notes: List<Note>,
    savedViews: List<SavedView>,
    nowMillis: Long = System.currentTimeMillis(),
  ): String {
    val payload = MurmurBackupPayload(
      exportedAtMillis = nowMillis,
      notes = notes.map { it.toBackupDto() },
      savedViews = savedViews,
    )
    return json.encodeToString(payload)
  }

  fun parseBackupJson(rawJson: String): Result<Pair<List<Note>, List<SavedView>>> = runCatching {
    val payload = json.decodeFromString<MurmurBackupPayload>(rawJson)
    val notes = payload.notes.map { it.toDomain() }
    notes to payload.savedViews
  }

  private fun Note.toBackupDto() = BackupNoteDto(
    id = id,
    title = title,
    cleanContent = cleanContent,
    rawTranscript = rawTranscript,
    isCleanViewPreferred = isCleanViewPreferred,
    restructureSummary = restructureSummary,
    wasRestructured = wasRestructured,
    tags = tags,
    suggestedTags = suggestedTags,
    audioDurationMs = audioDurationMs,
    wordTimestamps = wordTimestamps,
    reminderAtMillis = reminderAtMillis,
    reminderLabel = reminderLabel,
    isArchived = isArchived,
    isCompleted = isCompleted,
    isPinned = isPinned,
    resurfaceCount = resurfaceCount,
    resurfaceDismissed = resurfaceDismissed,
    resurfaceSnoozedUntilMillis = resurfaceSnoozedUntilMillis,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

  private fun BackupNoteDto.toDomain() = Note(
    id = id,
    title = title,
    cleanContent = cleanContent,
    rawTranscript = rawTranscript,
    isCleanViewPreferred = isCleanViewPreferred,
    restructureSummary = restructureSummary,
    wasRestructured = wasRestructured,
    tags = tags,
    suggestedTags = suggestedTags,
    audioFilePath = null,
    audioDurationMs = audioDurationMs,
    wordTimestamps = wordTimestamps,
    reminderAtMillis = reminderAtMillis,
    reminderLabel = reminderLabel,
    isArchived = isArchived,
    isCompleted = isCompleted,
    isPinned = isPinned,
    resurfaceCount = resurfaceCount,
    resurfaceDismissed = resurfaceDismissed,
    resurfaceSnoozedUntilMillis = resurfaceSnoozedUntilMillis,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )
}
