package com.canopyio.generated

import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * A string enum in the OpenAPI documents is generated as an open type, so a value the API adds
 * after a release still reads in an app already shipped. The generated readers are strict about
 * everything else.
 */
class GeneratedOpenValuesTest {
    @Test
    fun unnamedValueRoundTrips() {
        val json = JSONObject("""{"permission":"deals.read","scope":"organization_wide"}""")
        val check = IdentityPermissionCheck.fromJson(json)

        assertEquals("organization_wide", check.scope.rawValue)
        assertNotEquals(IdentityPermissionCheck.Scope.NODE, check.scope)
        assertNotEquals(IdentityPermissionCheck.Scope.APP_WIDE, check.scope)
        assertEquals("organization_wide", check.toJson().getString("scope"))
    }

    @Test
    fun namedValueReadsAsItsConstant() {
        val json = JSONObject("""{"permission":"deals.read","scope":"app_wide"}""")

        assertEquals(
            IdentityPermissionCheck.Scope.APP_WIDE,
            IdentityPermissionCheck.fromJson(json).scope,
        )
    }

    @Test
    fun absentOptionalPropertyStaysAbsent() {
        val json = JSONObject("""{"permission":"deals.read","scope":"node","node_id":null}""")
        val check = IdentityPermissionCheck.fromJson(json)

        assertNull(check.nodeId)
        assertFalse(check.toJson().has("node_id"))
    }

    @Test
    fun missingRequiredPropertyIsRefused() {
        val json = JSONObject("""{"scope":"node"}""")
        val error =
            assertThrows(JSONException::class.java) { IdentityPermissionCheck.fromJson(json) }

        assertEquals("IdentityPermissionCheckDto.permission is missing", error.message)
    }

    @Test
    fun valueOfTheWrongTypeIsNotCoerced() {
        val json = JSONObject("""{"permission":42,"scope":"node"}""")
        val error =
            assertThrows(JSONException::class.java) { IdentityPermissionCheck.fromJson(json) }

        assertEquals("IdentityPermissionCheckDto.permission is not a string", error.message)
    }
}
