package com.noteflow.app.engine

import com.noteflow.app.model.NoteDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalStudyEngineTest {

    private val sampleNote = NoteDocument(
        title = "Physics Kinematics",
        markdownBody = """
            # Kinematics Basics
            - Velocity: Rate of change of displacement with respect to time.
            - Acceleration: Rate of change of velocity over time.
            - Momentum: Product of an object's mass and velocity.
        """.trimIndent()
    )

    @Test
    fun generateSummary_extractsTopicsAndTakeaways() {
        val summary = LocalStudyEngine.generateSummary(sampleNote)
        assertTrue(summary.contains("Kinematics Basics"))
        assertTrue(summary.contains("Velocity"))
    }

    @Test
    fun generateFlashcards_andQuiz_produceValidItems() {
        val cards = LocalStudyEngine.generateFlashcards(sampleNote)
        assertEquals(3, cards.size)
        assertTrue(cards[0].question.contains("Velocity"))

        val quiz = LocalStudyEngine.generateQuiz(sampleNote)
        assertEquals(3, quiz.size)
        quiz.forEach { q ->
            assertTrue(q.correctIndex in q.options.indices)
            assertEquals(4, q.options.size)
        }
    }

    @Test
    fun answerQuestion_matchesRelevantSentence() {
        val answer = LocalStudyEngine.answerQuestion(sampleNote, "What is acceleration?")
        assertTrue(answer.contains("velocity over time", ignoreCase = true))
    }
}
