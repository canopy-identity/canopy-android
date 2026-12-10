package com.canopyio.ui

import java.text.DateFormat
import java.text.NumberFormat
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Numbers and dates as the language the form is shown in writes them, never the device's: an
 * English form on a French device writes 5,000, and a French one 5 000.
 */
internal class ValueFormats(
    /** The language the form is shown in, as the text read names it. */
    val language: String
) {
    private val locale: Locale
        get() = Locale.forLanguageTag(language)

    /** A number as the language writes it: 5,000 or 5.000 or 5 000, with every decimal it has. */
    fun number(value: Double): String {
        val format = NumberFormat.getNumberInstance(locale)

        format.maximumFractionDigits = 20

        return format.format(value)
    }

    /**
     * A day as an invitation shows it ("3 November 2026"), in the language, read in UTC from the
     * ISO 8601 time the API sends. English writes the day first, as the hosted pages do. A value
     * that is not such a time is shown as it came.
     */
    fun inviteDate(value: String): String {
        val date = parse(value) ?: return value
        val shown = if (language == "en") Locale.UK else locale
        val format = DateFormat.getDateInstance(DateFormat.LONG, shown)

        format.timeZone = UTC

        return format.format(date)
    }

    /**
     * A day as the security settings write it ("Mar 14, 2026"), in the language, in `timeZone`,
     * read from the ISO 8601 time the API sends. A value that is not such a time is shown as it
     * came.
     */
    fun mediumDate(value: String, timeZone: TimeZone = TimeZone.getDefault()): String {
        val date = parse(value) ?: return value
        val format = DateFormat.getDateInstance(DateFormat.MEDIUM, locale)

        format.timeZone = timeZone

        return format.format(date)
    }

    companion object {
        private val UTC: TimeZone = TimeZone.getTimeZone("UTC")
        private val PATTERNS =
            listOf("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", "yyyy-MM-dd'T'HH:mm:ssXXX", "yyyy-MM-dd")

        /** An ISO 8601 time, with or without fractional seconds, or a day. */
        fun parse(value: String): Date? {
            for (pattern in PATTERNS) {
                val format = SimpleDateFormat(pattern, Locale.ROOT)
                val position = ParsePosition(0)

                format.timeZone = UTC
                format.isLenient = false

                val date = format.parse(value, position)

                if (date != null && position.index == value.length) {
                    return date
                }
            }

            return null
        }
    }
}
