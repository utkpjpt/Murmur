package com.example.murmur.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notes")
data class NoteEntity(
  @PrimaryKey val id: String,
  val encryptedTitle: String,
  val encryptedCleanContent: String,
  val encryptedRawTranscript: String,
  val isCleanViewPreferred: Boolean,
  val encryptedRestructureSummary: String?,
  val wasRestructured: Boolean,
  val tagsJson: String,
  val suggestedTagsJson: String,
  val audioFilePath: String?,
  val audioDurationMs: Long,
  val wordTimestampsJson: String,
  val reminderAtMillis: Long?,
  val reminderLabel: String?,
  val isArchived: Boolean,
  val isCompleted: Boolean,
  val isPinned: Boolean,
  val resurfaceCount: Int,
  val resurfaceDismissed: Boolean,
  val resurfaceSnoozedUntilMillis: Long?,
  val createdAtMillis: Long,
  val updatedAtMillis: Long,
)

@Entity(tableName = "saved_views")
data class SavedViewEntity(
  @PrimaryKey val id: String,
  val name: String,
  val query: String,
  val filtersJson: String,
)
