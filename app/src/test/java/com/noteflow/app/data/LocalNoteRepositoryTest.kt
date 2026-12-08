package com.noteflow.app.data

import com.noteflow.app.model.PaperTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalNoteRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun workspace_startsImmediatelyWithSeededNotesAndNoLogin() {
        val dbFile = tempFolder.newFile("workspace.json").apply { delete() }
        val repo = LocalNoteRepository(dbFile)
        val snap = repo.workspace.value
        assertTrue(snap.notes.isNotEmpty())
        assertTrue(snap.folders.isNotEmpty())
        assertTrue(dbFile.exists())
    }

    @Test
    fun createUpdateTrashRestoreAndPersist_roundTripsCleanly() {
        val dbFile = tempFolder.newFile("workspace2.json").apply { delete() }
        val repo = LocalNoteRepository(dbFile)

        val folder = repo.createFolder("Math")
        val created = repo.createNote(folderId = folder.id, template = PaperTemplate.GRID)
        repo.updateNote(created.id) { it.copy(markdownBody = "# Calculus\n- Derivative: Instantaneous rate of change.") }

        val updated = repo.getNote(created.id)
        assertNotNull(updated)
        assertEquals("Calculus", updated!!.title)

        repo.moveToTrash(created.id)
        assertTrue(repo.getNote(created.id)!!.isTrashed)

        repo.restoreFromTrash(created.id)
        assertFalse(repo.getNote(created.id)!!.isTrashed)

        // Reload from disk to confirm atomic JSON persistence
        val reloaded = LocalNoteRepository(dbFile)
        val fromDisk = reloaded.getNote(created.id)
        assertNotNull(fromDisk)
        assertEquals("Calculus", fromDisk!!.title)
        assertEquals(PaperTemplate.GRID, fromDisk.pages.first().template)

        reloaded.deleteFolder(folder.id)
        assertNull(reloaded.getNote(created.id)!!.folderId)
    }
}
