package com.callora.app.voice

import java.util.Locale
import kotlin.math.abs

/**
 * Lightweight, fully offline, rule-based message generator that wraps a user's reminder
 * title and description into a natural conversational announcement for Android TextToSpeech.
 *
 * Note: This does not use an AI model or internet connection. It strictly preserves the
 * user's meaning without inventing dates, times, or extra commitments.
 */
object ReminderMessageGenerator {

    const val MAX_SPOKEN_CHARS = 350

    private val REDUNDANT_PREFIXES = listOf(
        Regex("^(?i)(hey[!,. ]+)?just a (quick )?reminder[:.,! ]+"),
        Regex("^(?i)reminder[:.,! ]+"),
        Regex("^(?i)(please )?remember to\\s+"),
        Regex("^(?i)don't forget to\\s+"),
        Regex("^(?i)do not forget to\\s+"),
        Regex("^(?i)you need to\\s+"),
        Regex("^(?i)i need to\\s+"),
        Regex("^(?i)need to\\s+"),
    )

    private val FRIENDLY_PATTERNS = listOf(
        { body: String -> "Hey! Just a reminder. You need to $body Make sure you get it done!" },
        { body: String -> "Hey! Just a reminder. You need to $body Don't forget!" },
        { body: String -> "Just a quick reminder. You need to $body" },
        { body: String -> "Hi there! Here's a quick reminder to $body" },
    )

    private val DIRECT_PATTERNS = listOf(
        { body: String -> "Reminder. ${capitalizeFirst(body)}" },
    )

    private val CASUAL_PATTERNS = listOf(
        { body: String -> "Hey! Don't forget to $body" },
        { body: String -> "Hey! Remember to $body" },
        { body: String -> "Quick heads-up! Don't forget to $body" },
    )

    private val FIRST_PERSON_REPLACEMENTS = listOf(
        Regex("\\bmy\\b") to "your",
        Regex("\\bMy\\b") to "your",
        Regex("\\bmine\\b") to "yours",
        Regex("\\bMine\\b") to "yours",
        Regex("\\bmyself\\b") to "yourself",
        Regex("\\bMyself\\b") to "yourself",
        Regex("\\bme\\b") to "you",
        Regex("\\bI am\\b") to "you are",
        Regex("\\bI'm\\b") to "you're",
        Regex("\\bI have\\b") to "you have",
        Regex("\\bI've\\b") to "you've",
        Regex("\\bI need\\b") to "you need",
        Regex("\\bI\\b") to "you",
    )

    /**
     * Generates a spoken announcement string from the reminder's [title] and [description].
     * [variationSeed] selects which phrasing template is used so consecutive reminders vary naturally.
     */
    fun generate(
        title: String,
        description: String,
        style: AnnouncementStyle,
        variationSeed: Long = 0L,
    ): String {
        val rawSource = description.trim().ifEmpty { title.trim() }
        if (rawSource.isEmpty()) {
            return when (style) {
                AnnouncementStyle.FRIENDLY -> "Hey! Just a reminder. You have a scheduled Callora reminder right now."
                AnnouncementStyle.DIRECT -> "Reminder. You have a scheduled reminder."
                AnnouncementStyle.CASUAL -> "Hey! Don't forget you have a reminder set for now."
            }
        }

        val normalized = normalizeText(rawSource)
        val trimmedLong = truncateForSpeech(normalized, MAX_SPOKEN_CHARS)
        val phrase = stripRedundantPrefix(trimmedLong)
        val secondPerson = convertFirstToSecondPerson(phrase)
        val body = ensureTerminalPunctuation(lowercaseLeadingWordIfAppropriate(secondPerson))

        val patterns = when (style) {
            AnnouncementStyle.FRIENDLY -> FRIENDLY_PATTERNS
            AnnouncementStyle.DIRECT -> DIRECT_PATTERNS
            AnnouncementStyle.CASUAL -> CASUAL_PATTERNS
        }
        val index = abs(variationSeed % patterns.size.toLong()).toInt()
        return patterns[index](body)
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun normalizeText(input: String): String {
        return input
            .replace(Regex("[\\r\\n]+"), " ")
            .replace(Regex("\\s+"), " ")
            .replace(Regex("([.!?]){2,}"), "$1")
            .trim()
    }

    private fun truncateForSpeech(text: String, maxChars: Int): String {
        if (text.length <= maxChars) return text
        val slice = text.substring(0, maxChars)
        val lastSentenceEnd = maxOf(
            slice.lastIndexOf('.'),
            slice.lastIndexOf('!'),
            slice.lastIndexOf('?'),
        )
        if (lastSentenceEnd >= maxChars / 2) {
            return slice.substring(0, lastSentenceEnd + 1).trim()
        }
        val lastSpace = slice.lastIndexOf(' ')
        return if (lastSpace > 0) {
            slice.substring(0, lastSpace).trimEnd(',', ';', ':', ' ') + "."
        } else {
            slice.trim() + "."
        }
    }

    private fun stripRedundantPrefix(text: String): String {
        var result = text.trim()
        for (prefix in REDUNDANT_PREFIXES) {
            val match = prefix.find(result)
            if (match != null && match.range.first == 0 && match.value.length < result.length) {
                result = result.removeRange(match.range).trim()
                break
            }
        }
        return result.ifEmpty { text.trim() }
    }

    private fun convertFirstToSecondPerson(text: String): String {
        var result = text
        for ((pattern, replacement) in FIRST_PERSON_REPLACEMENTS) {
            result = result.replace(pattern, replacement)
        }
        return result
    }

    private fun lowercaseLeadingWordIfAppropriate(text: String): String {
        if (text.length < 2) return text
        val firstWord = text.substringBefore(' ').trimEnd('.', ',', '!', '?', ':', ';')
        // Keep acronyms (e.g., "API", "PM") and single-letter proper tokens uppercase.
        val isAcronym = firstWord.length > 1 && firstWord.all { it.isUpperCase() }
        if (isAcronym) return text
        return text.replaceFirstChar { ch ->
            if (ch.isUpperCase()) ch.lowercase(Locale.ROOT) else ch.toString()
        }
    }

    private fun capitalizeFirst(text: String): String =
        text.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
        }

    private fun ensureTerminalPunctuation(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return trimmed
        return if (trimmed.endsWith('.') || trimmed.endsWith('!') || trimmed.endsWith('?')) {
            trimmed
        } else {
            "$trimmed."
        }
    }
}
