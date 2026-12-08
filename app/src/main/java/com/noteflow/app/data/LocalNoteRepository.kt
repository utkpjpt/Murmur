package com.noteflow.app.data

import android.content.Context
import com.noteflow.app.engine.LocalStudyEngine
import com.noteflow.app.model.AppPreferences
import com.noteflow.app.model.Flashcard
import com.noteflow.app.model.Folder
import com.noteflow.app.model.InkStroke
import com.noteflow.app.model.NoteDocument
import com.noteflow.app.model.NotePage
import com.noteflow.app.model.NoteSource
import com.noteflow.app.model.PaperTemplate
import com.noteflow.app.model.SourceKind
import com.noteflow.app.model.StrokePoint
import com.noteflow.app.model.TextBlock
import com.noteflow.app.model.ToolType
import com.noteflow.app.model.WorkspaceSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.UUID

interface NoteRepository {
    val workspace: StateFlow<WorkspaceSnapshot>
    fun createNote(
        title: String? = null,
        folderId: String? = null,
        template: PaperTemplate? = null,
        initialMarkdown: String = "",
        initialPages: List<NotePage>? = null,
        initialSources: List<NoteSource> = emptyList()
    ): NoteDocument

    fun getNote(noteId: String): NoteDocument?
    fun updateNote(noteId: String, transform: (NoteDocument) -> NoteDocument)
    fun togglePin(noteId: String)
    fun moveToTrash(noteId: String)
    fun restoreFromTrash(noteId: String)
    fun deleteForever(noteId: String)
    fun emptyTrash()
    fun createFolder(name: String, colorArgb: Long = 0xFF2563EB): Folder
    fun deleteFolder(folderId: String)
    fun updatePreferences(transform: (AppPreferences) -> AppPreferences)
    fun generateStudyKit(noteId: String)
    fun toggleFlashcardMastered(noteId: String, cardId: String)
}

class LocalNoteRepository(private val storageFile: File?) : NoteRepository {

    constructor(context: Context) : this(File(context.filesDir, "noteflow_workspace.json"))

    private val _workspace = MutableStateFlow(loadOrSeed())
    override val workspace: StateFlow<WorkspaceSnapshot> = _workspace.asStateFlow()

    private fun loadOrSeed(): WorkspaceSnapshot {
        val file = storageFile
        if (file != null && file.exists()) {
            val loaded = runCatching {
                NoteJsonCodec.decode(file.readText())
            }.getOrNull()
            if (loaded != null) return loaded
        }
        return seedInitialWorkspace().also { persist(it) }
    }

    private fun persist(snapshot: WorkspaceSnapshot) {
        val file = storageFile ?: return
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(NoteJsonCodec.encode(snapshot))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }

    private fun commit(transform: (WorkspaceSnapshot) -> WorkspaceSnapshot) {
        _workspace.update { current ->
            transform(current).also { persist(it) }
        }
    }

    override fun createNote(
        title: String?,
        folderId: String?,
        template: PaperTemplate?,
        initialMarkdown: String,
        initialPages: List<NotePage>?,
        initialSources: List<NoteSource>
    ): NoteDocument {
        val prefs = _workspace.value.preferences
        val now = System.currentTimeMillis()
        val chosenTitle = title?.takeIf { it.isNotBlank() }
            ?: "Untitled Note ${_workspace.value.notes.size + 1}"
        val note = NoteDocument(
            id = UUID.randomUUID().toString(),
            title = chosenTitle,
            folderId = folderId,
            createdAt = now,
            updatedAt = now,
            markdownBody = initialMarkdown,
            pages = initialPages ?: listOf(NotePage(0, template ?: prefs.defaultTemplate)),
            sources = initialSources
        )
        commit { snap ->
            snap.copy(notes = listOf(note) + snap.notes)
        }
        return note
    }

    override fun getNote(noteId: String): NoteDocument? =
        _workspace.value.notes.firstOrNull { it.id == noteId }

    override fun updateNote(noteId: String, transform: (NoteDocument) -> NoteDocument) {
        commit { snap ->
            snap.copy(
                notes = snap.notes.map { note ->
                    if (note.id == noteId) {
                        val updated = transform(note)
                        val autoTitle = if (snap.preferences.autoNameNotes &&
                            updated.title.startsWith("Untitled Note") &&
                            updated.markdownBody.isNotBlank()
                        ) {
                            updated.markdownBody.lines()
                                .firstOrNull { it.isNotBlank() }
                                ?.trimStart('#', '-', '*', ' ')
                                ?.take(40)
                                ?.takeIf { it.isNotBlank() }
                                ?: updated.title
                        } else {
                            updated.title
                        }
                        updated.copy(
                            title = autoTitle,
                            updatedAt = System.currentTimeMillis()
                        )
                    } else {
                        note
                    }
                }
            )
        }
    }

    override fun togglePin(noteId: String) {
        updateNote(noteId) { it.copy(isPinned = !it.isPinned) }
    }

    override fun moveToTrash(noteId: String) {
        val now = System.currentTimeMillis()
        updateNote(noteId) { it.copy(isTrashed = true, trashedAt = now, isPinned = false) }
    }

    override fun restoreFromTrash(noteId: String) {
        updateNote(noteId) { it.copy(isTrashed = false, trashedAt = null) }
    }

    override fun deleteForever(noteId: String) {
        commit { snap ->
            snap.copy(notes = snap.notes.filterNot { it.id == noteId })
        }
    }

    override fun emptyTrash() {
        commit { snap ->
            snap.copy(notes = snap.notes.filterNot { it.isTrashed })
        }
    }

    override fun createFolder(name: String, colorArgb: Long): Folder {
        val folder = Folder(name = name.trim(), colorArgb = colorArgb)
        commit { snap ->
            snap.copy(folders = snap.folders + folder)
        }
        return folder
    }

    override fun deleteFolder(folderId: String) {
        commit { snap ->
            snap.copy(
                folders = snap.folders.filterNot { it.id == folderId },
                notes = snap.notes.map {
                    if (it.folderId == folderId) it.copy(folderId = null) else it
                }
            )
        }
    }

    override fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        commit { snap ->
            snap.copy(preferences = transform(snap.preferences))
        }
    }

    override fun generateStudyKit(noteId: String) {
        updateNote(noteId) { note ->
            val summary = LocalStudyEngine.generateSummary(note)
            val cards = LocalStudyEngine.generateFlashcards(note)
            val quiz = LocalStudyEngine.generateQuiz(note)
            note.copy(aiSummary = summary, flashcards = cards, quiz = quiz)
        }
    }

    override fun toggleFlashcardMastered(noteId: String, cardId: String) {
        updateNote(noteId) { note ->
            note.copy(
                flashcards = note.flashcards.map { card ->
                    if (card.id == cardId) card.copy(mastered = !card.mastered) else card
                }
            )
        }
    }

    private fun seedInitialWorkspace(): WorkspaceSnapshot {
        val now = System.currentTimeMillis()
        val studyFolder = Folder(id = "folder-study", name = "Study & Lectures", colorArgb = 0xFF2563EB)
        val workFolder = Folder(id = "folder-work", name = "Work & Ideas", colorArgb = 0xFF0D9488)

        val welcomeNote = NoteDocument(
            id = "note-welcome",
            title = "Welcome to NoteFlow",
            folderId = studyFolder.id,
            tags = listOf("getting-started", "offline"),
            isPinned = true,
            createdAt = now - 3600_000L,
            updatedAt = now - 600_000L,
            markdownBody = """
                # Welcome to NoteFlow
                
                Zero accounts, zero paywalls, and instant offline note-taking.
                
                - Ink Canvas: Draw freely with Pen, Calligraphy, Highlighter, or auto-snap Shapes.
                - Scribble to Erase: Rapidly zig-zag over any stroke to erase it instantly.
                - Hold to Snap: Pause briefly at the end of a stroke to snap lines, boxes, and circles.
                - Multi-Source Studio: Keep your Canvas, Markdown Notes, PDFs, and Study Tools in one seamless view.
                - Offline Study Engine: Generate summaries, flashcards, and quizzes locally with no credits or internet required.
            """.trimIndent(),
            pages = listOf(
                NotePage(index = 0, template = PaperTemplate.DOTTED),
                NotePage(index = 1, template = PaperTemplate.CORNELL)
            ),
            strokes = listOf(
                InkStroke(
                    pageIndex = 0,
                    tool = ToolType.PEN,
                    colorArgb = 0xFF2563EB,
                    strokeWidth = 5f,
                    points = listOf(
                        StrokePoint(120f, 140f),
                        StrokePoint(220f, 115f),
                        StrokePoint(340f, 145f),
                        StrokePoint(450f, 120f)
                    )
                )
            ),
            textBlocks = listOf(
                TextBlock(
                    pageIndex = 0,
                    x = 120f,
                    y = 200f,
                    text = "Tip: Tap Study tab to generate flashcards from these notes.",
                    fontSizeSp = 15f
                )
            ),
            sources = listOf(
                NoteSource(
                    title = "Quick Start Guide",
                    kind = SourceKind.TEXT,
                    content = "NoteFlow keeps all canvases, PDF annotations, and study materials locally on your device."
                )
            )
        ).let { base ->
            base.copy(
                aiSummary = LocalStudyEngine.generateSummary(base),
                flashcards = LocalStudyEngine.generateFlashcards(base),
                quiz = LocalStudyEngine.generateQuiz(base)
            )
        }

        val lectureNote = NoteDocument(
            id = "note-biology",
            title = "Cellular Respiration Notes",
            folderId = studyFolder.id,
            tags = listOf("biology", "exam"),
            createdAt = now - 7200_000L,
            updatedAt = now - 1800_000L,
            markdownBody = """
                # Cellular Respiration
                
                - Glycolysis: Breaks down glucose into two pyruvate molecules in the cytoplasm, yielding 2 net ATP.
                - Citric Acid Cycle: Completes oxidation of acetyl-CoA in the mitochondrial matrix and produces NADH and FADH2.
                - Electron Transport Chain: Uses proton gradients across the inner mitochondrial membrane to synthesize ~32 ATP.
                - Anaerobic Fermentation: Regenerates NAD+ when oxygen is scarce, forming lactate or ethanol.
            """.trimIndent(),
            pages = listOf(NotePage(index = 0, template = PaperTemplate.CORNELL))
        ).let { base ->
            base.copy(
                aiSummary = LocalStudyEngine.generateSummary(base),
                flashcards = LocalStudyEngine.generateFlashcards(base),
                quiz = LocalStudyEngine.generateQuiz(base)
            )
        }

        val brainstormNote = NoteDocument(
            id = "note-product",
            title = "Product Architecture Sketch",
            folderId = workFolder.id,
            tags = listOf("design"),
            createdAt = now - 10800_000L,
            updatedAt = now - 3600_000L,
            markdownBody = """
                # Seamless UX Principles
                
                - Single Workspace: Eliminate unnecessary modal hops between folders, canvas, and study tools.
                - Instant Open: Launch directly into notes with zero sign-in walls.
                - Watermark-Free Export: Export clean PDFs and Markdown anytime.
            """.trimIndent(),
            pages = listOf(NotePage(index = 0, template = PaperTemplate.GRID))
        )

        return WorkspaceSnapshot(
            folders = listOf(studyFolder, workFolder),
            notes = listOf(welcomeNote, lectureNote, brainstormNote),
            preferences = AppPreferences()
        )
    }
}
