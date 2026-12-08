package com.example.murmur.domain.structuring

import com.example.murmur.domain.model.CleanupStyle
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceStructurerTest {

  private val zone = ZoneId.of("UTC")
  // Monday Dec 7, 2026 10:00 AM UTC
  private val nowMillis = ZonedDateTime.of(2026, 12, 7, 10, 0, 0, 0, zone).toInstant().toEpochMilli()

  @Test
  fun flowB_spokenGroceryListWithReminder_producesChecklistAndReminder() {
    val raw = "Groceries: milk, eggs, bananas, and remind me tomorrow at six"
    val draft = VoiceStructurer.structure(raw, CleanupStyle.FULL, nowMillis, zone)

    assertEquals("Groceries", draft.title)
    assertTrue(draft.cleanContent.contains("- [ ] Milk"))
    assertTrue(draft.cleanContent.contains("- [ ] Eggs"))
    assertTrue(draft.cleanContent.contains("- [ ] Bananas"))
    assertNotNull(draft.reminderAtMillis)
    assertEquals("Tomorrow, 6:00 PM", draft.reminderLabel)
    assertTrue(draft.wasRestructured)
    assertEquals(raw, draft.rawTranscript)
    assertTrue("shopping" in draft.suggestedTags)
    assertTrue("todo" in draft.suggestedTags)
  }

  @Test
  fun buyListWithFridayReminder_extractsChecklistAndFridayTime() {
    val raw = "Buy milk, eggs and bread, and remind me Friday at 6 pm"
    val draft = VoiceStructurer.structure(raw, CleanupStyle.FULL, nowMillis, zone)

    assertTrue(draft.cleanContent.contains("- [ ] Buy milk"))
    assertTrue(draft.cleanContent.contains("- [ ] Buy eggs"))
    assertTrue(draft.cleanContent.contains("- [ ] Buy bread"))
    assertNotNull(draft.reminderAtMillis)
    assertEquals("Friday, 6:00 PM", draft.reminderLabel)
  }

  @Test
  fun removesFillerWordsAndStuttersWhilePreservingMeaning() {
    val raw = "um so basically the the battery drains fast when you know gps is on"
    val draft = VoiceStructurer.structure(raw, CleanupStyle.FULL, nowMillis, zone)

    assertFalse(draft.cleanContent.contains("um "))
    assertFalse(draft.cleanContent.contains("basically"))
    assertFalse(draft.cleanContent.contains("you know"))
    assertFalse(draft.cleanContent.contains("the the"))
    assertTrue(draft.cleanContent.endsWith("."))
  }

  @Test
  fun questionDetection_addsQuestionMarkAndIdeaTag() {
    val raw = "what if we built an offline podcast idea tracker"
    val draft = VoiceStructurer.structure(raw, CleanupStyle.FULL, nowMillis, zone)

    assertTrue(draft.cleanContent.endsWith("?"))
    assertTrue("idea" in draft.suggestedTags)
  }

  @Test
  fun lightCleanup_keepsProseWithoutExtractingChecklist() {
    val raw = "um buy milk, eggs and bread"
    val draft = VoiceStructurer.structure(raw, CleanupStyle.LIGHT, nowMillis, zone)

    assertFalse(draft.cleanContent.contains("- [ ]"))
    assertTrue(draft.cleanContent.startsWith("Buy milk"))
    assertNull(draft.reminderAtMillis)
  }

  @Test
  fun bilingualHinglishSpeech_preservesWordsAndExtractsReminder() {
    val raw = "um kal subah plumber ko call karna hai, remind me tomorrow at 9 am"
    val draft = VoiceStructurer.structure(raw, CleanupStyle.FULL, nowMillis, zone)

    assertTrue(draft.cleanContent.contains("Kal subah plumber ko call karna hai"))
    assertEquals("Tomorrow, 9:00 AM", draft.reminderLabel)
  }
}
