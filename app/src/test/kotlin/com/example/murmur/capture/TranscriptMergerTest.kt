package com.example.murmur.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscriptMergerTest {

  @Test
  fun combineCommittedAndPartial_deduplicatesOverlapWithoutDroppingWords() {
    val committed = "Buy milk eggs and bread"
    val partial = "and bread and remind me Friday at six"
    val combined = TranscriptMerger.combineCommittedAndPartial(committed, partial)
    assertEquals("Buy milk eggs and bread and remind me Friday at six", combined)
  }

  @Test
  fun combineCommittedAndPartial_appendsCleanlyWhenNoOverlap() {
    val committed = "First sentence finished."
    val partial = "second sentence continues smoothly"
    val combined = TranscriptMerger.combineCommittedAndPartial(committed, partial)
    assertEquals("First sentence finished. second sentence continues smoothly", combined)
  }

  @Test
  fun captureUiState_calculatesFast240WpmPaceCorrectly() {
    val fortyWords = (1..40).joinToString(" ") { "word$it" }
    val state = CaptureUiState(
      phase = CapturePhase.LISTENING,
      transcript = fortyWords,
      elapsedMs = 10_000L, // 40 words in 10s = 240 WPM
    )
    assertEquals(40, state.wordCount)
    assertTrue(state.wordsPerMinute in 239..241)
  }
}
