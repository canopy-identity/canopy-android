package com.canopyio.tools

import com.facebook.ktfmt.format.Formatter

/**
 * A construct in the OpenAPI document that this generator does not handle.
 *
 * The generator only knows the shapes the listed schemas use. Anything else stops it, naming where,
 * rather than emitting a type that reads something other than what the API sends.
 */
class UnsupportedSchemaException(val location: String, val reason: String) :
    Exception("$location: $reason")

/**
 * Writes plain Kotlin types for named schemas of an OpenAPI 3.0 document.
 *
 * Each schema becomes an internal data class named after the schema without its `Dto` suffix, with
 * a `fromJson` that reads it from an `org.json.JSONObject` and a `toJson` that writes it back.
 * `org.json` ships with Android, so the generated code needs no library in the published SDK. What
 * it handles:
 * - an object schema with `properties` and `required`;
 * - properties of type `string`, `number` (`Double`), `integer` (`Int`), `boolean` and `array`, a
 *   `$ref` to another listed schema, and a `string` with an `enum`, which becomes a nested open
 *   type (below);
 * - a free-form object property (`type: object` with `additionalProperties: true` and no
 *   `properties`), whose fields the document does not name, as the `JSONObject` it arrives in;
 * - `nullable`, and a property not in `required`, both as a nullable property;
 * - `description`, as KDoc; `example`, `minItems` and `maxItems`, which say nothing about reading,
 *   are ignored.
 *
 * Reading is strict: a required property that is missing or null, or a value of the wrong JSON
 * type, throws `JSONException` naming the property, rather than being coerced.
 *
 * A string `enum` is never emitted as a Kotlin `enum class`. An enum class cannot hold a value it
 * does not list, so the day the API adds a value, every response carrying it would fail to read in
 * apps already shipped. Instead it becomes an inline value class over `String` with one constant
 * per value the document names: a value the document does not name still reads, and writes back
 * unchanged, and code compares against the named constants as it would against enum entries.
 *
 * Anything else throws [UnsupportedSchemaException].
 */
class KotlinEmitter(document: Json, private val listed: List<String>) {
    private val schemas: List<Pair<String, Json>>

    init {
        val components = document["components"]?.get("schemas")

        if (components !is Json.Object) {
            throw UnsupportedSchemaException("document", "it has no components.schemas")
        }

        schemas = components.members
    }

    companion object {
        /** The package every generated file declares. */
        const val PACKAGE = "com.canopyio.generated"

        /** The keywords a schema may carry, beyond those that decide its type. */
        private val IGNORED_KEYWORDS = setOf("description", "example", "minItems", "maxItems")

        /** Hard keywords, which cannot name a property without backticks. */
        private val KOTLIN_KEYWORDS =
            setOf(
                "as",
                "break",
                "class",
                "continue",
                "do",
                "else",
                "false",
                "for",
                "fun",
                "if",
                "in",
                "interface",
                "is",
                "null",
                "object",
                "package",
                "return",
                "super",
                "this",
                "throw",
                "true",
                "try",
                "typealias",
                "typeof",
                "val",
                "var",
                "when",
                "while",
            )

        /** The Kotlin type name for a schema. */
        fun typeName(schema: String): String = schema.removeSuffix("Dto")

        /**
         * A JSON name as a lower camel case Kotlin name: `end_session_endpoint` becomes
         * `endSessionEndpoint` and `node_id` becomes `nodeId`, as the Android Kotlin style guide
         * writes acronyms. A name already in camel case is kept.
         */
        fun propertyName(name: String, location: String): String {
            val words = name.split("_")
            val result =
                words.first() +
                    words.drop(1).joinToString("") { word ->
                        word.lowercase().replaceFirstChar { it.uppercase() }
                    }

            if (!Regex("[a-z][A-Za-z0-9]*").matches(result) || result in KOTLIN_KEYWORDS) {
                throw UnsupportedSchemaException(location, "\"$name\" does not make a Kotlin name")
            }

            return result
        }

        /** An enum value as a constant name: `app_wide` and `appWide` both become `APP_WIDE`. */
        fun constantName(value: String, location: String): String {
            val result = value.replace(Regex("([a-z0-9])([A-Z])"), "$1_$2").uppercase()

            if (!Regex("[A-Z][A-Z0-9_]*").matches(result)) {
                throw UnsupportedSchemaException(location, "\"$value\" does not make a Kotlin name")
            }

            return result
        }

        /** [text] as a Kotlin string literal. */
        private fun literal(text: String): String {
            val escaped =
                text
                    .replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("$", "\\$")
                    .replace("\n", "\\n")

            return "\"$escaped\""
        }

        /** A description as KDoc paragraphs, made safe to sit inside a block comment. */
        private fun kdoc(paragraphs: List<String>, indent: String): String {
            val text = paragraphs.filter { it.isNotBlank() }

            if (text.isEmpty()) {
                return ""
            }

            val body =
                text
                    .joinToString("\n\n")
                    .replace("*/", "*&#47;")
                    .replace("/*", "&#47;*")
                    .lines()
                    .joinToString("\n") { if (it.isBlank()) "$indent *" else "$indent * $it" }

            return "$indent/**\n$body\n$indent */\n"
        }

        private fun description(schema: Json): String? =
            (schema["description"] as? Json.Text)?.value

        /**
         * Throws when [schema] carries a keyword outside [allowed] and the ignored ones: a keyword
         * this generator does not know may change what the API sends, so it is not passed over in
         * silence.
         */
        private fun allowOnly(allowed: Set<String>, schema: Json, location: String) {
            if (schema !is Json.Object) {
                throw UnsupportedSchemaException(location, "a schema must be an object")
            }

            for ((key, _) in schema.members) {
                if (key !in allowed && key !in IGNORED_KEYWORDS) {
                    throw UnsupportedSchemaException(
                        location,
                        "the keyword \"$key\" is not handled",
                    )
                }
            }
        }

        private fun strings(value: Json?, location: String): List<String> {
            if (value !is Json.Array) {
                throw UnsupportedSchemaException(location, "expected an array of strings")
            }

            return value.elements.map { element ->
                if (element !is Json.Text) {
                    throw UnsupportedSchemaException(location, "expected an array of strings")
                }

                element.value
            }
        }
    }

    /** The shape of a value, and how it is read from and written to `org.json`. */
    private sealed interface ValueType {
        val kotlin: String

        /** Reads [value], a non-null `Any` expression, reporting failures at [location]. */
        fun read(value: String, location: String, depth: Int): String

        /** The value to hand `JSONObject.put` or `JSONArray.put` for [value]. */
        fun write(value: String, depth: Int): String

        data class Primitive(override val kotlin: String, val reader: String) : ValueType {
            override fun read(value: String, location: String, depth: Int) =
                "$reader($value, ${literal(location)})"

            override fun write(value: String, depth: Int) = value
        }

        data class Reference(override val kotlin: String) : ValueType {
            override fun read(value: String, location: String, depth: Int) =
                "$kotlin.fromJson(readObject($value, ${literal(location)}))"

            override fun write(value: String, depth: Int) = "$value.toJson()"
        }

        data class OpenString(override val kotlin: String) : ValueType {
            override fun read(value: String, location: String, depth: Int) =
                "$kotlin(readString($value, ${literal(location)}))"

            override fun write(value: String, depth: Int) = "$value.rawValue"
        }

        data class ListOf(val item: ValueType) : ValueType {
            override val kotlin = "List<${item.kotlin}>"

            override fun read(value: String, location: String, depth: Int): String {
                val array = "array$depth"
                val index = "index$depth"
                val element = item.read("$array.get($index)", "$location[]", depth + 1)

                return "readArray($value, ${literal(location)}).let { $array -> " +
                    "List($array.length()) { $index -> $element } }"
            }

            override fun write(value: String, depth: Int): String {
                val array = "array$depth"
                val element = "element$depth"

                return "JSONArray().also { $array -> $value.forEach { $element -> " +
                    "$array.put(${item.write(element, depth + 1)}) } }"
            }
        }
    }

    /** Every listed schema as Kotlin, in the order listed, after [header], formatted. */
    fun emit(header: String): String {
        val declarations = listed.map { name ->
            val schema =
                schemas.firstOrNull { it.first == name }?.second
                    ?: throw UnsupportedSchemaException(
                        name,
                        "no schema of this name in the document",
                    )

            classDeclaration(name, schema)
        }
        val source = buildString {
            append(header)
            append("package $PACKAGE\n\n")
            append("import org.json.JSONArray\n")
            append("import org.json.JSONException\n")
            append("import org.json.JSONObject\n\n")
            append(declarations.joinToString("\n"))

            // Only the helpers this file calls, so none is left unused.
            for (helper in HELPERS) {
                val helperName = Regex("fun (?:JSONObject\\.)?(\\w+)").find(helper)!!.groupValues[1]

                if (declarations.any { "$helperName(" in it }) {
                    append("\n")
                    append(helper.trimIndent())
                    append("\n")
                }
            }
        }

        return Formatter.format(Formatter.KOTLINLANG_FORMAT, source)
    }

    private fun classDeclaration(name: String, schema: Json): String {
        allowOnly(setOf("type", "properties", "required"), schema, name)

        val properties = schema["properties"]

        if (schema["type"] != Json.Text("object") || properties !is Json.Object) {
            throw UnsupportedSchemaException(
                name,
                "only an object schema with properties is handled",
            )
        }

        val required = strings(schema["required"] ?: Json.Array(emptyList()), "$name.required")
        val typeName = typeName(name)
        val parameters = StringBuilder()
        val nested = StringBuilder()
        val nestedNames = mutableSetOf(typeName, "Companion")
        val reads = StringBuilder()
        val writes = StringBuilder()

        for ((key, property) in properties.members) {
            val location = "$name.$key"
            val kotlinName = propertyName(key, location)
            val type: ValueType

            if (property["enum"] != null) {
                val nestedName = kotlinName.replaceFirstChar { it.uppercase() }

                if (!nestedNames.add(nestedName)) {
                    throw UnsupportedSchemaException(location, "two nested types named $nestedName")
                }

                nested.append(openStringDeclaration(nestedName, property, location))
                type = ValueType.OpenString(nestedName)
            } else {
                type = valueType(property, location, nullableAllowed = true)
            }

            val optional = property["nullable"] == Json.Bool(true) || key !in required
            val keyLiteral = literal(key)

            parameters.append(kdoc(listOfNotNull(description(property)), "    "))
            parameters.append("    val $kotlinName: ${type.kotlin}${if (optional) "?" else ""},\n")

            if (optional) {
                reads.append(
                    "            $kotlinName = json.optionalValue($keyLiteral)?.let { value -> " +
                        "${type.read("value", location, 0)} },\n"
                )
                writes.append(
                    "        if ($kotlinName != null) {\n" +
                        "            json.put($keyLiteral, ${type.write(kotlinName, 0)})\n" +
                        "        }\n\n"
                )
            } else {
                val value = "json.requiredValue($keyLiteral, ${literal(location)})"

                reads.append("            $kotlinName = ${type.read(value, location, 0)},\n")
                writes.append("        json.put($keyLiteral, ${type.write(kotlinName, 0)})\n\n")
            }
        }

        return buildString {
            append(kdoc(listOfNotNull(description(schema), "The OpenAPI schema `$name`."), ""))
            append("internal data class $typeName(\n")
            append(parameters)
            append(") {\n")
            append(nested)
            append("    /** This value as the JSON object the API reads and writes. */\n")
            append("    fun toJson(): JSONObject {\n")
            append("        val json = JSONObject()\n\n")
            append(writes)
            append("        return json\n")
            append("    }\n\n")
            append("    companion object {\n")
            append(
                "        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */\n"
            )
            append("        fun fromJson(json: JSONObject): $typeName =\n")
            append("            $typeName(\n")
            append(reads)
            append("            )\n")
            append("    }\n")
            append("}\n")
        }
    }

    private fun openStringDeclaration(name: String, schema: Json, location: String): String {
        allowOnly(setOf("type", "enum", "nullable"), schema, location)

        if (schema["type"] != Json.Text("string")) {
            throw UnsupportedSchemaException(location, "only a string enum is handled")
        }

        val values = strings(schema["enum"], "$location.enum")
        val constants = mutableSetOf<String>()

        return buildString {
            append("    /**\n")
            append(
                "     * An open set of values: those the document names are the constants below, and any\n"
            )
            append("     * other value the API sends still reads, as itself.\n")
            append("     */\n")
            append("    @JvmInline\n")
            append("    value class $name(val rawValue: String) {\n")
            append("        companion object {\n")

            for (value in values) {
                val constant = constantName(value, "$location.enum")

                if (!constants.add(constant)) {
                    throw UnsupportedSchemaException("$location.enum", "two values make $constant")
                }

                append("            val $constant: $name = $name(${literal(value)})\n")
            }

            append("        }\n")
            append("    }\n\n")
        }
    }

    /**
     * The type of a property or an array's items, when it is not an enum. `nullable` is handled on
     * a property only; the caller makes the property nullable.
     */
    private fun valueType(schema: Json, location: String, nullableAllowed: Boolean): ValueType {
        val nullable = if (nullableAllowed) setOf("nullable") else emptySet()
        val reference = schema["\$ref"]

        if (reference is Json.Text) {
            allowOnly(setOf("\$ref"), schema, location)

            val prefix = "#/components/schemas/"

            if (!reference.value.startsWith(prefix)) {
                throw UnsupportedSchemaException(location, "a \$ref outside components.schemas")
            }

            val target = reference.value.removePrefix(prefix)

            if (target !in listed) {
                throw UnsupportedSchemaException(
                    location,
                    "refers to $target, which is not listed; add it to tools/sources.json",
                )
            }

            return ValueType.Reference(typeName(target))
        }

        if (schema["enum"] != null) {
            throw UnsupportedSchemaException(location, "an enum is handled only as a property")
        }

        val primitive =
            when (schema["type"]) {
                Json.Text("string") -> ValueType.Primitive("String", "readString")
                Json.Text("number") -> ValueType.Primitive("Double", "readDouble")
                Json.Text("integer") -> ValueType.Primitive("Int", "readInt")
                Json.Text("boolean") -> ValueType.Primitive("Boolean", "readBoolean")
                else -> null
            }

        if (primitive != null) {
            allowOnly(setOf("type") + nullable, schema, location)

            return primitive
        }

        if (schema["type"] == Json.Text("array")) {
            allowOnly(setOf("type", "items") + nullable, schema, location)

            val items =
                schema["items"]
                    ?: throw UnsupportedSchemaException(location, "an array without items")

            return ValueType.ListOf(valueType(items, "$location[]", nullableAllowed = false))
        }

        if (schema["type"] == Json.Text("object")) {
            allowOnly(setOf("type", "additionalProperties") + nullable, schema, location)

            if (schema["additionalProperties"] != Json.Bool(true)) {
                throw UnsupportedSchemaException(
                    location,
                    "an inline object is handled only with additionalProperties: true",
                )
            }

            return ValueType.Primitive("JSONObject", "readObject")
        }

        throw UnsupportedSchemaException(location, "a schema of this type is not handled")
    }
}

/**
 * The reading helpers every generated file ends with. Private to the file, so each generated file
 * stands alone and the SDK carries no runtime library for them. `JSONObject.isNull` is true for a
 * key that is missing as well as one that is null.
 */
private val HELPERS: List<String> =
    listOf(
        """
private fun JSONObject.requiredValue(key: String, location: String): Any {
    if (isNull(key)) {
        throw JSONException("${'$'}location is missing")
    }

    return get(key)
}
""",
        """
private fun JSONObject.optionalValue(key: String): Any? {
    if (isNull(key)) {
        return null
    }

    return get(key)
}
""",
        """
private fun readString(value: Any, location: String): String {
    if (value !is String) {
        throw JSONException("${'$'}location is not a string")
    }

    return value
}
""",
        """
private fun readDouble(value: Any, location: String): Double {
    if (value !is Number) {
        throw JSONException("${'$'}location is not a number")
    }

    return value.toDouble()
}
""",
        """
private fun readInt(value: Any, location: String): Int {
    if (value !is Number) {
        throw JSONException("${'$'}location is not a number")
    }

    val number = value.toDouble()

    if (number % 1.0 != 0.0 || number < Int.MIN_VALUE || number > Int.MAX_VALUE) {
        throw JSONException("${'$'}location is not an integer")
    }

    return value.toInt()
}
""",
        """
private fun readBoolean(value: Any, location: String): Boolean {
    if (value !is Boolean) {
        throw JSONException("${'$'}location is not a boolean")
    }

    return value
}
""",
        """
private fun readObject(value: Any, location: String): JSONObject {
    if (value !is JSONObject) {
        throw JSONException("${'$'}location is not an object")
    }

    return value
}
""",
        """
private fun readArray(value: Any, location: String): JSONArray {
    if (value !is JSONArray) {
        throw JSONException("${'$'}location is not an array")
    }

    return value
}
""",
    )
