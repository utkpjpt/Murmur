package com.noteflow.app.model

import java.util.UUID

enum class PaperTemplate(val label: String) {
    BLANK("Blank"),
    RULED("Ruled"),
    GRID("Grid"),
    DOTTED("Dotted"),
    CORNELL("Cornell"),
    MUSIC_STAFF("Music Staff")
}

enum class ToolType(val label: String) {
    PEN("Pen"),
    CALLIGRAPHY("Calligraphy"),
    HIGHLIGHTER("Highlighter"),
    ERASER("Eraser"),
    SHAPE("Shape"),
    TEXT("Text"),
    PAN_ZOOM("Pan")
}

enum class ShapeKind {
    FREEHAND,
    LINE,
    RECTANGLE,
    OVAL,
    TRIANGLE
}

enum class SourceKind(val label: String) {
    CANVAS("Canvas"),
    TEXT("Text"),
    PDF("PDF"),
    IMAGE("Image"),
    AUDIO_NOTE("Audio Note")
}

enum class StudioTab(val label: String) {
    CANVAS("Canvas"),
    NOTES("Notes"),
    SOURCES("Sources"),
    AI_STUDY("Study")
}

enum class HomeFilter(val label: String) {
    ALL("All Notes"),
    PINNED("Pinned"),
    RECENT("Recent"),
    TRASH("Bin")
}

enum class SortOption(val label: String) {
    MODIFIED_DESC("Last modified"),
    CREATED_DESC("Date created"),
    TITLE_ASC("Title A–Z")
}

data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 1f
)

data class InkStroke(
    val id: String = UUID.randomUUID().toString(),
    val pageIndex: Int,
    val tool: ToolType,
    val colorArgb: Long,
    val strokeWidth: Float,
    val alpha: Float = 1f,
    val points: List<StrokePoint>,
    val shapeKind: ShapeKind = ShapeKind.FREEHAND
)

data class TextBlock(
    val id: String = UUID.randomUUID().toString(),
    val pageIndex: Int,
    val x: Float,
    val y: Float,
    val text: String,
    val fontSizeSp: Float = 16f,
    val colorArgb: Long = 0xFF1E293B
)

data class NotePage(
    val index: Int,
    val template: PaperTemplate = PaperTemplate.RULED,
    val pdfSourceUri: String? = null,
    val pdfPageIndex: Int? = null
)

data class NoteSource(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val kind: SourceKind,
    val content: String = "",
    val fileUri: String? = null,
    val addedAt: Long = System.currentTimeMillis()
)

data class Flashcard(
    val id: String = UUID.randomUUID().toString(),
    val question: String,
    val answer: String,
    val mastered: Boolean = false
)

data class QuizQuestion(
    val id: String = UUID.randomUUID().toString(),
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class Folder(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val colorArgb: Long = 0xFF2563EB,
    val createdAt: Long = System.currentTimeMillis()
)

data class NoteDocument(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val folderId: String? = null,
    val tags: List<String> = emptyList(),
    val isPinned: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val markdownBody: String = "",
    val pages: List<NotePage> = listOf(NotePage(index = 0, template = PaperTemplate.RULED)),
    val strokes: List<InkStroke> = emptyList(),
    val textBlocks: List<TextBlock> = emptyList(),
    val sources: List<NoteSource> = emptyList(),
    val aiSummary: String = "",
    val flashcards: List<Flashcard> = emptyList(),
    val quiz: List<QuizQuestion> = emptyList()
)

data class AppPreferences(
    val stylusOnlyDrawing: Boolean = false,
    val holdToSnapShape: Boolean = true,
    val scribbleToErase: Boolean = true,
    val autoNameNotes: Boolean = true,
    val defaultTemplate: PaperTemplate = PaperTemplate.RULED,
    val darkPaperCanvas: Boolean = false,
    val gridView: Boolean = true,
    val sortOption: SortOption = SortOption.MODIFIED_DESC
)

data class WorkspaceSnapshot(
    val folders: List<Folder> = emptyList(),
    val notes: List<NoteDocument> = emptyList(),
    val preferences: AppPreferences = AppPreferences()
)
