package com.noteflow.app.engine

import com.noteflow.app.model.Flashcard
import com.noteflow.app.model.NoteDocument
import com.noteflow.app.model.QuizQuestion
import kotlin.math.min

/**
 * Offline, zero-account study assistant that extracts summaries, flashcards, quizzes,
 * and contextual answers directly from a note's text, canvas labels, and imported sources.
 */
object LocalStudyEngine {

    fun collectCorpus(note: NoteDocument): String {
        val parts = buildList {
            if (note.markdownBody.isNotBlank()) add(note.markdownBody.trim())
            note.textBlocks.forEach { block ->
                if (block.text.isNotBlank()) add(block.text.trim())
            }
            note.sources.forEach { src ->
                if (src.content.isNotBlank()) add("${src.title}: ${src.content.trim()}")
            }
        }
        return parts.joinToString("\n\n")
    }

    fun generateSummary(note: NoteDocument): String {
        val corpus = collectCorpus(note)
        if (corpus.isBlank()) {
            return "Add typed notes, text blocks, or document sources to generate an instant offline study summary."
        }

        val lines = corpus.lines().map { it.trim() }.filter { it.isNotBlank() }
        val headings = lines.filter { it.startsWith("#") }
            .map { it.trimStart('#', ' ') }
            .distinct()
            .take(5)

        val keyPoints = lines
            .filterNot { it.startsWith("#") }
            .map { it.removePrefix("- ").removePrefix("* ").trim() }
            .filter { it.length >= 16 }
            .distinct()
            .take(6)

        return buildString {
            appendLine("## Overview: ${note.title}")
            if (headings.isNotEmpty()) {
                appendLine()
                appendLine("**Topics Covered**")
                headings.forEach { appendLine("• $it") }
            }
            if (keyPoints.isNotEmpty()) {
                appendLine()
                appendLine("**Key Takeaways**")
                keyPoints.forEach { appendLine("• $it") }
            }
            appendLine()
            append("Captured across ${note.pages.size} canvas page(s), ${note.strokes.size} ink stroke(s), and ${note.sources.size} attached source(s).")
        }.trim()
    }

    fun generateFlashcards(note: NoteDocument): List<Flashcard> {
        val corpus = collectCorpus(note)
        if (corpus.isBlank()) return emptyList()

        val cards = mutableListOf<Flashcard>()
        val lines = corpus.lines().map { it.trim().removePrefix("- ").removePrefix("* ") }

        // Pattern 1: "Term: Definition" or "Term - Definition"
        for (line in lines) {
            val sepIndex = when {
                line.contains(": ") -> line.indexOf(": ")
                line.contains(" — ") -> line.indexOf(" — ")
                line.contains(" - ") -> line.indexOf(" - ")
                else -> -1
            }
            if (sepIndex in 3..60) {
                val term = line.substring(0, sepIndex).trim().trim('*', '`', '#')
                val def = line.substring(sepIndex + 2).trim(' ', '-', '—')
                if (term.isNotBlank() && def.length >= 8) {
                    cards.add(Flashcard(question = "What is $term?", answer = def))
                }
            }
        }

        // Pattern 2: Heading followed by prose content line (avoid duplicating Term: Definition lines)
        val rawLines = corpus.lines().map { it.trim() }
        for (i in rawLines.indices) {
            if (rawLines[i].startsWith("#")) {
                val topic = rawLines[i].trimStart('#', ' ')
                val nextLine = rawLines.drop(i + 1).firstOrNull { it.isNotBlank() && !it.startsWith("#") }
                if (topic.isNotBlank() && !nextLine.isNullOrBlank()) {
                    val clean = nextLine.removePrefix("- ").removePrefix("* ").trim()
                    val isPair = clean.contains(": ") || clean.contains(" — ") || clean.contains(" - ")
                    if (!isPair && cards.none { it.question.contains(topic, ignoreCase = true) }) {
                        cards.add(Flashcard(question = "Summarize: $topic", answer = clean))
                    }
                }
            }
        }

        return cards.take(10)
    }

    fun generateQuiz(note: NoteDocument): List<QuizQuestion> {
        val cards = generateFlashcards(note)
        if (cards.size < 2) return emptyList()

        return cards.take(5).mapIndexed { idx, card ->
            val distractors = cards
                .filterIndexed { i, _ -> i != idx }
                .map { it.answer }
                .distinct()
                .take(3)
                .toMutableList()
            while (distractors.size < 3) {
                distractors.add("None of the above")
            }
            val correctSlot = idx % (distractors.size + 1)
            val options = distractors.toMutableList().apply {
                add(min(correctSlot, size), card.answer)
            }
            QuizQuestion(
                prompt = card.question,
                options = options,
                correctIndex = correctSlot,
                explanation = "From your note \"${note.title}\": ${card.answer}"
            )
        }
    }

    fun answerQuestion(note: NoteDocument, question: String): String {
        val query = question.trim()
        if (query.isBlank()) return "Ask anything about your note."

        val corpus = collectCorpus(note)
        if (corpus.isBlank()) {
            return "This note does not have text or imported sources yet. Add notes or sources first, then ask again."
        }

        val tokens = query.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 }
            .distinct()

        val sentences = corpus
            .split(Regex("(?<=[.!?\\n])\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val ranked = sentences.map { sentence ->
            val lower = sentence.lowercase()
            val score = tokens.count { lower.contains(it) }
            sentence to score
        }.filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(3)

        return if (ranked.isEmpty()) {
            "I searched \"${note.title}\" (${sentences.size} passages) and didn't find an exact match for \"$query\". Try keywords like: ${
                sentences.firstOrNull()?.take(60)?.plus("…") ?: note.title
            }"
        } else {
            buildString {
                appendLine("Here’s what I found in **${note.title}**:")
                appendLine()
                ranked.forEach { (match, _) ->
                    appendLine("• $match")
                }
            }.trim()
        }
    }
}
