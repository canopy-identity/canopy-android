package com.canopyio.ui

import com.canopyio.CanopyError
import com.canopyio.DirectAuthText
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

/** The only words the form carries itself: for when the Environment's could not be read. */
internal object FallbackWords {
    /** The language these words are in. */
    const val LANGUAGE: String = "en"

    /** What the sign-in form says when its first load failed. */
    const val MESSAGE: String = "The sign-in form couldn't load."

    /** The account form's, the hosted pages' own English for anything that went wrong. */
    const val ACCOUNT_MESSAGE: String = "Something went wrong. Please try again."

    /** The button that loads the form again. */
    const val RETRY: String = "Try again"

    /** The Cancel control, which only the phone form draws, for a form presented over the app. */
    const val CANCEL: String = "Cancel"
}

/** A message for the form's alert slot, with the bold title some carry. */
internal data class FormMessage(val tone: Tone, val text: String, val title: String? = null) {
    /** How the message is drawn. */
    enum class Tone(val rawValue: String) {
        ERROR("error"),
        SUCCESS("success"),
        WARNING("warning"),
    }
}

/** A value filled into a placeholder: text, or a number a plural form counts by. */
internal class WordValue
private constructor(
    /** The value as the placeholder shows it. */
    val text: String,
    /** The value as a plural form counts it: the number given, or the text read as a number. */
    val number: Double,
) {
    override fun equals(other: Any?): Boolean =
        other is WordValue && other.text == text && other.number.equals(number)

    override fun hashCode(): Int = text.hashCode()

    companion object {
        fun of(text: String): WordValue =
            WordValue(text, text.trim().toDoubleOrNull() ?: Double.NaN)

        fun of(number: Int): WordValue = WordValue(number.toString(), number.toDouble())

        fun of(number: Double): WordValue = WordValue(written(number), number)

        /** A number as a plural case names it and `#` shows it: whole numbers with no point. */
        fun written(number: Double): String {
            if (number.isNaN()) {
                return "NaN"
            }

            if (Math.rint(number) == number && abs(number) < 1e15) {
                return number.toLong().toString()
            }

            return number.toString()
        }
    }
}

/** A placeholder's values, by name. */
internal typealias WordVars = Map<String, WordValue>

// One character or one braced case at a time: a repeat inside the repeat would let a crafted
// string take exponential time to refuse.
private val PLURAL = Regex("""\{(\w+),\s*plural,\s*((?:[^{}]|\{[^{}]*\})*)\}""")
private val PLACEHOLDER = Regex("""\{\{(\w+)\}\}""")
private val OTHER = Regex("""other\s*\{([^{}]*)\}""")

/**
 * The plural forms in `text` filled from `vars`: `{days, plural, =1 {# day} other {# days}}` takes
 * the case that names the count exactly, else `other`, with `#` as the count. A form whose count
 * has no value, or with no case that fits, is left as written.
 */
private fun plurals(text: String, vars: WordVars): String =
    PLURAL.replace(text) { match ->
        val value = vars[match.groupValues[1]] ?: return@replace match.value
        val count = WordValue.written(value.number)
        val cases = match.groupValues[2]
        val exact = Regex("=" + Regex.escape(count) + """\s*\{([^{}]*)\}""").find(cases)
        val chosen = exact ?: OTHER.find(cases)

        chosen?.groupValues?.get(1)?.replace("#", count) ?: match.value
    }

/** `text` with `vars` filled in; a placeholder with no value is left as written. */
internal fun interpolate(text: String, vars: WordVars): String =
    PLACEHOLDER.replace(plurals(text, vars)) { match ->
        vars[match.groupValues[1]]?.text ?: match.value
    }

/** The words in one language, read by key. */
internal class Words(
    /** The text read for one language. */
    val text: DirectAuthText
) {
    /** The text for `key`, or the key itself when there is none, as the hosted pages show it. */
    fun get(key: WordingKey, vars: WordVars = emptyMap()): String = get(key.key, vars)

    /** The account form's text for `key`, or the key itself when there is none. */
    fun get(key: AccountWordingKey, vars: WordVars = emptyMap()): String = get(key.key, vars)

    /**
     * The text for a key the form builds from the Environment's own names, or the key itself when
     * there is none.
     */
    fun get(key: String, vars: WordVars = emptyMap()): String {
        val value = text.texts[key] ?: return key

        if (vars.isEmpty()) {
            return value
        }

        return interpolate(value, vars)
    }

    /**
     * What the form says when a request is refused: the sentence for the refusal's code, the
     * generic one for a code it has none for or for a request that got no answer, and how long to
     * wait when it was refused for asking too often.
     */
    fun refusal(error: Throwable): FormMessage {
        val refused = error as? CanopyError

        if (refused != null && refused.status == 429) {
            val seconds = refused.retryAfterSeconds ?: 60.0
            val minutes = max(1, ceil(seconds / 60).toInt())

            return FormMessage(
                FormMessage.Tone.ERROR,
                get(
                    WordingKey.ERRORS_TOO_MANY_ATTEMPTS_BODY,
                    mapOf("minutes" to WordValue.of(minutes)),
                ),
                get(WordingKey.ERRORS_TOO_MANY_ATTEMPTS_TITLE),
            )
        }

        val sentence = refused?.code?.let { text.refusals[it] }

        return FormMessage(FormMessage.Tone.ERROR, sentence ?: get(WordingKey.COMMON_GENERIC_ERROR))
    }
}
