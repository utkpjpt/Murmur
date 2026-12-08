package com.noteflow.app.data

import com.noteflow.app.model.AppPreferences
import com.noteflow.app.model.Flashcard
import com.noteflow.app.model.Folder
import com.noteflow.app.model.InkStroke
import com.noteflow.app.model.NoteDocument
import com.noteflow.app.model.NotePage
import com.noteflow.app.model.NoteSource
import com.noteflow.app.model.PaperTemplate
import com.noteflow.app.model.QuizQuestion
import com.noteflow.app.model.ShapeKind
import com.noteflow.app.model.SortOption
import com.noteflow.app.model.SourceKind
import com.noteflow.app.model.StrokePoint
import com.noteflow.app.model.TextBlock
import com.noteflow.app.model.ToolType
import com.noteflow.app.model.WorkspaceSnapshot
import org.json.JSONArray
import org.json.JSONObject

object NoteJsonCodec {

    fun encode(snapshot: WorkspaceSnapshot): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("folders", JSONArray().apply {
            snapshot.folders.forEach { put(encodeFolder(it)) }
        })
        root.put("notes", JSONArray().apply {
            snapshot.notes.forEach { put(encodeNote(it)) }
        })
        root.put("preferences", encodePreferences(snapshot.preferences))
        return root.toString(2)
    }

    fun decode(json: String): WorkspaceSnapshot {
        val root = JSONObject(json)
        val folders = mutableListOf<Folder>()
        val foldersArr = root.optJSONArray("folders") ?: JSONArray()
        for (i in 0 until foldersArr.length()) {
            folders.add(decodeFolder(foldersArr.getJSONObject(i)))
        }

        val notes = mutableListOf<NoteDocument>()
        val notesArr = root.optJSONArray("notes") ?: JSONArray()
        for (i in 0 until notesArr.length()) {
            notes.add(decodeNote(notesArr.getJSONObject(i)))
        }

        val prefsObj = root.optJSONObject("preferences")
        val prefs = if (prefsObj != null) decodePreferences(prefsObj) else AppPreferences()
        return WorkspaceSnapshot(folders = folders, notes = notes, preferences = prefs)
    }

    private fun encodeFolder(folder: Folder) = JSONObject().apply {
        put("id", folder.id)
        put("name", folder.name)
        put("colorArgb", folder.colorArgb)
        put("createdAt", folder.createdAt)
    }

    private fun decodeFolder(obj: JSONObject) = Folder(
        id = obj.getString("id"),
        name = obj.getString("name"),
        colorArgb = obj.optLong("colorArgb", 0xFF2563EB),
        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
    )

    private fun encodePreferences(prefs: AppPreferences) = JSONObject().apply {
        put("stylusOnlyDrawing", prefs.stylusOnlyDrawing)
        put("holdToSnapShape", prefs.holdToSnapShape)
        put("scribbleToErase", prefs.scribbleToErase)
        put("autoNameNotes", prefs.autoNameNotes)
        put("defaultTemplate", prefs.defaultTemplate.name)
        put("darkPaperCanvas", prefs.darkPaperCanvas)
        put("gridView", prefs.gridView)
        put("sortOption", prefs.sortOption.name)
    }

    private fun decodePreferences(obj: JSONObject) = AppPreferences(
        stylusOnlyDrawing = obj.optBoolean("stylusOnlyDrawing", false),
        holdToSnapShape = obj.optBoolean("holdToSnapShape", true),
        scribbleToErase = obj.optBoolean("scribbleToErase", true),
        autoNameNotes = obj.optBoolean("autoNameNotes", true),
        defaultTemplate = enumOrDefault(obj.optString("defaultTemplate"), PaperTemplate.RULED),
        darkPaperCanvas = obj.optBoolean("darkPaperCanvas", false),
        gridView = obj.optBoolean("gridView", true),
        sortOption = enumOrDefault(obj.optString("sortOption"), SortOption.MODIFIED_DESC)
    )

    private fun encodeNote(note: NoteDocument) = JSONObject().apply {
        put("id", note.id)
        put("title", note.title)
        put("folderId", note.folderId)
        put("tags", JSONArray(note.tags))
        put("isPinned", note.isPinned)
        put("isTrashed", note.isTrashed)
        if (note.trashedAt != null) put("trashedAt", note.trashedAt)
        put("createdAt", note.createdAt)
        put("updatedAt", note.updatedAt)
        put("markdownBody", note.markdownBody)
        put("aiSummary", note.aiSummary)
        put("pages", JSONArray().apply { note.pages.forEach { put(encodePage(it)) } })
        put("strokes", JSONArray().apply { note.strokes.forEach { put(encodeStroke(it)) } })
        put("textBlocks", JSONArray().apply { note.textBlocks.forEach { put(encodeTextBlock(it)) } })
        put("sources", JSONArray().apply { note.sources.forEach { put(encodeSource(it)) } })
        put("flashcards", JSONArray().apply { note.flashcards.forEach { put(encodeFlashcard(it)) } })
        put("quiz", JSONArray().apply { note.quiz.forEach { put(encodeQuiz(it)) } })
    }

    private fun decodeNote(obj: JSONObject): NoteDocument {
        val tagsArr = obj.optJSONArray("tags") ?: JSONArray()
        val tags = buildList {
            for (i in 0 until tagsArr.length()) add(tagsArr.getString(i))
        }
        val pagesArr = obj.optJSONArray("pages") ?: JSONArray()
        val pages = buildList {
            for (i in 0 until pagesArr.length()) add(decodePage(pagesArr.getJSONObject(i)))
        }.ifEmpty { listOf(NotePage(0, PaperTemplate.RULED)) }

        val strokesArr = obj.optJSONArray("strokes") ?: JSONArray()
        val strokes = buildList {
            for (i in 0 until strokesArr.length()) add(decodeStroke(strokesArr.getJSONObject(i)))
        }

        val blocksArr = obj.optJSONArray("textBlocks") ?: JSONArray()
        val blocks = buildList {
            for (i in 0 until blocksArr.length()) add(decodeTextBlock(blocksArr.getJSONObject(i)))
        }

        val sourcesArr = obj.optJSONArray("sources") ?: JSONArray()
        val sources = buildList {
            for (i in 0 until sourcesArr.length()) add(decodeSource(sourcesArr.getJSONObject(i)))
        }

        val cardsArr = obj.optJSONArray("flashcards") ?: JSONArray()
        val cards = buildList {
            for (i in 0 until cardsArr.length()) add(decodeFlashcard(cardsArr.getJSONObject(i)))
        }

        val quizArr = obj.optJSONArray("quiz") ?: JSONArray()
        val quiz = buildList {
            for (i in 0 until quizArr.length()) add(decodeQuiz(quizArr.getJSONObject(i)))
        }

        return NoteDocument(
            id = obj.getString("id"),
            title = obj.getString("title"),
            folderId = obj.optString("folderId").takeIf { it.isNotEmpty() && it != "null" },
            tags = tags,
            isPinned = obj.optBoolean("isPinned", false),
            isTrashed = obj.optBoolean("isTrashed", false),
            trashedAt = if (obj.has("trashedAt") && !obj.isNull("trashedAt")) obj.getLong("trashedAt") else null,
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            markdownBody = obj.optString("markdownBody", ""),
            pages = pages,
            strokes = strokes,
            textBlocks = blocks,
            sources = sources,
            aiSummary = obj.optString("aiSummary", ""),
            flashcards = cards,
            quiz = quiz
        )
    }

    private fun encodePage(page: NotePage) = JSONObject().apply {
        put("index", page.index)
        put("template", page.template.name)
        if (page.pdfSourceUri != null) put("pdfSourceUri", page.pdfSourceUri)
        if (page.pdfPageIndex != null) put("pdfPageIndex", page.pdfPageIndex)
    }

    private fun decodePage(obj: JSONObject) = NotePage(
        index = obj.optInt("index", 0),
        template = enumOrDefault(obj.optString("template"), PaperTemplate.RULED),
        pdfSourceUri = obj.optString("pdfSourceUri").takeIf { it.isNotEmpty() && it != "null" },
        pdfPageIndex = if (obj.has("pdfPageIndex") && !obj.isNull("pdfPageIndex")) obj.getInt("pdfPageIndex") else null
    )

    private fun encodeStroke(stroke: InkStroke) = JSONObject().apply {
        put("id", stroke.id)
        put("pageIndex", stroke.pageIndex)
        put("tool", stroke.tool.name)
        put("colorArgb", stroke.colorArgb)
        put("strokeWidth", stroke.strokeWidth.toDouble())
        put("alpha", stroke.alpha.toDouble())
        put("shapeKind", stroke.shapeKind.name)
        put("points", JSONArray().apply {
            stroke.points.forEach { pt ->
                put(JSONObject().apply {
                    put("x", pt.x.toDouble())
                    put("y", pt.y.toDouble())
                    put("p", pt.pressure.toDouble())
                })
            }
        })
    }

    private fun decodeStroke(obj: JSONObject): InkStroke {
        val ptsArr = obj.optJSONArray("points") ?: JSONArray()
        val pts = buildList {
            for (i in 0 until ptsArr.length()) {
                val p = ptsArr.getJSONObject(i)
                add(
                    StrokePoint(
                        x = p.getDouble("x").toFloat(),
                        y = p.getDouble("y").toFloat(),
                        pressure = p.optDouble("p", 1.0).toFloat()
                    )
                )
            }
        }
        return InkStroke(
            id = obj.getString("id"),
            pageIndex = obj.optInt("pageIndex", 0),
            tool = enumOrDefault(obj.optString("tool"), ToolType.PEN),
            colorArgb = obj.optLong("colorArgb", 0xFF0F172A),
            strokeWidth = obj.optDouble("strokeWidth", 4.0).toFloat(),
            alpha = obj.optDouble("alpha", 1.0).toFloat(),
            points = pts,
            shapeKind = enumOrDefault(obj.optString("shapeKind"), ShapeKind.FREEHAND)
        )
    }

    private fun encodeTextBlock(block: TextBlock) = JSONObject().apply {
        put("id", block.id)
        put("pageIndex", block.pageIndex)
        put("x", block.x.toDouble())
        put("y", block.y.toDouble())
        put("text", block.text)
        put("fontSizeSp", block.fontSizeSp.toDouble())
        put("colorArgb", block.colorArgb)
    }

    private fun decodeTextBlock(obj: JSONObject) = TextBlock(
        id = obj.getString("id"),
        pageIndex = obj.optInt("pageIndex", 0),
        x = obj.optDouble("x", 40.0).toFloat(),
        y = obj.optDouble("y", 40.0).toFloat(),
        text = obj.optString("text", ""),
        fontSizeSp = obj.optDouble("fontSizeSp", 16.0).toFloat(),
        colorArgb = obj.optLong("colorArgb", 0xFF1E293B)
    )

    private fun encodeSource(source: NoteSource) = JSONObject().apply {
        put("id", source.id)
        put("title", source.title)
        put("kind", source.kind.name)
        put("content", source.content)
        if (source.fileUri != null) put("fileUri", source.fileUri)
        put("addedAt", source.addedAt)
    }

    private fun decodeSource(obj: JSONObject) = NoteSource(
        id = obj.getString("id"),
        title = obj.getString("title"),
        kind = enumOrDefault(obj.optString("kind"), SourceKind.TEXT),
        content = obj.optString("content", ""),
        fileUri = obj.optString("fileUri").takeIf { it.isNotEmpty() && it != "null" },
        addedAt = obj.optLong("addedAt", System.currentTimeMillis())
    )

    private fun encodeFlashcard(card: Flashcard) = JSONObject().apply {
        put("id", card.id)
        put("question", card.question)
        put("answer", card.answer)
        put("mastered", card.mastered)
    }

    private fun decodeFlashcard(obj: JSONObject) = Flashcard(
        id = obj.getString("id"),
        question = obj.getString("question"),
        answer = obj.getString("answer"),
        mastered = obj.optBoolean("mastered", false)
    )

    private fun encodeQuiz(q: QuizQuestion) = JSONObject().apply {
        put("id", q.id)
        put("prompt", q.prompt)
        put("options", JSONArray(q.options))
        put("correctIndex", q.correctIndex)
        put("explanation", q.explanation)
    }

    private fun decodeQuiz(obj: JSONObject): QuizQuestion {
        val optArr = obj.optJSONArray("options") ?: JSONArray()
        val opts = buildList {
            for (i in 0 until optArr.length()) add(optArr.getString(i))
        }
        return QuizQuestion(
            id = obj.getString("id"),
            prompt = obj.getString("prompt"),
            options = opts,
            correctIndex = obj.optInt("correctIndex", 0),
            explanation = obj.optString("explanation", "")
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, fallback: T): T {
        if (name.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
    }
}
