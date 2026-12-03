package com.canopyio.support

import java.math.BigDecimal
import java.math.BigInteger
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * JSON read loosely, for the parts of an answer the SDK does not read through a generated type: a
 * token's claims and an error body whose shape is not guaranteed.
 *
 * A value is a `Map<String, Any?>`, a `List<Any?>`, a `String`, a `Boolean`, a `Long` (a whole
 * number), a `Double` (any other number) or `null`. Numbers are read into those two types whatever
 * `org.json` returned, so a value reads the same on a device and in a unit test.
 */
internal object Json {
    /** The value of `text`, which must be a JSON object or array. Throws `JSONException`. */
    fun parse(text: String): Any? {
        val trimmed = text.trim()

        return when {
            trimmed.startsWith("{") -> normalize(JSONObject(trimmed))
            trimmed.startsWith("[") -> normalize(JSONArray(trimmed))
            else -> throw JSONException("Not a JSON object or array.")
        }
    }

    /** The value of `text`, or `null` when it is not a JSON object or array. */
    fun parseOrNull(text: String): Any? =
        try {
            parse(text)
        } catch (_: JSONException) {
            null
        }

    /** An `org.json` value as the types above. */
    fun normalize(value: Any?): Any? =
        when (value) {
            null,
            JSONObject.NULL -> null
            is JSONObject -> {
                val map = LinkedHashMap<String, Any?>()
                val keys = value.keys()

                while (keys.hasNext()) {
                    val key = keys.next()

                    map[key] = normalize(value.opt(key))
                }

                map
            }
            is JSONArray -> List(value.length()) { normalize(value.opt(it)) }
            is Number -> number(value)
            else -> value
        }

    /** The value as JSON text. */
    fun write(value: Any?): String = StringBuilder().also { append(it, value) }.toString()

    private fun number(value: Number): Any =
        when (value) {
            is Int,
            is Long,
            is Short,
            is Byte -> value.toLong()
            is BigInteger ->
                if (value.bitLength() < 64) {
                    value.toLong()
                } else {
                    value.toDouble()
                }
            is BigDecimal ->
                if (value.signum() == 0 || value.stripTrailingZeros().scale() <= 0) {
                    try {
                        value.longValueExact()
                    } catch (_: ArithmeticException) {
                        value.toDouble()
                    }
                } else {
                    value.toDouble()
                }
            else -> {
                val double = value.toDouble()

                if (double == Math.rint(double) && Math.abs(double) < 9.0e15) {
                    double.toLong()
                } else {
                    double
                }
            }
        }

    private fun append(out: StringBuilder, value: Any?) {
        when (value) {
            null -> out.append("null")
            is String -> appendString(out, value)
            is Boolean -> out.append(value.toString())
            is Long,
            is Int -> out.append(value.toString())
            is Number -> {
                val double = value.toDouble()

                if (double == Math.rint(double) && Math.abs(double) < 9.0e15) {
                    out.append(double.toLong().toString())
                } else {
                    out.append(double.toString())
                }
            }
            is Map<*, *> -> {
                out.append('{')

                var first = true

                for ((key, inner) in value) {
                    if (!first) {
                        out.append(',')
                    }

                    first = false
                    appendString(out, key.toString())
                    out.append(':')
                    append(out, inner)
                }

                out.append('}')
            }
            is List<*> -> {
                out.append('[')

                value.forEachIndexed { index, inner ->
                    if (index > 0) {
                        out.append(',')
                    }

                    append(out, inner)
                }

                out.append(']')
            }
            else -> appendString(out, value.toString())
        }
    }

    private fun appendString(out: StringBuilder, value: String) {
        out.append('"')

        for (char in value) {
            when (char) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                else ->
                    if (char < ' ') {
                        out.append("\\u").append(Integer.toHexString(char.code).padStart(4, '0'))
                    } else {
                        out.append(char)
                    }
            }
        }

        out.append('"')
    }
}

/**
 * The member `key` of a JSON object, or `null` when this is not an object or has no such member.
 */
internal operator fun Any?.get(key: String): Any? {
    // A star-projected map's own `get` takes no key at all, so it is read through a typed view.
    @Suppress("UNCHECKED_CAST") val map = this as? Map<String, Any?>

    return map?.get(key)
}

/** The strings of a JSON array, or `null` when this is not an array of strings only. */
internal fun Any?.stringList(): List<String>? {
    val list = this as? List<*> ?: return null
    val strings = list.filterIsInstance<String>()

    return if (strings.size == list.size) strings else null
}
