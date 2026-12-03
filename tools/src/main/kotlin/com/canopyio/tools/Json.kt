package com.canopyio.tools

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/**
 * A parsed JSON value that keeps what most parsers throw away: the order of an object's keys, and a
 * number exactly as it was written.
 *
 * The order matters twice over. Generated classes list their properties in the order the OpenAPI
 * document declares them, and the conformance file is written back in the order Canopy published
 * it, so that a diff of either is a readable record of what changed rather than a reshuffle.
 */
sealed interface Json {
    data class Object(val members: List<Pair<String, Json>>) : Json

    data class Array(val elements: List<Json>) : Json

    data class Text(val value: String) : Json

    /** A number, as the source wrote it. */
    data class Number(val literal: String) : Json

    data class Bool(val value: Boolean) : Json

    data object Null : Json

    /** The value under [key], when this is an object that has it. */
    operator fun get(key: String): Json? {
        if (this !is Object) {
            return null
        }

        return members.firstOrNull { it.first == key }?.second
    }
}

/** Why a document could not be read as JSON. */
class JsonSyntaxException(val offset: Int, reason: String) :
    Exception("not valid JSON at character $offset: $reason")

/** A strict JSON parser (RFC 8259). */
class JsonParser private constructor(private val text: String) {
    private var index = 0

    companion object {
        /** Parses UTF-8 bytes, refusing any that are not valid UTF-8. */
        fun parse(bytes: ByteArray): Json {
            val decoder =
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
            val text =
                try {
                    decoder.decode(ByteBuffer.wrap(bytes)).toString()
                } catch (error: CharacterCodingException) {
                    throw JsonSyntaxException(0, "the bytes are not valid UTF-8")
                }

            return parse(text)
        }

        fun parse(text: String): Json {
            val parser = JsonParser(text)
            val value = parser.value()

            parser.skipWhitespace()

            if (parser.index != text.length) {
                throw parser.error("unexpected content after the value")
            }

            return value
        }
    }

    private fun error(reason: String) = JsonSyntaxException(index, reason)

    private fun skipWhitespace() {
        while (index < text.length && text[index] in " \t\n\r") {
            index++
        }
    }

    private fun expect(char: Char) {
        if (index >= text.length || text[index] != char) {
            throw error("expected \"$char\"")
        }

        index++
    }

    private fun literal(word: String): Boolean {
        if (!text.startsWith(word, index)) {
            return false
        }

        index += word.length

        return true
    }

    private fun value(): Json {
        skipWhitespace()

        if (index >= text.length) {
            throw error("unexpected end of input")
        }

        return when (text[index]) {
            '{' -> obj()
            '[' -> array()
            '"' -> Json.Text(string())
            't' -> keyword("true", Json.Bool(true))
            'f' -> keyword("false", Json.Bool(false))
            'n' -> keyword("null", Json.Null)
            else -> number()
        }
    }

    private fun keyword(word: String, value: Json): Json {
        if (!literal(word)) {
            throw error("an unknown literal")
        }

        return value
    }

    private fun obj(): Json {
        expect('{')

        val members = mutableListOf<Pair<String, Json>>()

        skipWhitespace()

        if (literal("}")) {
            return Json.Object(members)
        }

        while (true) {
            skipWhitespace()

            if (index >= text.length || text[index] != '"') {
                throw error("expected a key")
            }

            val key = string()

            skipWhitespace()
            expect(':')
            members += key to value()
            skipWhitespace()

            if (literal("}")) {
                return Json.Object(members)
            }

            expect(',')
        }
    }

    private fun array(): Json {
        expect('[')

        val elements = mutableListOf<Json>()

        skipWhitespace()

        if (literal("]")) {
            return Json.Array(elements)
        }

        while (true) {
            elements += value()
            skipWhitespace()

            if (literal("]")) {
                return Json.Array(elements)
            }

            expect(',')
        }
    }

    private fun number(): Json {
        val start = index

        if (index < text.length && text[index] == '-') {
            index++
        }

        when {
            index < text.length && text[index] == '0' -> index++
            index < text.length && text[index] in '1'..'9' -> digits()
            else -> throw error("an invalid value")
        }

        if (index < text.length && text[index] == '.') {
            index++

            if (digits() == 0) {
                throw error("a fraction needs digits")
            }
        }

        if (index < text.length && text[index] in "eE") {
            index++

            if (index < text.length && text[index] in "+-") {
                index++
            }

            if (digits() == 0) {
                throw error("an exponent needs digits")
            }
        }

        return Json.Number(text.substring(start, index))
    }

    private fun digits(): Int {
        val start = index

        while (index < text.length && text[index] in '0'..'9') {
            index++
        }

        return index - start
    }

    private fun string(): String {
        expect('"')

        val result = StringBuilder()

        while (true) {
            if (index >= text.length) {
                throw error("an unterminated string")
            }

            val char = text[index]

            when {
                char == '"' -> {
                    index++

                    return result.toString()
                }

                char == '\\' -> {
                    index++
                    result.append(escape())
                }

                char < ' ' -> throw error("a control character in a string")

                else -> {
                    result.append(char)
                    index++
                }
            }
        }
    }

    private fun escape(): String {
        if (index >= text.length) {
            throw error("an unterminated escape")
        }

        val char = text[index]

        index++

        return when (char) {
            '"' -> "\""
            '\\' -> "\\"
            '/' -> "/"
            'b' -> "\b"
            'f' -> "\u000C"
            'n' -> "\n"
            'r' -> "\r"
            't' -> "\t"
            'u' -> unicodeEscape()
            else -> throw error("an unknown escape")
        }
    }

    /** The character of a `\u` escape, joining a surrogate pair into one. */
    private fun unicodeEscape(): String {
        val first = hexQuad()

        if (first in 0xD800..0xDBFF) {
            if (!literal("\\u")) {
                throw error("a high surrogate is not followed by a low one")
            }

            val second = hexQuad()

            if (second !in 0xDC00..0xDFFF) {
                throw error("a high surrogate is not followed by a low one")
            }

            return String(charArrayOf(first.toChar(), second.toChar()))
        }

        if (first in 0xDC00..0xDFFF) {
            throw error("a lone surrogate")
        }

        return first.toChar().toString()
    }

    private fun hexQuad(): Int {
        if (index + 4 > text.length) {
            throw error("a \\u escape needs four hex digits")
        }

        val quad = text.substring(index, index + 4)

        if (!quad.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            throw error("a \\u escape needs four hex digits")
        }

        index += 4

        return quad.toInt(16)
    }
}

/**
 * The value written as `JSON.stringify(value, null, 2)` writes it, plus a final newline: two-space
 * indentation, `": "` after a key, and empty objects and arrays as `{}` and `[]`.
 *
 * Writing a fixed form means the committed bytes depend on the content alone, not on how the source
 * was formatted: the published copy is compact, a local one may not be. It is also the form the
 * JavaScript and Swift SDKs commit, so the repositories' copies of a file can be compared with
 * `diff`.
 */
fun Json.formatted(): String {
    val output = StringBuilder()

    write(output, 0)
    output.append('\n')

    return output.toString()
}

private fun Json.write(output: StringBuilder, depth: Int) {
    val inner = "  ".repeat(depth + 1)
    val outer = "  ".repeat(depth)

    when (this) {
        is Json.Object -> {
            if (members.isEmpty()) {
                output.append("{}")

                return
            }

            output.append("{\n")

            members.forEachIndexed { offset, (key, value) ->
                output.append(inner).append(quoted(key)).append(": ")
                value.write(output, depth + 1)
                output.append(if (offset < members.size - 1) ",\n" else "\n")
            }

            output.append(outer).append('}')
        }

        is Json.Array -> {
            if (elements.isEmpty()) {
                output.append("[]")

                return
            }

            output.append("[\n")

            elements.forEachIndexed { offset, element ->
                output.append(inner)
                element.write(output, depth + 1)
                output.append(if (offset < elements.size - 1) ",\n" else "\n")
            }

            output.append(outer).append(']')
        }

        is Json.Text -> output.append(quoted(value))
        is Json.Number -> output.append(literal)
        is Json.Bool -> output.append(if (value) "true" else "false")
        Json.Null -> output.append("null")
    }
}

/**
 * A string as `JSON.stringify` quotes it: the short escapes where JSON has one, `\u00xx` for any
 * other control character, everything else as is.
 */
private fun quoted(text: String): String {
    val output = StringBuilder("\"")

    for (char in text) {
        when {
            char == '"' -> output.append("\\\"")
            char == '\\' -> output.append("\\\\")
            char == '\b' -> output.append("\\b")
            char == '\u000C' -> output.append("\\f")
            char == '\n' -> output.append("\\n")
            char == '\r' -> output.append("\\r")
            char == '\t' -> output.append("\\t")
            char < ' ' -> output.append("\\u").append(char.code.toString(16).padStart(4, '0'))
            else -> output.append(char)
        }
    }

    return output.append('"').toString()
}
