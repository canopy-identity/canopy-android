package com.canopyio.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class KotlinEmitterTest {
    private fun document(schemas: String): Json =
        JsonParser.parse("""{"components":{"schemas":$schemas}}""")

    private fun emit(schemas: String, listed: List<String>): String =
        KotlinEmitter(document(schemas), listed)
            .emit(kotlinHeader("https://example.test/spec.json"))

    @Test
    fun stringEnumBecomesAnOpenValueClassNeverAnEnumClass() {
        val source =
            emit(
                """{"CheckDto":{"type":"object","required":["scope"],"properties":{
                    "scope":{"type":"string","enum":["node","app_wide"]}}}}""",
                listOf("CheckDto"),
            )

        assertTrue(source.contains("value class Scope(val rawValue: String)"))
        assertTrue(source.contains("val APP_WIDE: Scope = Scope(\"app_wide\")"))
        assertFalse(source.contains("enum class"))
    }

    @Test
    fun aTypeHoldingASecretPrintsItRedacted() {
        val source =
            emit(
                """{"TokensDto":{"type":"object","required":["access_token","expires_in"],
                    "properties":{
                    "access_token":{"type":"string"},
                    "refresh_token":{"type":"string","nullable":true},
                    "expires_in":{"type":"integer"}}},
                  "PlainDto":{"type":"object","properties":{"name":{"type":"string"}}}}""",
                listOf("TokensDto", "PlainDto"),
            )

        assertTrue(
            source.contains(
                "\"Tokens(accessToken=<redacted>, " +
                    "refreshToken=\${if (refreshToken == null) \"null\" else \"<redacted>\"}, " +
                    "expiresIn=\$expiresIn)\""
            )
        )
        assertEquals(1, Regex("override fun toString").findAll(source).count())
    }

    @Test
    fun freeFormObjectIsKeptAsTheJsonObjectItArrivesIn() {
        val source =
            emit(
                """{"ErrorDto":{"type":"object","required":["code"],"properties":{
                    "code":{"type":"string"},
                    "data":{"type":"object","additionalProperties":true}}}}""",
                listOf("ErrorDto"),
            )

        assertTrue(source.contains("val data: JSONObject?"))
        assertTrue(source.contains("readObject(value, \"ErrorDto.data\")"))
        assertTrue(source.contains("json.put(\"data\", data)"))
    }

    @Test
    fun inlineObjectWithNamedPropertiesIsRefused() {
        val error =
            assertThrows(UnsupportedSchemaException::class.java) {
                emit(
                    """{"ErrorDto":{"type":"object","properties":{
                        "data":{"type":"object","properties":{"a":{"type":"string"}}}}}}""",
                    listOf("ErrorDto"),
                )
            }

        assertEquals("ErrorDto.data", error.location)
    }

    @Test
    fun propertiesKeepDocumentOrderAndOptionalityAndKotlinNames() {
        val source =
            emit(
                """{"ThingDto":{"type":"object","required":["jwks_uri","count"],"properties":{
                    "jwks_uri":{"type":"string"},
                    "count":{"type":"integer"},
                    "ratio":{"type":"number","nullable":true},
                    "tags":{"type":"array","items":{"type":"string"}}}}}""",
                listOf("ThingDto"),
            )

        assertTrue(source.contains("internal data class Thing("))

        val order =
            listOf(
                "val jwksUri: String,",
                "val count: Int,",
                "val ratio: Double?,",
                "val tags: List<String>?",
            )
        val positions = order.map { source.indexOf(it) }

        assertFalse("missing one of $order", positions.contains(-1))
        assertEquals(positions.sorted(), positions)
        // Only the helpers the file calls are written.
        assertFalse(source.contains("fun readBoolean("))
        assertTrue(source.contains("fun readInt("))
    }

    @Test
    fun outputIsHeaderThenPackage() {
        val source =
            emit(
                """{"ADto":{"type":"object","properties":{"a":{"type":"boolean"}}}}""",
                listOf("ADto"),
            )

        assertTrue(source.startsWith("// GENERATED FILE: do not edit."))
        assertTrue(
            source.contains(
                "// Source: https://example.test/spec.json\n\npackage com.canopyio.generated\n"
            )
        )
    }

    @Test
    fun unknownKeywordStopsNamingSchemaAndKeyword() {
        val error =
            assertThrows(UnsupportedSchemaException::class.java) {
                emit(
                    """{"ADto":{"type":"object","properties":{"a":{"type":"string","readOnly":true}}}}""",
                    listOf("ADto"),
                )
            }

        assertEquals("ADto.a: the keyword \"readOnly\" is not handled", error.message)
    }

    @Test
    fun aReferencedSchemaIsEmittedAfterTheListedOnes() {
        val source =
            emit(
                """{"ADto":{"type":"object","required":["b"],"properties":{
                    "b":{"${'$'}ref":"#/components/schemas/BDto"}}},
                   "BDto":{"type":"object","properties":{"c":{"type":"string"}}}}""",
                listOf("ADto"),
            )

        assertTrue(source.contains("val b: B"))
        assertTrue(
            source.indexOf("internal data class A(") < source.indexOf("internal data class B(")
        )
    }

    @Test
    fun publicNamesComeFromTheMapAndPrefixRulesAndReachWhatTheyReferTo() {
        val emitter =
            KotlinEmitter(
                document(
                    """{"IdentityThemeDto":{"type":"object","required":["colors"],"properties":{
                        "colors":{"${'$'}ref":"#/components/schemas/IdentityThemeColorsDto"}}},
                       "IdentityThemeColorsDto":{"type":"object","properties":{
                        "accent":{"type":"string"}}},
                       "LoginDto":{"type":"object","properties":{"a":{"type":"string"}}}}"""
                ),
                listOf("IdentityThemeDto", "LoginDto"),
                mapOf("IdentityThemeDto" to "Theme", "IdentityTheme*" to "Theme*"),
            )
        val source = emitter.emit(kotlinHeader("https://example.test/spec.json"))
        val public = emitter.emitPublic(kotlinHeader("https://example.test/spec.json")).orEmpty()

        assertEquals(listOf("Theme", "Login", "ThemeColors"), emitter.typeNames)
        assertEquals(listOf("Theme", "ThemeColors"), emitter.publicTypeNames)
        assertTrue(
            public.contains(
                "@ConsistentCopyVisibility\npublic data class Theme\ninternal constructor("
            )
        )
        assertTrue(public.contains("public val colors: ThemeColors"))
        assertTrue(public.contains("public data class ThemeColors"))
        assertFalse(public.contains("data class Login("))
        assertTrue(source.contains("internal data class Login("))
        assertFalse(source.contains("data class Theme"))
    }

    @Test
    fun publicTypesAreInTheSdkPackageAndInternalOnesImportThem() {
        val emitter =
            KotlinEmitter(
                document(
                    """{"OuterDto":{"type":"object","required":["inner"],"properties":{
                        "inner":{"${'$'}ref":"#/components/schemas/InnerDto"}}},
                       "InnerDto":{"type":"object","properties":{"a":{"type":"string"}}}}"""
                ),
                listOf("OuterDto"),
                mapOf("InnerDto" to "Inner"),
            )
        val header = kotlinHeader("https://example.test/spec.json")
        val source = emitter.emit(header)
        val public = emitter.emitPublic(header).orEmpty()

        assertTrue(
            public.contains("// Source: https://example.test/spec.json\n\npackage com.canopyio\n")
        )
        assertTrue(source.contains("package com.canopyio.generated\n"))
        assertTrue(source.contains("import com.canopyio.Inner\n"))
        assertTrue(source.contains("val inner: Inner"))
        // An import the file does not use is left out.
        assertFalse(source.contains("import com.canopyio.SignupAnswer"))
    }

    @Test
    fun noPublicSchemaMeansNoPublicFile() {
        val emitter =
            KotlinEmitter(
                document("""{"ADto":{"type":"object","properties":{}}}"""),
                listOf("ADto"),
            )

        assertNull(emitter.emitPublic(kotlinHeader("https://example.test/spec.json")))
    }

    @Test
    fun aPublicNameHoldingDtoStops() {
        val error =
            assertThrows(UnsupportedSchemaException::class.java) {
                KotlinEmitter(
                    document("""{"ADto":{"type":"object","properties":{}}}"""),
                    listOf("ADto"),
                    mapOf("ADto" to "ADto"),
                )
            }

        assertEquals(
            "ADto: makes the public name ADto, which holds Dto; give it a name in the public " +
                "map of tools/sources.json",
            error.message,
        )
    }

    @Test
    fun twoSchemasMakingOneNameStop() {
        val error =
            assertThrows(UnsupportedSchemaException::class.java) {
                KotlinEmitter(
                    document(
                        """{"ADto":{"type":"object","properties":{}},
                           "BDto":{"type":"object","properties":{}}}"""
                    ),
                    listOf("ADto", "BDto"),
                    mapOf("BDto" to "A"),
                )
            }

        assertEquals(
            "BDto: makes the Kotlin name A, as ADto does; give one a name in the public map of " +
                "tools/sources.json",
            error.message,
        )
    }

    @Test
    fun answersToSignupFieldsAreReadAsSignupAnswers() {
        val source =
            emit(
                """{"ADto":{"type":"object","properties":{"profile":{"type":"object",
                    "additionalProperties":{"oneOf":[{"type":"string"},{"type":"number"},
                    {"type":"boolean"}]}}}}}""",
                listOf("ADto"),
            )

        assertTrue(source.contains("val profile: Map<String, SignupAnswer>?"))
        assertTrue(source.contains("import com.canopyio.SignupAnswer"))
    }

    @Test
    fun compositionIsNotHandled() {
        val error =
            assertThrows(UnsupportedSchemaException::class.java) {
                emit("""{"ADto":{"oneOf":[]}}""", listOf("ADto"))
            }

        assertEquals("ADto: the keyword \"oneOf\" is not handled", error.message)
    }

    @Test
    fun missingSchemaStops() {
        val error =
            assertThrows(UnsupportedSchemaException::class.java) {
                emit("""{}""", listOf("ADto"))
            }

        assertEquals("ADto: no schema of this name in the document", error.message)
    }
}
