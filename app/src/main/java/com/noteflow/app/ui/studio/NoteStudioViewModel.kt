package com.noteflow.app.ui.studio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.noteflow.app.data.NoteRepository
import com.noteflow.app.engine.LocalStudyEngine
import com.noteflow.app.engine.ShapeSnapper
import com.noteflow.app.model.AppPreferences
import com.noteflow.app.model.InkStroke
import com.noteflow.app.model.NoteDocument
import com.noteflow.app.model.NotePage
import com.noteflow.app.model.NoteSource
import com.noteflow.app.model.PaperTemplate
import com.noteflow.app.model.ShapeKind
import com.noteflow.app.model.SourceKind
import com.noteflow.app.model.StrokePoint
import com.noteflow.app.model.StudioTab
import com.noteflow.app.model.TextBlock
import com.noteflow.app.model.ToolType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class ChatTurn(
    val isUser: Boolean,
    val message: String
)

data class NoteStudioUiState(
    val note: NoteDocument? = null,
    val preferences: AppPreferences = AppPreferences(),
    val activeTab: StudioTab = StudioTab.CANVAS,
    val activePageIndex: Int = 0,
    val selectedTool: ToolType = ToolType.PEN,
    val selectedColorArgb: Long = 0xFF0F172A,
    val strokeWidth: Float = 5f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val chatHistory: List<ChatTurn> = emptyList(),
    val statusMessage: String? = null
)

private data class LocalStudioState(
    val activeTab: StudioTab = StudioTab.CANVAS,
    val activePageIndex: Int = 0,
    val selectedTool: ToolType = ToolType.PEN,
    val selectedColorArgb: Long = 0xFF0F172A,
    val strokeWidth: Float = 5f,
    val undoStack: List<List<InkStroke>> = emptyList(),
    val redoStack: List<List<InkStroke>> = emptyList(),
    val chatHistory: List<ChatTurn> = emptyList(),
    val statusMessage: String? = null
)

class NoteStudioViewModel(
    private val repository: NoteRepository,
    private val noteId: String,
    initialTab: StudioTab
) : ViewModel() {

    private val localState = MutableStateFlow(LocalStudioState(activeTab = initialTab))

    val uiState: StateFlow<NoteStudioUiState> = combine(
        repository.workspace,
        localState
    ) { snapshot, local ->
        val note = snapshot.notes.firstOrNull { it.id == noteId }
        val safePage = if (note != null && note.pages.isNotEmpty()) {
            local.activePageIndex.coerceIn(0, note.pages.lastIndex)
        } else {
            0
        }
        NoteStudioUiState(
            note = note,
            preferences = snapshot.preferences,
            activeTab = local.activeTab,
            activePageIndex = safePage,
            selectedTool = local.selectedTool,
            selectedColorArgb = local.selectedColorArgb,
            strokeWidth = local.strokeWidth,
            canUndo = local.undoStack.isNotEmpty(),
            canRedo = local.redoStack.isNotEmpty(),
            chatHistory = local.chatHistory,
            statusMessage = local.statusMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NoteStudioUiState(activeTab = initialTab)
    )

    fun selectTab(tab: StudioTab) {
        localState.update { it.copy(activeTab = tab) }
    }

    fun selectPage(index: Int) {
        localState.update { it.copy(activePageIndex = index.coerceAtLeast(0)) }
    }

    fun addPage() {
        val current = repository.getNote(noteId) ?: return
        val newIndex = (current.pages.maxOfOrNull { it.index } ?: -1) + 1
        val template = current.pages.lastOrNull()?.template ?: repository.workspace.value.preferences.defaultTemplate
        repository.updateNote(noteId) { note ->
            note.copy(pages = note.pages + NotePage(index = newIndex, template = template))
        }
        localState.update { it.copy(activePageIndex = current.pages.size) }
    }

    fun setCurrentPageTemplate(template: PaperTemplate) {
        val note = repository.getNote(noteId) ?: return
        val pageIdx = localState.value.activePageIndex.coerceIn(0, note.pages.lastIndex)
        val targetIndex = note.pages[pageIdx].index
        repository.updateNote(noteId) { doc ->
            doc.copy(
                pages = doc.pages.map { p ->
                    if (p.index == targetIndex) p.copy(template = template) else p
                }
            )
        }
    }

    fun selectTool(tool: ToolType) {
        val defaultWidth = when (tool) {
            ToolType.HIGHLIGHTER -> 20f
            ToolType.CALLIGRAPHY -> 7f
            ToolType.ERASER -> 24f
            else -> 5f
        }
        localState.update { it.copy(selectedTool = tool, strokeWidth = defaultWidth) }
    }

    fun selectColor(colorArgb: Long) {
        localState.update { it.copy(selectedColorArgb = colorArgb) }
    }

    fun setStrokeWidth(width: Float) {
        localState.update { it.copy(strokeWidth = width.coerceIn(2f, 36f)) }
    }

    fun updateTitle(title: String) {
        repository.updateNote(noteId) { it.copy(title = title) }
    }

    fun updateMarkdownBody(body: String) {
        repository.updateNote(noteId) { it.copy(markdownBody = body) }
    }

    fun commitStroke(rawPoints: List<StrokePoint>, heldAtEnd: Boolean) {
        if (rawPoints.isEmpty()) return
        val note = repository.getNote(noteId) ?: return
        val state = localState.value
        val prefs = repository.workspace.value.preferences
        val pageIndex = note.pages.getOrNull(state.activePageIndex)?.index ?: 0

        // Handle Eraser or Scribble-to-Erase seamlessly
        if (state.selectedTool == ToolType.ERASER ||
            (prefs.scribbleToErase && state.selectedTool in listOf(ToolType.PEN, ToolType.CALLIGRAPHY) &&
                ShapeSnapper.isScribbleGesture(rawPoints))
        ) {
            val before = note.strokes
            val remaining = before.filterNot { existing ->
                existing.pageIndex == pageIndex &&
                    ShapeSnapper.intersectsStroke(rawPoints, existing.points, threshold = 28f)
            }
            if (remaining.size != before.size) {
                pushUndo(before)
                repository.updateNote(noteId) { it.copy(strokes = remaining) }
                if (state.selectedTool != ToolType.ERASER) {
                    setStatus("Scribble erased ${before.size - remaining.size} stroke(s)")
                }
            }
            return
        }

        val shouldSnap = state.selectedTool == ToolType.SHAPE || (prefs.holdToSnapShape && heldAtEnd)
        val snapped = if (shouldSnap) ShapeSnapper.snap(rawPoints) else null
        val finalPoints = snapped?.points ?: rawPoints
        val shapeKind = snapped?.shapeKind ?: ShapeKind.FREEHAND
        val alpha = if (state.selectedTool == ToolType.HIGHLIGHTER) 0.35f else 1f

        val newStroke = InkStroke(
            pageIndex = pageIndex,
            tool = state.selectedTool,
            colorArgb = state.selectedColorArgb,
            strokeWidth = state.strokeWidth,
            alpha = alpha,
            points = finalPoints,
            shapeKind = shapeKind
        )

        pushUndo(note.strokes)
        repository.updateNote(noteId) { it.copy(strokes = it.strokes + newStroke) }
    }

    fun undo() {
        val note = repository.getNote(noteId) ?: return
        val undoStack = localState.value.undoStack
        if (undoStack.isEmpty()) return
        val previous = undoStack.last()
        localState.update {
            it.copy(
                undoStack = undoStack.dropLast(1),
                redoStack = it.redoStack + listOf(note.strokes)
            )
        }
        repository.updateNote(noteId) { it.copy(strokes = previous) }
    }

    fun redo() {
        val note = repository.getNote(noteId) ?: return
        val redoStack = localState.value.redoStack
        if (redoStack.isEmpty()) return
        val next = redoStack.last()
        localState.update {
            it.copy(
                redoStack = redoStack.dropLast(1),
                undoStack = it.undoStack + listOf(note.strokes)
            )
        }
        repository.updateNote(noteId) { it.copy(strokes = next) }
    }

    fun addTextBlock(x: Float, y: Float, text: String) {
        if (text.isBlank()) return
        val note = repository.getNote(noteId) ?: return
        val pageIndex = note.pages.getOrNull(localState.value.activePageIndex)?.index ?: 0
        val block = TextBlock(
            pageIndex = pageIndex,
            x = x,
            y = y,
            text = text.trim(),
            colorArgb = localState.value.selectedColorArgb
        )
        repository.updateNote(noteId) { it.copy(textBlocks = it.textBlocks + block) }
    }

    fun removeTextBlock(blockId: String) {
        repository.updateNote(noteId) { doc ->
            doc.copy(textBlocks = doc.textBlocks.filterNot { it.id == blockId })
        }
    }

    fun addSource(title: String, kind: SourceKind, content: String, fileUri: String? = null) {
        if (title.isBlank()) return
        val source = NoteSource(
            title = title.trim(),
            kind = kind,
            content = content.trim(),
            fileUri = fileUri
        )
        repository.updateNote(noteId) { it.copy(sources = it.sources + source) }
    }

    fun removeSource(sourceId: String) {
        repository.updateNote(noteId) { doc ->
            doc.copy(sources = doc.sources.filterNot { it.id == sourceId })
        }
    }

    fun generateStudyKit() {
        repository.generateStudyKit(noteId)
        setStatus("Study summary, flashcards & quiz updated offline")
    }

    fun toggleFlashcardMastered(cardId: String) {
        repository.toggleFlashcardMastered(noteId, cardId)
    }

    fun askNote(question: String) {
        val note = repository.getNote(noteId) ?: return
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return
        val answer = LocalStudyEngine.answerQuestion(note, trimmed)
        localState.update {
            it.copy(
                chatHistory = it.chatHistory + ChatTurn(true, trimmed) + ChatTurn(false, answer)
            )
        }
    }

    fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        repository.updatePreferences(transform)
    }

    fun clearStatus() {
        localState.update { it.copy(statusMessage = null) }
    }

    private fun setStatus(msg: String) {
        localState.update { it.copy(statusMessage = msg) }
    }

    private fun pushUndo(snapshot: List<InkStroke>) {
        localState.update {
            it.copy(
                undoStack = (it.undoStack + listOf(snapshot)).takeLast(30),
                redoStack = emptyList()
            )
        }
    }

    companion object {
        fun factory(
            repository: NoteRepository,
            noteId: String,
            initialTab: StudioTab
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                NoteStudioViewModel(repository, noteId, initialTab) as T
        }
    }
}
