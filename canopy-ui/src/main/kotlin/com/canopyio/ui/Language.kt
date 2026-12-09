package com.canopyio.ui

import android.os.Build
import android.os.LocaleList
import java.util.Locale

/** `wanted` among `languages`: the tag, the tag without its script, then the base language. */
private fun offered(wanted: String, languages: List<String>): String? {
    for (tag in listOf(wanted, withoutScript(wanted))) {
        val exact = languages.firstOrNull { it.equals(tag, ignoreCase = true) }

        if (exact != null) {
            return exact
        }
    }

    val base = wanted.lowercase().split("-").first()

    return languages.firstOrNull { it.lowercase() == base }
}

/** `zh-Hant-TW` as `zh-TW`: a tag's four-letter script subtag left out. */
private fun withoutScript(tag: String): String {
    val parts = tag.split("-")

    if (parts.size < 2 || parts[1].length != 4 || !parts[1].all { it.isLetter() }) {
        return tag
    }

    return (listOf(parts[0]) + parts.drop(2)).joinToString("-")
}

/**
 * The language the form shows, as the web form picks it: the one the app asked for, else the first
 * of the device's languages the Environment offers, else the Environment's default.
 */
internal fun chooseLanguage(
    requested: String?,
    offered: List<String>,
    defaultLanguage: String,
    device: List<String>,
): String {
    for (wanted in listOf(requested) + device) {
        if (wanted.isNullOrEmpty()) {
            continue
        }

        val found = offered(wanted, offered)

        if (found != null) {
            return found
        }
    }

    return defaultLanguage
}

/** The device's languages, most preferred first, as language tags. */
internal fun deviceLanguages(): List<String> {
    val list = LocaleList.getDefault()

    return (0 until list.size()).map { list[it].toLanguageTag() }
}

/** Lists and numbers in the form's language. */
internal class Formats(
    /** The language, as a tag. */
    private val language: String,
    /**
     * The word that joins the last two names of an "or" list, where the device has no list format.
     */
    private val or: String,
) {
    /**
     * `names` as one "or" list: the device's own list format where it has one (Android 13 and
     * later), else the names joined by commas with [or] before the last, the English form.
     */
    fun orList(names: List<String>): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return android.icu.text.ListFormatter.getInstance(
                    Locale.forLanguageTag(language),
                    android.icu.text.ListFormatter.Type.OR,
                    android.icu.text.ListFormatter.Width.WIDE,
                )
                .format(names)
        }

        return when (names.size) {
            0 -> ""
            1 -> names[0]
            2 -> "${names[0]} $or ${names[1]}"
            else -> names.dropLast(1).joinToString(", ") + ", $or " + names.last()
        }
    }
}
