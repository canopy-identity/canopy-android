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
 * The listed schemas, and every schema they refer to through `$ref`, each become a data class with
 * a `fromJson` that reads it from an `org.json.JSONObject` and a `toJson` that writes it back. The
 * listed ones come first, in the order listed, then those they refer to, in the order they are
 * reached. `org.json` ships with Android, so the generated code needs no library in the published
 * SDK.
 *
 * A type is internal unless it is public: a schema named in `publicNames`, or one a public schema
 * refers to, is emitted `public`, with `public` properties, an internal constructor, internal
 * reading and writing, and KDoc on every member. Its name is the one `publicNames` gives, else the
 * schema's name without its `ResponseDto` or `Dto` suffix. A key and value that both end in `*` in
 * `publicNames` are a prefix rule: a public schema it does not name, whose name starts with the
 * key's prefix, takes the value's prefix in its place before the suffix is dropped
 * (`IdentityAuthTheme*` to `DirectAuthTheme*` names `IdentityAuthThemeColorsDto`
 * `DirectAuthThemeColors`); the longest prefix that matches wins. An internal type is named after
 * its schema without its `Dto` suffix. Two schemas that would make the same name stop the
 * generator, and so does a public name holding `Dto`: give the schema a name in `publicNames`.
 *
 * What it handles:
 * - an object schema with `properties` and `required`;
 * - properties of type `string`, `number` (`Double`), `integer` (`Int`, or `Long` with the format
 *   `int64`), `boolean` and `array`, a `$ref` to another schema, an `allOf` holding a single `$ref`
 *   (how the document attaches a description or `nullable` to a reference), and a `string` with an
 *   `enum`, alone or as an array's items, which becomes a nested open type (below);
 * - an object property with `additionalProperties`: `true` and no `properties` as the `JSONObject`
 *   it arrives in (internal types only), a string schema as `Map<String, String>`, and a `oneOf` of
 *   string, number and boolean as `Map<String, SignupAnswer>`, or `Map<String, SignupAnswer?>` when
 *   it is `nullable`;
 * - `nullable`, and a property not in `required`, both as a nullable property;
 * - `description`, as KDoc; `example`, `default`, `format` (beyond `int64`), `minItems`,
 *   `maxItems`, `minLength`, `maxLength` and `pattern`, which say nothing about reading, are
 *   ignored.
 *
 * Reading is strict: a required property that is missing or null, or a value of the wrong JSON
 * type, throws `JSONException` naming the property, rather than being coerced.
 *
 * A string `enum` is never emitted as a Kotlin `enum class`. An enum class cannot hold a value it
 * does not list, so the day the API adds a value, every response carrying it would fail to read in
 * apps already shipped. Instead it becomes an inline value class over `String` with one constant
 * per value the document names: a value the document does not name still reads, and writes back
 * unchanged, and code compares against the named constants as it would against enum entries. Its
 * name is the property's, capitalized, without a final `s` when the property is an array.
 *
 * Anything else throws [UnsupportedSchemaException].
 */
class KotlinEmitter(
    document: Json,
    private val listed: List<String>,
    publicNames: Map<String, String> = emptyMap(),
) {
    private val schemas: Map<String, Json>

    /** Every schema emitted, in the order emitted. */
    val order: List<String>

    /** The Kotlin type name of each emitted schema. */
    val names: Map<String, String>

    /** The schemas emitted as public types. */
    val publicSchemas: Set<String>

    init {
        val components = document["components"]?.get("schemas")

        if (components !is Json.Object) {
            throw UnsupportedSchemaException("document", "it has no components.schemas")
        }

        schemas =
            LinkedHashMap<String, Json>().apply {
                components.members.forEach { putIfAbsent(it.first, it.second) }
            }
        order = closure(listed)

        val exact = LinkedHashMap<String, String>()
        val prefixes = ArrayList<Pair<String, String>>()

        for ((key, value) in publicNames) {
            if (!key.endsWith("*") && !value.endsWith("*")) {
                exact[key] = value

                continue
            }

            if (!key.endsWith("*") || !value.endsWith("*") || key.length < 2 || value.length < 2) {
                throw UnsupportedSchemaException(
                    key,
                    "a prefix rule in the public map ends both its key and its value with *",
                )
            }

            prefixes += key.dropLast(1) to value.dropLast(1)
        }

        prefixes.sortByDescending { it.first.length }

        for (name in exact.keys.sorted()) {
            if (name !in order) {
                throw UnsupportedSchemaException(
                    name,
                    "named public, but no listed schema refers to it; list it in tools/sources.json",
                )
            }
        }

        publicSchemas = closure(exact.keys.sorted()).toSet()

        for ((from, _) in prefixes) {
            if (publicSchemas.none { exact[it] == null && it.startsWith(from) }) {
                throw UnsupportedSchemaException(
                    "$from*",
                    "a prefix rule in the public map that names no public schema",
                )
            }
        }

        val assigned = LinkedHashMap<String, String>()
        val owners = HashMap<String, String>()

        for (schema in order) {
            val name =
                when {
                    exact[schema] != null -> exact.getValue(schema)
                    schema in publicSchemas -> {
                        val rule = prefixes.firstOrNull { schema.startsWith(it.first) }
                        val renamed =
                            if (rule == null) schema
                            else rule.second + schema.drop(rule.first.length)

                        if (renamed.endsWith("ResponseDto")) {
                            renamed.removeSuffix("ResponseDto")
                        } else {
                            typeName(renamed)
                        }
                    }
                    else -> typeName(schema)
                }

            if (schema in publicSchemas && "Dto" in name) {
                throw UnsupportedSchemaException(
                    schema,
                    "makes the public name $name, which holds Dto; give it a name in the public " +
                        "map of tools/sources.json",
                )
            }

            val other = owners[name]

            if (other != null) {
                throw UnsupportedSchemaException(
                    schema,
                    "makes the Kotlin name $name, as $other does; give one a name in the public " +
                        "map of tools/sources.json",
                )
            }

            owners[name] = schema
            assigned[schema] = name
        }

        names = assigned
    }

    /** The Kotlin type names declared, in the order declared, internal and public together. */
    val typeNames: List<String>
        get() = order.map { names.getValue(it) }

    /** The Kotlin type names [emitPublic] declares, in the order declared. */
    val publicTypeNames: List<String>
        get() = order.filter { it in publicSchemas }.map { names.getValue(it) }

    companion object {
        /** The package the internal types are declared in. */
        const val PACKAGE = "com.canopyio.generated"

        /**
         * The package the public types are declared in: the SDK's own, so an app imports the whole
         * public API from one package. Their file still sits in the generated directory.
         */
        const val PUBLIC_PACKAGE = "com.canopyio"

        /**
         * The fields, by the name the API gives them, whose values are secrets: a type holding one
         * prints it redacted, so an app that logs a value writes no secret to the log.
         */
        val SECRET_FIELDS: Set<String> =
            setOf(
                "access_token",
                "refresh_token",
                "id_token",
                "challenge_token",
                "enrollment_token",
                "completion_token",
                "trusted_device_token",
                "step_up_token",
                "sso_token",
                "passkey_token",
                "transit_token",
                "link_code",
                "code_verifier",
                "recovery_codes",
                "manual_entry_key",
                "otpauth_uri",
                "password",
                "current_password",
                "new_password",
            )

        /** What a secret prints as. */
        private const val REDACTED = "<redacted>"

        /** The hand-written type an answer to a sign-up field is read as. */
        private const val SIGNUP_ANSWER = "SignupAnswer"

        private const val REFERENCE_PREFIX = "#/components/schemas/"

        /** The keywords a schema may carry, beyond those that decide its type. */
        private val IGNORED_KEYWORDS =
            setOf(
                "description",
                "example",
                "default",
                "format",
                "minItems",
                "maxItems",
                "minLength",
                "maxLength",
                "pattern",
            )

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

        /** The Kotlin type name for an internal schema: its name without its `Dto` suffix. */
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

        /**
         * An enum value as a constant name: `app_wide` and `appWide` both become `APP_WIDE`, and
         * `sans-serif` becomes `SANS_SERIF`.
         */
        fun constantName(value: String, location: String): String {
            val result =
                value.replace('-', '_').replace(Regex("([a-z0-9])([A-Z])"), "$1_$2").uppercase()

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

        /** Every schema a schema refers to, in the order the document declares them. */
        private fun references(value: Json, location: String): List<String> =
            when (value) {
                is Json.Object ->
                    value.members.flatMap { (key, member) ->
                        if (key == "\$ref" && member is Json.Text) {
                            if (!member.value.startsWith(REFERENCE_PREFIX)) {
                                throw UnsupportedSchemaException(
                                    location,
                                    "a \$ref outside components.schemas",
                                )
                            }

                            listOf(member.value.removePrefix(REFERENCE_PREFIX))
                        } else {
                            references(member, location)
                        }
                    }
                is Json.Array -> value.elements.flatMap { references(it, location) }
                else -> emptyList()
            }
    }

    /** `roots` and every schema they refer to, in the order reached, breadth first. */
    private fun closure(roots: List<String>): List<String> {
        val reached = ArrayList<String>()
        val queue = ArrayDeque(roots)

        while (queue.isNotEmpty()) {
            val name = queue.removeFirst()

            if (name in reached) {
                continue
            }

            val schema =
                schemas[name]
                    ?: throw UnsupportedSchemaException(
                        name,
                        "no schema of this name in the document",
                    )

            reached += name
            queue += references(schema, name)
        }

        return reached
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

        data class Answer(override val kotlin: String) : ValueType {
            override fun read(value: String, location: String, depth: Int) =
                "readSignupAnswer($value, ${literal(location)})"

            override fun write(value: String, depth: Int) = "writeSignupAnswer($value)"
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

        /** An object whose keys the document does not name, each value read as [value]. */
        data class MapOf(val value: ValueType, val nullableValues: Boolean) : ValueType {
            override val kotlin = "Map<String, ${value.kotlin}${if (nullableValues) "?" else ""}>"

            override fun read(value: String, location: String, depth: Int): String {
                val json = "object$depth"
                val key = "key$depth"
                val inner = this.value.read("$json.get($key)", "$location{}", depth + 1)
                val entry =
                    if (nullableValues) {
                        "if ($json.isNull($key)) null else $inner"
                    } else {
                        inner
                    }

                return "readObject($value, ${literal(location)}).let { $json -> " +
                    "$json.keys().asSequence().associateWith { $key -> $entry } }"
            }

            override fun write(value: String, depth: Int): String {
                val json = "object$depth"
                val key = "key$depth"
                val element = "value$depth"
                val written = this.value.write(element, depth + 1)
                val put =
                    if (nullableValues) {
                        "$element?.let { $element -> $written } ?: JSONObject.NULL"
                    } else {
                        written
                    }

                return "JSONObject().also { $json -> $value.forEach { ($key, $element) -> " +
                    "$json.put($key, $put) } }"
            }
        }
    }

    /**
     * The internal types as Kotlin, in package [PACKAGE], after [header], formatted. They import
     * the public types they refer to from [PUBLIC_PACKAGE].
     */
    fun emit(header: String): String =
        file(header, PACKAGE, order.filter { it !in publicSchemas }, imported = publicTypeNames)

    /**
     * The public types as Kotlin, in package [PUBLIC_PACKAGE], after [header], formatted; `null`
     * when no schema is public.
     */
    fun emitPublic(header: String): String? {
        val public = order.filter { it in publicSchemas }

        if (public.isEmpty()) {
            return null
        }

        return file(header, PUBLIC_PACKAGE, public, imported = emptyList())
    }

    private fun file(
        header: String,
        packageName: String,
        emitted: List<String>,
        imported: List<String>,
    ): String {
        val declarations = emitted.map { name -> classDeclaration(name, schemas.getValue(name)) }
        // Every import a file may need; the formatter removes those it does not use.
        val imports = buildList {
            if (packageName != PUBLIC_PACKAGE) {
                add("$PUBLIC_PACKAGE.$SIGNUP_ANSWER")
                imported.forEach { add("$PUBLIC_PACKAGE.$it") }
            }

            add("org.json.JSONArray")
            add("org.json.JSONException")
            add("org.json.JSONObject")
        }
            .sorted()
        val source = buildString {
            append(header)
            append("package $packageName\n\n")
            imports.forEach { append("import $it\n") }
            append("\n")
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

        val isPublic = name in publicSchemas
        val access = if (isPublic) "public " else ""
        val required = strings(schema["required"] ?: Json.Array(emptyList()), "$name.required")
        val typeName = names.getValue(name)
        val parameters = StringBuilder()
        val nested = StringBuilder()
        val nestedNames = mutableSetOf(typeName, "Companion")
        val reads = StringBuilder()
        val writes = StringBuilder()
        val printed = ArrayList<String>()

        for ((key, property) in properties.members) {
            val location = "$name.$key"
            val kotlinName = propertyName(key, location)
            val capitalized = kotlinName.replaceFirstChar { it.uppercase() }
            val items = property["items"]
            val type: ValueType

            if (property["enum"] != null) {
                if (!nestedNames.add(capitalized)) {
                    throw UnsupportedSchemaException(
                        location,
                        "two nested types named $capitalized",
                    )
                }

                nested.append(openStringDeclaration(capitalized, property, location, isPublic))
                type = ValueType.OpenString(capitalized)
            } else if (property["type"] == Json.Text("array") && items?.get("enum") != null) {
                val nestedName = capitalized.removeSuffix("s")

                if (!nestedNames.add(nestedName)) {
                    throw UnsupportedSchemaException(location, "two nested types named $nestedName")
                }

                allowOnly(setOf("type", "items", "nullable"), property, location)
                nested.append(openStringDeclaration(nestedName, items, "$location[]", isPublic))
                type = ValueType.ListOf(ValueType.OpenString(nestedName))
            } else {
                type = valueType(property, location, nullableAllowed = true, isPublic = isPublic)
            }

            val optional = property["nullable"] == Json.Bool(true) || key !in required
            val keyLiteral = literal(key)

            printed +=
                when {
                    key !in SECRET_FIELDS -> "$kotlinName=\$$kotlinName"
                    optional ->
                        "$kotlinName=\${if ($kotlinName == null) \"null\" else \"$REDACTED\"}"
                    else -> "$kotlinName=$REDACTED"
                }
            val documentation =
                description(property) ?: if (isPublic) "The `$key` the API sends." else null

            parameters.append(kdoc(listOfNotNull(documentation), "    "))
            parameters.append(
                "    ${access}val $kotlinName: ${type.kotlin}${if (optional) "?" else ""},\n"
            )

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

        val inner = if (isPublic) "internal " else ""
        val constructor = if (isPublic) " internal constructor" else ""

        return buildString {
            append(kdoc(listOfNotNull(description(schema), "The OpenAPI schema `$name`."), ""))
            if (isPublic) {
                append("@ConsistentCopyVisibility\n")
            }

            append("${access.ifEmpty { "internal " }}data class $typeName$constructor(\n")
            append(parameters)
            append(") {\n")
            append(nested)
            append("    /** This value as the JSON object the API reads and writes. */\n")
            append("    ${inner}fun toJson(): JSONObject {\n")
            append("        val json = JSONObject()\n\n")
            append(writes)
            append("        return json\n")
            append("    }\n\n")
            append("    /** Reading the value from the JSON object the API sends. */\n")
            append("    ${inner}companion object {\n")
            append(
                "        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */\n"
            )
            append("        fun fromJson(json: JSONObject): $typeName =\n")
            append("            $typeName(\n")
            append(reads)
            append("            )\n")
            append("    }\n")

            if (properties.members.any { (key, _) -> key in SECRET_FIELDS }) {
                append("\n")
                append(
                    "    /** This value with its secrets redacted, so a log of it holds none. */\n"
                )
                append(
                    "    override fun toString(): String =\n" +
                        "        \"$typeName(${printed.joinToString(", ")})\"\n"
                )
            }

            append("}\n")
        }
    }

    private fun openStringDeclaration(
        name: String,
        schema: Json,
        location: String,
        isPublic: Boolean,
    ): String {
        allowOnly(setOf("type", "enum", "nullable"), schema, location)

        if (schema["type"] != Json.Text("string")) {
            throw UnsupportedSchemaException(location, "only a string enum is handled")
        }

        val access = if (isPublic) "public " else ""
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
            append("    ${access}value class $name(\n")

            if (isPublic) {
                append("        /** The value as the API sends it. */\n")
            }

            append("        ${access}val rawValue: String\n")
            append("    ) {\n")

            if (isPublic) {
                append("        /** The values the document names. */\n")
            }

            append("        ${access}companion object {\n")

            for (value in values) {
                val constant = constantName(value, "$location.enum")

                if (!constants.add(constant)) {
                    throw UnsupportedSchemaException("$location.enum", "two values make $constant")
                }

                if (isPublic) {
                    append("            /** `$value`. */\n")
                }

                append("            ${access}val $constant: $name = $name(${literal(value)})\n")
            }

            append("        }\n")
            append("    }\n\n")
        }
    }

    /**
     * The type of a property or an array's items, when it is not an enum. `nullable` is handled on
     * a property only; the caller makes the property nullable.
     */
    private fun valueType(
        schema: Json,
        location: String,
        nullableAllowed: Boolean,
        isPublic: Boolean,
    ): ValueType {
        val nullable = if (nullableAllowed) setOf("nullable") else emptySet()
        val reference = schema["\$ref"]

        if (reference is Json.Text) {
            allowOnly(setOf("\$ref"), schema, location)

            val target = reference.value.removePrefix(REFERENCE_PREFIX)
            val name =
                names[target]
                    ?: throw UnsupportedSchemaException(location, "refers to $target, not emitted")

            return ValueType.Reference(name)
        }

        val parts = schema["allOf"]

        if (parts is Json.Array) {
            allowOnly(setOf("allOf", "type") + nullable, schema, location)

            val declared = schema["type"]

            if (declared != null && declared != Json.Text("object")) {
                throw UnsupportedSchemaException(location, "an allOf of a type other than object")
            }

            val only = parts.elements.singleOrNull()

            if (only == null || only["\$ref"] == null) {
                throw UnsupportedSchemaException(
                    location,
                    "an allOf is handled only around a single \$ref",
                )
            }

            return valueType(only, location, nullableAllowed = false, isPublic = isPublic)
        }

        if (schema["enum"] != null) {
            throw UnsupportedSchemaException(location, "an enum is handled only as a property")
        }

        val primitive =
            when (schema["type"]) {
                Json.Text("string") -> ValueType.Primitive("String", "readString")
                Json.Text("number") -> ValueType.Primitive("Double", "readDouble")
                Json.Text("integer") ->
                    if (schema["format"] == Json.Text("int64")) {
                        ValueType.Primitive("Long", "readLong")
                    } else {
                        ValueType.Primitive("Int", "readInt")
                    }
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

            return ValueType.ListOf(
                valueType(items, "$location[]", nullableAllowed = false, isPublic = isPublic)
            )
        }

        if (schema["type"] == Json.Text("object")) {
            allowOnly(setOf("type", "additionalProperties") + nullable, schema, location)

            return mapType(schema["additionalProperties"], location, isPublic)
        }

        throw UnsupportedSchemaException(location, "a schema of this type is not handled")
    }

    /**
     * The type of an object whose fields the document does not name, from what its
     * `additionalProperties` says each value is.
     */
    private fun mapType(values: Json?, location: String, isPublic: Boolean): ValueType {
        if (values == Json.Bool(true)) {
            if (isPublic) {
                throw UnsupportedSchemaException(
                    location,
                    "a free-form object in a public schema is not handled",
                )
            }

            return ValueType.Primitive("JSONObject", "readObject")
        }

        if (values is Json.Object && values["type"] != null) {
            allowOnly(setOf("type"), values, "$location{}")

            if (values["type"] != Json.Text("string")) {
                throw UnsupportedSchemaException(
                    "$location{}",
                    "only string values are handled by type",
                )
            }

            return ValueType.MapOf(ValueType.Primitive("String", "readString"), false)
        }

        if (values is Json.Object && values["oneOf"] != null) {
            allowOnly(setOf("oneOf", "nullable"), values, "$location{}")

            val variants =
                values["oneOf"] as? Json.Array
                    ?: throw UnsupportedSchemaException("$location{}", "a oneOf must be an array")
            val types =
                variants.elements.map { variant ->
                    allowOnly(setOf("type"), variant, "$location{}")

                    (variant["type"] as? Json.Text)?.value
                        ?: throw UnsupportedSchemaException(
                            "$location{}",
                            "a oneOf variant with no type",
                        )
                }

            if (types.sorted() != listOf("boolean", "number", "string")) {
                throw UnsupportedSchemaException(
                    "$location{}",
                    "a oneOf is handled only as one of string, number and boolean",
                )
            }

            return ValueType.MapOf(
                ValueType.Answer(SIGNUP_ANSWER),
                values["nullable"] == Json.Bool(true),
            )
        }

        throw UnsupportedSchemaException(
            location,
            "an inline object is handled only with additionalProperties",
        )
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
private fun readLong(value: Any, location: String): Long {
    if (value !is Number) {
        throw JSONException("${'$'}location is not a number")
    }

    val number = value.toDouble()

    if (number % 1.0 != 0.0 || number < Long.MIN_VALUE || number > Long.MAX_VALUE) {
        throw JSONException("${'$'}location is not an integer")
    }

    return value.toLong()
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
private fun readSignupAnswer(value: Any, location: String): SignupAnswer =
    when (value) {
        is Boolean -> SignupAnswer.Flag(value)
        is Number -> SignupAnswer.Number(value.toDouble())
        is String -> SignupAnswer.Text(value)
        else -> throw JSONException("${'$'}location is not a string, number or boolean")
    }
""",
        """
private fun writeSignupAnswer(answer: SignupAnswer): Any =
    when (answer) {
        is SignupAnswer.Flag -> answer.value
        is SignupAnswer.Number -> answer.value
        is SignupAnswer.Text -> answer.value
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
