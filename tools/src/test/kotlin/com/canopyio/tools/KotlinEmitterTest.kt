package com.canopyio.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
                    """{"ADto":{"type":"object","properties":{"a":{"type":"string","format":"uuid"}}}}""",
                    listOf("ADto"),
                )
            }

        assertEquals("ADto.a: the keyword \"format\" is not handled", error.message)
    }

    @Test
    fun referenceToAnUnlistedSchemaStops() {
        val error =
            assertThrows(UnsupportedSchemaException::class.java) {
                emit(
                    """{"ADto":{"type":"object","properties":{"b":{"${'$'}ref":"#/components/schemas/BDto"}}},
                       "BDto":{"type":"object","properties":{}}}""",
                    listOf("ADto"),
                )
            }

        assertEquals(
            "ADto.b: refers to BDto, which is not listed; add it to tools/sources.json",
            error.message,
        )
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
