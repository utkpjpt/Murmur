package com.example.murmur.data.repository

import com.example.murmur.data.crypto.TextEncryptor
import com.example.murmur.data.db.NoteDao
import com.example.murmur.data.db.NoteEntity
import com.example.murmur.data.db.SavedViewEntity
import com.example.murmur.domain.model.AudioRetention
import com.example.murmur.domain.model.CleanupStyle
import com.example.murmur.domain.model.Note
import com.example.murmur.domain.model.SavedView
import com.example.murmur.domain.model.WordTimestamp
import com.example.murmur.domain.structuring.VoiceStructurer
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class NoteRepository(
  private val noteDao: NoteDao,
  private val encryptor: TextEncryptor,
  private val onDataChanged: () -> Unit = {},
) {
  private val json = Json { ignoreUnknownKeys = true }

  val notes: Flow<List<Note>> = noteDao.observeAll().map { entities ->
    entities.map { it.toDomain() }
  }

  val savedViews: Flow<List<SavedView>> = noteDao.observeSavedViews().map { views ->
    views.map { it.toDomain() }
  }

  fun observeNote(id: String): Flow<Note?> = noteDao.observeById(id).map { it?.toDomain() }

  suspend fun getAllNotes(): List<Note> = withContext(Dispatchers.IO) {
    noteDao.getAll().map { it.toDomain() }
  }

  suspend fun getNoteById(id: String): Note? = withContext(Dispatchers.IO) {
    noteDao.getById(id)?.toDomain()
  }

  suspend fun createVoiceNote(
    rawTranscript: String,
    cleanupStyle: CleanupStyle,
    audioFilePath: String?,
    audioDurationMs: Long,
    wordTimestamps: List<WordTimestamp>,
    nowMillis: Long = System.currentTimeMillis(),
  ): Note = withContext(Dispatchers.IO) {
    val draft = VoiceStructurer.structure(
      rawTranscript = rawTranscript,
      cleanupStyle = cleanupStyle,
      nowMillis = nowMillis,
    )
    val note = Note(
      id = UUID.randomUUID().toString(),
      title = draft.title,
      cleanContent = draft.cleanContent,
      rawTranscript = draft.rawTranscript,
      isCleanViewPreferred = true,
      restructureSummary = draft.restructureSummary,
      wasRestructured = draft.wasRestructured,
      tags = emptyList(),
      suggestedTags = draft.suggestedTags,
      audioFilePath = audioFilePath,
      audioDurationMs = audioDurationMs,
      wordTimestamps = wordTimestamps,
      reminderAtMillis = draft.reminderAtMillis,
      reminderLabel = draft.reminderLabel,
      createdAtMillis = nowMillis,
      updatedAtMillis = nowMillis,
    )
    noteDao.upsert(note.toEntity())
    onDataChanged()
    note
  }

  suspend fun createTypedNote(
    title: String,
    content: String,
    tags: List<String> = emptyList(),
    nowMillis: Long = System.currentTimeMillis(),
  ): Note = withContext(Dispatchers.IO) {
    val resolvedTitle = title.trim().ifBlank {
      content.lines().firstOrNull { it.isNotBlank() }
        ?.removePrefix("- [ ] ")
        ?.removePrefix("- [x] ")
        ?.removePrefix("- ")
        ?.replace("**", "")
        ?.take(42)
        ?: "Quick note"
    }
    val note = Note(
      id = UUID.randomUUID().toString(),
      title = resolvedTitle,
      cleanContent = content,
      rawTranscript = content,
      isCleanViewPreferred = true,
      wasRestructured = false,
      tags = tags,
      createdAtMillis = nowMillis,
      updatedAtMillis = nowMillis,
    )
    noteDao.upsert(note.toEntity())
    onDataChanged()
    note
  }

  suspend fun saveNote(note: Note) = withContext(Dispatchers.IO) {
    noteDao.upsert(note.copy(updatedAtMillis = System.currentTimeMillis()).toEntity())
    onDataChanged()
  }

  suspend fun restoreDeletedNote(note: Note) = withContext(Dispatchers.IO) {
    noteDao.upsert(note.toEntity())
    onDataChanged()
  }

  suspend fun toggleChecklistLine(noteId: String, lineIndex: Int) = withContext(Dispatchers.IO) {
    val note = noteDao.getById(noteId)?.toDomain() ?: return@withContext
    val targetText = note.displayContent
    val lines = targetText.lines().toMutableList()
    if (lineIndex !in lines.indices) return@withContext

    val line = lines[lineIndex]
    val leading = line.takeWhile { it == ' ' || it == '\t' }
    val trimmed = line.substring(leading.length)
    val toggled = when {
      trimmed.startsWith("- [ ] ") -> "$leading- [x] ${trimmed.removePrefix("- [ ] ")}"
      trimmed == "- [ ]" -> "$leading- [x]"
      trimmed.startsWith("- [x] ", ignoreCase = true) -> "$leading- [ ] ${trimmed.drop(6)}"
      trimmed.equals("- [x]", ignoreCase = true) -> "$leading- [ ]"
      else -> line
    }
    lines[lineIndex] = toggled
    val updatedText = lines.joinToString("\n")
    val updatedNote = if (note.isCleanViewPreferred) {
      note.copy(cleanContent = updatedText, updatedAtMillis = System.currentTimeMillis())
    } else {
      note.copy(rawTranscript = updatedText, updatedAtMillis = System.currentTimeMillis())
    }
    noteDao.upsert(updatedNote.toEntity())
    onDataChanged()
  }

  suspend fun undoRestructure(noteId: String) = withContext(Dispatchers.IO) {
    val note = noteDao.getById(noteId)?.toDomain() ?: return@withContext
    if (note.rawTranscript.isBlank()) return@withContext
    val reverted = note.copy(
      cleanContent = note.rawTranscript,
      isCleanViewPreferred = false,
      wasRestructured = false,
      restructureSummary = null,
      reminderAtMillis = null,
      reminderLabel = null,
      updatedAtMillis = System.currentTimeMillis(),
    )
    noteDao.upsert(reverted.toEntity())
    onDataChanged()
  }

  suspend fun acceptSuggestedTag(noteId: String, tag: String) = withContext(Dispatchers.IO) {
    val note = noteDao.getById(noteId)?.toDomain() ?: return@withContext
    val updated = note.copy(
      tags = (note.tags + tag).distinct(),
      suggestedTags = note.suggestedTags.filterNot { it.equals(tag, ignoreCase = true) },
      updatedAtMillis = System.currentTimeMillis(),
    )
    noteDao.upsert(updated.toEntity())
    onDataChanged()
  }

  suspend fun dismissSuggestedTag(noteId: String, tag: String) = withContext(Dispatchers.IO) {
    val note = noteDao.getById(noteId)?.toDomain() ?: return@withContext
    val updated = note.copy(
      suggestedTags = note.suggestedTags.filterNot { it.equals(tag, ignoreCase = true) },
      updatedAtMillis = System.currentTimeMillis(),
    )
    noteDao.upsert(updated.toEntity())
    onDataChanged()
  }

  suspend fun markCompletedOrArchived(noteId: String, completed: Boolean) = withContext(Dispatchers.IO) {
    val note = noteDao.getById(noteId)?.toDomain() ?: return@withContext
    noteDao.upsert(
      note.copy(
        isCompleted = completed,
        isArchived = completed,
        updatedAtMillis = System.currentTimeMillis(),
      ).toEntity(),
    )
    onDataChanged()
  }

  suspend fun handleResurfaceDone(noteId: String) = withContext(Dispatchers.IO) {
    val note = noteDao.getById(noteId)?.toDomain() ?: return@withContext
    val checkedAll = note.cleanContent.lines().joinToString("\n") { line ->
      val t = line.trimStart()
      val lead = line.take(line.length - t.length)
      if (t.startsWith("- [ ] ")) "$lead- [x] ${t.removePrefix("- [ ] ")}" else line
    }
    noteDao.upsert(
      note.copy(
        cleanContent = checkedAll,
        isCompleted = true,
        resurfaceDismissed = true,
        updatedAtMillis = System.currentTimeMillis(),
      ).toEntity(),
    )
    onDataChanged()
  }

  suspend fun handleResurfaceLater(noteId: String, nowMillis: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
    val note = noteDao.getById(noteId)?.toDomain() ?: return@withContext
    noteDao.upsert(
      note.copy(
        resurfaceCount = note.resurfaceCount + 1,
        resurfaceSnoozedUntilMillis = nowMillis + TimeUnit.DAYS.toMillis(2),
      ).toEntity(),
    )
  }

  suspend fun handleResurfaceNotUseful(noteId: String) = withContext(Dispatchers.IO) {
    val note = noteDao.getById(noteId)?.toDomain() ?: return@withContext
    noteDao.upsert(note.copy(resurfaceDismissed = true).toEntity())
  }

  suspend fun deleteNote(id: String) = withContext(Dispatchers.IO) {
    val note = noteDao.getById(id)?.toDomain()
    note?.audioFilePath?.let { path -> runCatching { File(path).delete() } }
    noteDao.deleteById(id)
    onDataChanged()
  }

  suspend fun deleteNotes(ids: List<String>) = withContext(Dispatchers.IO) {
    for (id in ids) {
      val note = noteDao.getById(id)?.toDomain()
      note?.audioFilePath?.let { path -> runCatching { File(path).delete() } }
    }
    noteDao.deleteByIds(ids)
    onDataChanged()
  }

  suspend fun archiveNotes(ids: List<String>) = withContext(Dispatchers.IO) {
    for (id in ids) {
      val note = noteDao.getById(id)?.toDomain() ?: continue
      noteDao.upsert(note.copy(isArchived = true, isCompleted = true).toEntity())
    }
    onDataChanged()
  }

  suspend fun savePinnedView(view: SavedView) = withContext(Dispatchers.IO) {
    noteDao.upsertSavedView(
      SavedViewEntity(
        id = view.id,
        name = view.name,
        query = view.query,
        filtersJson = json.encodeToString(view.filters.toList()),
      ),
    )
  }

  suspend fun deleteSavedView(id: String) = withContext(Dispatchers.IO) {
    noteDao.deleteSavedView(id)
  }

  suspend fun importBackup(notes: List<Note>, views: List<SavedView>) = withContext(Dispatchers.IO) {
    noteDao.upsertAll(notes.map { it.toEntity() })
    for (v in views) {
      noteDao.upsertSavedView(
        SavedViewEntity(
          id = v.id,
          name = v.name,
          query = v.query,
          filtersJson = json.encodeToString(v.filters.toList()),
        ),
      )
    }
    onDataChanged()
  }

  suspend fun pruneExpiredAudio(retention: AudioRetention, nowMillis: Long = System.currentTimeMillis()): Int =
    withContext(Dispatchers.IO) {
      val days = retention.days ?: return@withContext 0
      val cutoffMillis = if (days == 0) Long.MAX_VALUE else nowMillis - TimeUnit.DAYS.toMillis(days.toLong())
      var deletedCount = 0
      val all = noteDao.getAll().map { it.toDomain() }
      for (note in all) {
        val path = note.audioFilePath ?: continue
        if (note.createdAtMillis <= cutoffMillis) {
          runCatching { File(path).delete() }
          noteDao.upsert(
            note.copy(
              audioFilePath = null,
              audioDurationMs = 0L,
              wordTimestamps = emptyList(),
            ).toEntity(),
          )
          deletedCount++
        }
      }
      if (deletedCount > 0) onDataChanged()
      deletedCount
    }

  private fun NoteEntity.toDomain(): Note {
    val tags = runCatching { json.decodeFromString<List<String>>(tagsJson) }.getOrDefault(emptyList())
    val suggested = runCatching { json.decodeFromString<List<String>>(suggestedTagsJson) }.getOrDefault(emptyList())
    val timestamps = runCatching { json.decodeFromString<List<WordTimestamp>>(wordTimestampsJson) }.getOrDefault(emptyList())
    return Note(
      id = id,
      title = encryptor.decrypt(encryptedTitle),
      cleanContent = encryptor.decrypt(encryptedCleanContent),
      rawTranscript = encryptor.decrypt(encryptedRawTranscript),
      isCleanViewPreferred = isCleanViewPreferred,
      restructureSummary = encryptedRestructureSummary?.let { encryptor.decrypt(it) },
      wasRestructured = wasRestructured,
      tags = tags,
      suggestedTags = suggested,
      audioFilePath = audioFilePath,
      audioDurationMs = audioDurationMs,
      wordTimestamps = timestamps,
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

  private fun Note.toEntity(): NoteEntity = NoteEntity(
    id = id,
    encryptedTitle = encryptor.encrypt(title),
    encryptedCleanContent = encryptor.encrypt(cleanContent),
    encryptedRawTranscript = encryptor.encrypt(rawTranscript),
    isCleanViewPreferred = isCleanViewPreferred,
    encryptedRestructureSummary = restructureSummary?.let { encryptor.encrypt(it) },
    wasRestructured = wasRestructured,
    tagsJson = json.encodeToString(tags),
    suggestedTagsJson = json.encodeToString(suggestedTags),
    audioFilePath = audioFilePath,
    audioDurationMs = audioDurationMs,
    wordTimestampsJson = json.encodeToString(wordTimestamps),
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

  private fun SavedViewEntity.toDomain(): SavedView {
    val filters = runCatching { json.decodeFromString<List<String>>(filtersJson) }.getOrDefault(emptyList()).toSet()
    return SavedView(id = id, name = name, query = query, filters = filters)
  }
}
