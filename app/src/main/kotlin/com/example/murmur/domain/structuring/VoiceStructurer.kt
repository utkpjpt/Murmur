package com.example.murmur.domain.structuring

import com.example.murmur.domain.model.CleanupStyle
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class StructuredDraft(
  val title: String,
  val cleanContent: String,
  val rawTranscript: String,
  val suggestedTags: List<String>,
  val reminderAtMillis: Long?,
  val reminderLabel: String?,
  val wasRestructured: Boolean,
  val restructureSummary: String?,
)

/**
 * Deterministic, offline-first voice cleanup and structuring engine.
 * Converts natural spoken transcripts into clean notes, checklists, titles, tags, and reminders
 * while preserving the exact raw transcript for one-tap Undo / Clean-Raw toggle.
 */
object VoiceStructurer {

  private val multiWordFillers = listOf(
    "you know what i mean",
    "you know",
    "sort of",
    "kind of",
    "i mean",
  )

  private val singleWordFillers = setOf(
    "um", "umm", "uh", "uhh", "er", "erm", "ah", "ahh", "hmm",
  )

  private val contextualLikeRegex = Regex("""(?i)(?:^|,\s*|\s+)like,\s+""")
  private val fillerBasicallyRegex = Regex("""(?i)\b(basically|actually|literally)\b,?\s*""")
  private val repeatedWordRegex = Regex("""(?i)\b([a-zA-Z]{1,12})\s+\1\b""")
  private val multiSpaceRegex = Regex("""\s{2,}""")

  private val questionStarters = setOf(
    "who", "what", "where", "when", "why", "how", "is", "are", "can", "could", "should", "would", "do", "does", "did", "will"
  )

  private val groceryKeywords = setOf(
    "milk", "eggs", "egg", "bread", "bananas", "banana", "apples", "apple", "coffee",
    "tea", "rice", "butter", "cheese", "tomatoes", "onions", "groceries", "grocery",
    "sugar", "salt", "flour", "chicken", "vegetables", "fruit", "yogurt", "pasta", "oats"
  )

  private val taskPrefixes = listOf(
    "groceries:", "shopping:", "shopping list:", "todo:", "to-do:", "to do:", "tasks:", "buy ", "pick up ", "get ", "need to ", "remember to ", "don't forget to ", "dont forget to "
  )

  private val reminderClauseRegex = Regex(
    """(?i)(?:,?\s*(?:and\s+)?)(remind\s+me\s+(?:to\s+.+?\s+)?(?:at\s+|on\s+|in\s+|tomorrow|today|tonight|this\s+\w+|next\s+\w+|monday|tuesday|wednesday|thursday|friday|saturday|sunday).+)$"""
  )

  private val standaloneReminderPrefixRegex = Regex(
    """(?i)^remind\s+me\s+(?:to\s+)?(.+?)\s+((?:tomorrow|today|tonight|in\s+\d+\s+(?:minute|minutes|hour|hours)|(?:on\s+|next\s+|this\s+)?(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday))(?:\s+at\s+.+)?)$"""
  )

  private val relativeInRegex = Regex("""(?i)\bin\s+(\d+)\s+(minute|minutes|min|mins|hour|hours|hr|hrs)\b""")
  private val timeRegex = Regex("""(?i)\bat\s+(\d{1,2}|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve)(?::(\d{2}))?\s*(am|pm|a\.m\.|p\.m\.|in the morning|in the afternoon|in the evening|at night)?\b""")

  private val dayMap = mapOf(
    "monday" to DayOfWeek.MONDAY,
    "tuesday" to DayOfWeek.TUESDAY,
    "wednesday" to DayOfWeek.WEDNESDAY,
    "thursday" to DayOfWeek.THURSDAY,
    "friday" to DayOfWeek.FRIDAY,
    "saturday" to DayOfWeek.SATURDAY,
    "sunday" to DayOfWeek.SUNDAY,
  )

  private val spokenNumberMap = mapOf(
    "one" to 1, "two" to 2, "three" to 3, "four" to 4,
    "five" to 5, "six" to 6, "seven" to 7, "eight" to 8,
    "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
  )

  fun structure(
    rawTranscript: String,
    cleanupStyle: CleanupStyle = CleanupStyle.FULL,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): StructuredDraft {
    val trimmedRaw = rawTranscript.trim()
    if (trimmedRaw.isEmpty()) {
      return StructuredDraft(
        title = "Untitled note",
        cleanContent = "",
        rawTranscript = "",
        suggestedTags = emptyList(),
        reminderAtMillis = null,
        reminderLabel = null,
        wasRestructured = false,
        restructureSummary = null,
      )
    }

    val changes = mutableListOf<String>()

    // Step 1: Extract reminder clause if present (in FULL mode)
    var workingText = trimmedRaw
    var extractedReminderMillis: Long? = null
    var extractedReminderLabel: String? = null

    if (cleanupStyle == CleanupStyle.FULL) {
      val standaloneMatch = standaloneReminderPrefixRegex.find(workingText)
      val trailingMatch = reminderClauseRegex.find(workingText)

      if (trailingMatch != null) {
        val clause = trailingMatch.groupValues[1]
        val parsed = parseReminderTime(clause, nowMillis, zoneId)
        if (parsed != null) {
          extractedReminderMillis = parsed.first
          extractedReminderLabel = parsed.second
          val stripped = workingText.removeRange(trailingMatch.range).trim().trimEnd(',', ';', '.')
          if (stripped.isNotBlank()) {
            workingText = stripped
          }
          changes += "Reminder: ${parsed.second}"
        }
      } else if (standaloneMatch != null) {
        val taskPart = standaloneMatch.groupValues[1].trim()
        val timePart = standaloneMatch.groupValues[2].trim()
        val parsed = parseReminderTime(timePart, nowMillis, zoneId)
        if (parsed != null) {
          extractedReminderMillis = parsed.first
          extractedReminderLabel = parsed.second
          workingText = taskPart
          changes += "Reminder: ${parsed.second}"
        }
      }
    }

    // Step 2: Clean filler words and stutters
    val (cleanedText, removedFillers) = removeFillers(workingText)
    if (removedFillers > 0) {
      changes += "Removed $removedFillers filler${if (removedFillers == 1) "" else "s"}"
    }

    // Step 3: Structure checklists or sentences
    var finalContent = cleanedText
    var checklistCount = 0

    if (cleanupStyle == CleanupStyle.FULL) {
      val checklistResult = tryExtractChecklist(cleanedText)
      if (checklistResult != null) {
        finalContent = checklistResult.formattedBody
        checklistCount = checklistResult.itemCount
        changes += "Formatted $checklistCount checklist items"
      } else {
        finalContent = formatProse(cleanedText)
      }
    } else {
      finalContent = formatProse(cleanedText)
    }

    // Step 4: Auto-generate concise title
    val title = generateTitle(finalContent, cleanedText)

    // Step 5: Suggest tags
    val suggestedTags = detectTags(
      raw = trimmedRaw,
      clean = finalContent,
      hasChecklist = checklistCount > 0,
      hasReminder = extractedReminderMillis != null,
    )

    val wasRestructured = finalContent != trimmedRaw || extractedReminderMillis != null
    val summary = if (changes.isNotEmpty()) changes.joinToString(" · ") else if (wasRestructured) "Cleaned punctuation & formatting" else null

    return StructuredDraft(
      title = title,
      cleanContent = finalContent,
      rawTranscript = trimmedRaw,
      suggestedTags = suggestedTags,
      reminderAtMillis = extractedReminderMillis,
      reminderLabel = extractedReminderLabel,
      wasRestructured = wasRestructured,
      restructureSummary = summary,
    )
  }

  private fun removeFillers(input: String): Pair<String, Int> {
    var text = input
    var count = 0

    for (phrase in multiWordFillers) {
      val regex = Regex("""(?i)\b${Regex.escape(phrase)}\b,?\s*""")
      val matches = regex.findAll(text).count()
      if (matches > 0) {
        count += matches
        text = text.replace(regex, " ")
      }
    }

    val likeMatches = contextualLikeRegex.findAll(text).count()
    if (likeMatches > 0) {
      count += likeMatches
      text = text.replace(contextualLikeRegex, " ")
    }

    val basicMatches = fillerBasicallyRegex.findAll(text).count()
    if (basicMatches > 0) {
      count += basicMatches
      text = text.replace(fillerBasicallyRegex, "")
    }

    val tokens = text.split(Regex("""\s+"""))
    val kept = mutableListOf<String>()
    for (token in tokens) {
      val bare = token.lowercase(Locale.ROOT).trim(',', '.', '!', '?', ';', ':')
      if (bare in singleWordFillers) {
        count++
      } else if (token.isNotBlank()) {
        kept += token
      }
    }

    var rejoined = kept.joinToString(" ")
    val repeatMatches = repeatedWordRegex.findAll(rejoined).count()
    if (repeatMatches > 0) {
      count += repeatMatches
      rejoined = rejoined.replace(repeatedWordRegex, "$1")
    }

    rejoined = rejoined
      .replace(Regex("""\s+([,.!?;:])"""), "$1")
      .replace(multiSpaceRegex, " ")
      .trim()

    return rejoined to count
  }

  private data class ChecklistResult(val formattedBody: String, val itemCount: Int)

  private fun tryExtractChecklist(text: String): ChecklistResult? {
    // Pattern A: "Groceries: milk, eggs, bananas" or "Todo: call mom, pay rent"
    val colonIdx = text.indexOf(':')
    if (colonIdx in 2..36) {
      val header = text.substring(0, colonIdx).trim()
      val rest = text.substring(colonIdx + 1).trim()
      val items = splitListItems(rest)
      if (items.size >= 2) {
        val formattedItems = items.joinToString("\n") { "- [ ] ${capitalizeFirst(it)}" }
        return ChecklistResult(
          formattedBody = "**${capitalizeFirst(header)}**\n$formattedItems",
          itemCount = items.size,
        )
      }
    }

    // Pattern B: "Buy milk, eggs and bread" / "Need to call plumber, email Sam, and buy tape"
    val lower = text.lowercase(Locale.ROOT)
    val matchedPrefix = taskPrefixes.firstOrNull { lower.startsWith(it) }
    if (matchedPrefix != null) {
      val bodyAfterPrefix =
        if (matchedPrefix.endsWith(":")) text.substring(matchedPrefix.length).trim()
        else text
      val normalized =
        if (matchedPrefix == "buy " || matchedPrefix == "pick up " || matchedPrefix == "get ") {
          text.substring(matchedPrefix.length).trim()
        } else {
          bodyAfterPrefix
        }
      val items = splitListItems(normalized)
      if (items.size >= 2) {
        val prefixAction =
          if (matchedPrefix in listOf("buy ", "pick up ", "get ")) capitalizeFirst(matchedPrefix.trim()) + " "
          else ""
        val formatted = items.joinToString("\n") { item ->
          val cleanItem = item.removePrefix("to ").trim()
          val label = if (prefixAction.isNotEmpty() && !cleanItem.lowercase(Locale.ROOT).startsWith(prefixAction.lowercase(Locale.ROOT))) {
            "$prefixAction${cleanItem.replaceFirstChar { c -> c.lowercase(Locale.ROOT) }}"
          } else {
            capitalizeFirst(cleanItem)
          }
          "- [ ] $label"
        }
        return ChecklistResult(formattedBody = formatted, itemCount = items.size)
      }
    }

    // Pattern C: "first ... second ... third ..."
    val ordinalRegex = Regex("""(?i)\b(first|second|third|fourth|fifth)\b[:,]?\s*""")
    val ordinalMatches = ordinalRegex.findAll(text).toList()
    if (ordinalMatches.size >= 2) {
      val parts = mutableListOf<String>()
      for (i in ordinalMatches.indices) {
        val start = ordinalMatches[i].range.last + 1
        val end = if (i + 1 < ordinalMatches.size) ordinalMatches[i + 1].range.first else text.length
        val chunk = text.substring(start, end).trim().trimEnd(',', '.', ';')
        if (chunk.isNotBlank()) parts += chunk
      }
      if (parts.size >= 2) {
        return ChecklistResult(
          formattedBody = parts.joinToString("\n") { "- [ ] ${capitalizeFirst(it)}" },
          itemCount = parts.size,
        )
      }
    }

    // Pattern D: Generic comma + "and" list of 3+ short items (e.g. "milk, eggs, and bread")
    if (text.contains(",") && text.length <= 160) {
      val items = splitListItems(text)
      if (items.size >= 3 && items.all { it.split(" ").size <= 5 }) {
        return ChecklistResult(
          formattedBody = items.joinToString("\n") { "- [ ] ${capitalizeFirst(it)}" },
          itemCount = items.size,
        )
      }
    }

    return null
  }

  private fun splitListItems(rawItems: String): List<String> {
    val clean = rawItems.trim().trimEnd('.')
    val withCommas = clean.replace(Regex("""(?i),?\s+\band\b\s+"""), ", ")
    return withCommas
      .split(',')
      .map { it.trim().trimEnd('.', ';') }
      .filter { it.isNotBlank() }
  }

  private fun formatProse(text: String): String {
    if (text.isBlank()) return ""
    val sentences = text.split(Regex("""(?<=[.!?])\s+"""))
      .map { it.trim() }
      .filter { it.isNotBlank() }
      .map { sentence ->
        val cap = capitalizeFirst(sentence)
        val last = cap.last()
        if (last == '.' || last == '!' || last == '?') {
          cap
        } else {
          val firstWord = cap.substringBefore(' ').lowercase(Locale.ROOT)
          if (firstWord in questionStarters) "$cap?" else "$cap."
        }
      }
    return sentences.joinToString(" ")
  }

  private fun generateTitle(formattedBody: String, cleanPlain: String): String {
    val firstLine = formattedBody.lines().firstOrNull { it.isNotBlank() } ?: cleanPlain
    if (firstLine.startsWith("**") && firstLine.endsWith("**") && firstLine.length > 4) {
      return firstLine.removeSurrounding("**").take(48)
    }

    val stripped = firstLine
      .removePrefix("- [ ] ")
      .removePrefix("- [x] ")
      .removePrefix("- ")
      .replace("**", "")
      .trim()

    val firstSentence = stripped.split(Regex("""[.!?]""")).firstOrNull()?.trim().orEmpty()
    val words = firstSentence.split(Regex("""\s+""")).filter { it.isNotBlank() }
    val titleWords = words.take(6)
    val rawTitle = titleWords.joinToString(" ").trimEnd(',', ':', ';')
    val title = if (words.size > 6) "$rawTitle…" else rawTitle
    return capitalizeFirst(title.ifBlank { "Voice note" })
  }

  private fun detectTags(
    raw: String,
    clean: String,
    hasChecklist: Boolean,
    hasReminder: Boolean,
  ): List<String> {
    val lower = "${raw.lowercase(Locale.ROOT)} ${clean.lowercase(Locale.ROOT)}"
    val tags = linkedSetOf<String>()

    val words = lower.split(Regex("""[^\p{L}\p{N}]+""")).toSet()
    if (words.any { it in groceryKeywords } || lower.contains("groceries") || lower.contains("shopping")) {
      tags += "shopping"
    }
    if (hasChecklist || hasReminder || lower.contains("need to ") || lower.contains("call ") || lower.contains("pay ") || lower.contains("todo")) {
      tags += "todo"
    }
    if (lower.contains("idea") || lower.contains("what if") || lower.contains("could build") || lower.contains("concept") || lower.contains("podcast") || lower.contains("app ")) {
      tags += "idea"
    }
    if (lower.contains("felt ") || lower.contains("feeling ") || lower.contains("grateful") || lower.contains("today i ") || lower.contains("journal") || lower.contains("walk")) {
      tags += "journal"
    }
    if (lower.contains("meeting") || lower.contains("client") || lower.contains("sprint") || lower.contains("deadline") || lower.contains("budget")) {
      tags += "work"
    }

    return tags.take(3)
  }

  fun parseReminderTime(
    phrase: String,
    nowMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): Pair<Long, String>? {
    val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zoneId)
    val lower = phrase.lowercase(Locale.ROOT)

    // "in 2 hours" / "in 30 minutes"
    relativeInRegex.find(lower)?.let { m ->
      val amount = m.groupValues[1].toLongOrNull() ?: return@let
      val unit = m.groupValues[2]
      val target = if (unit.startsWith("h")) now.plusHours(amount) else now.plusMinutes(amount)
      return target.toInstant().toEpochMilli() to formatFriendlyReminder(target, now)
    }

    // Determine target date
    var targetDate = now.toLocalDate()
    var hasExplicitDay = false

    when {
      lower.contains("tomorrow") -> {
        targetDate = targetDate.plusDays(1)
        hasExplicitDay = true
      }
      lower.contains("today") || lower.contains("tonight") -> {
        hasExplicitDay = true
      }
      else -> {
        for ((name, dow) in dayMap) {
          if (lower.contains(name)) {
            targetDate = if (lower.contains("next $name")) {
              targetDate.with(TemporalAdjusters.next(dow))
            } else {
              val nextOrSame = targetDate.with(TemporalAdjusters.nextOrSame(dow))
              if (nextOrSame == targetDate && !lower.contains("today")) {
                targetDate.with(TemporalAdjusters.next(dow))
              } else {
                nextOrSame
              }
            }
            hasExplicitDay = true
            break
          }
        }
      }
    }

    // Determine target time
    val timeMatch = timeRegex.find(lower)
    val targetTime: LocalTime? = when {
      timeMatch != null -> {
        val hourToken = timeMatch.groupValues[1]
        val rawHour = hourToken.toIntOrNull() ?: spokenNumberMap[hourToken] ?: 9
        val minute = timeMatch.groupValues[2].toIntOrNull() ?: 0
        val meridiem = timeMatch.groupValues[3]
        val resolvedHour = resolveHour(rawHour, meridiem, lower)
        LocalTime.of(resolvedHour.coerceIn(0, 23), minute.coerceIn(0, 59))
      }
      lower.contains("noon") -> LocalTime.NOON
      lower.contains("morning") -> LocalTime.of(9, 0)
      lower.contains("afternoon") -> LocalTime.of(14, 0)
      lower.contains("evening") || lower.contains("tonight") -> LocalTime.of(19, 0)
      hasExplicitDay -> LocalTime.of(9, 0)
      else -> null
    }

    if (targetTime == null) return null

    var target = ZonedDateTime.of(targetDate, targetTime, zoneId)
    if (!hasExplicitDay && !target.isAfter(now)) {
      target = target.plusDays(1)
    }

    return target.toInstant().toEpochMilli() to formatFriendlyReminder(target, now)
  }

  private fun resolveHour(rawHour: Int, meridiem: String, fullLower: String): Int {
    if (rawHour !in 1..12) return rawHour.coerceIn(0, 23)
    return when {
      meridiem.contains("p") || meridiem.contains("evening") || meridiem.contains("afternoon") || meridiem.contains("night") -> {
        if (rawHour == 12) 12 else rawHour + 12
      }
      meridiem.contains("a") || meridiem.contains("morning") -> {
        if (rawHour == 12) 0 else rawHour
      }
      fullLower.contains("tonight") || fullLower.contains("evening") -> {
        if (rawHour == 12) 12 else rawHour + 12
      }
      // Natural daytime bias: "at six" usually means 6 PM unless 1..5 could be afternoon, 6..7 -> PM, 8..11 -> AM unless tonight
      rawHour in 1..7 -> rawHour + 12
      else -> rawHour
    }
  }

  fun formatFriendlyReminder(target: ZonedDateTime, now: ZonedDateTime): String {
    val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    val timeStr = target.format(timeFormatter)
    val today = now.toLocalDate()
    val targetDate = target.toLocalDate()
    return when (targetDate) {
      today -> "Today, $timeStr"
      today.plusDays(1) -> "Tomorrow, $timeStr"
      else -> {
        val daysBetween = java.time.temporal.ChronoUnit.DAYS.between(today, targetDate)
        if (daysBetween in 2..6) {
          val dayFormatter = DateTimeFormatter.ofPattern("EEEE", Locale.getDefault())
          "${target.format(dayFormatter)}, $timeStr"
        } else {
          val dateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
          "${target.format(dateFormatter)}, $timeStr"
        }
      }
    }
  }

  private fun capitalizeFirst(s: String): String {
    if (s.isEmpty()) return s
    return s.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
  }
}
