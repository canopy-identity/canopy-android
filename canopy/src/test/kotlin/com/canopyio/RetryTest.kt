@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio

import com.canopyio.support.Fixture
import com.canopyio.support.TestClient
import com.canopyio.support.thrown
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A failed read is held, and asking again inside the hold sends nothing: 30 seconds, or as long as
 * `Retry-After` says when that is longer.
 */
class RetryTest {
    private suspend fun TestScope.signedIn(): TestClient {
        val test = TestClient(this)

        test.signIn()

        return test
    }

    private fun failing(status: Int, retryAfter: String? = null) =
        Fixture.json(
            status,
            mapOf("error" to mapOf("code" to "unavailable")),
            retryAfter?.let { mapOf("Retry-After" to it) } ?: emptyMap(),
        )

    @Test
    fun failedCheckIsHeldThirtySeconds() = runTest {
        val test = signedIn()

        test.transport.script(Fixture.EVALUATE_PATH, failing(503))

        assertEquals(503, thrown<CanopyError> { test.client.checkPermission("a.b", "n1") }.status)

        test.advance(29)

        assertEquals(503, thrown<CanopyError> { test.client.checkPermission("a.b", "n1") }.status)
        assertEquals(1, test.transport.requests(Fixture.EVALUATE_PATH).size)
        assertTrue(test.client.getPermissionState("a.b", "n1") is PermissionState.Error)

        test.advance(1)
        test.transport.script(
            Fixture.EVALUATE_PATH,
            Fixture.json(200, mapOf("items" to listOf(mapOf("allowed" to true)))),
        )

        assertTrue(test.client.checkPermission("a.b", "n1"))
        assertEquals(2, test.transport.requests(Fixture.EVALUATE_PATH).size)
    }

    @Test
    fun failedCheckIsHeldForALongerRetryAfter() = runTest {
        val test = signedIn()

        test.transport.script(Fixture.EVALUATE_PATH, failing(429, "120"))

        val error = thrown<CanopyError> { test.client.checkPermission("a.b", "n1") }

        assertEquals(120.0, error.retryAfterSeconds)

        test.advance(119)
        thrown<CanopyError> { test.client.checkPermission("a.b", "n1") }

        assertEquals(1, test.transport.requests(Fixture.EVALUATE_PATH).size)

        test.advance(1)
        test.transport.script(
            Fixture.EVALUATE_PATH,
            Fixture.json(200, mapOf("items" to listOf(mapOf("allowed" to false)))),
        )

        assertEquals(false, test.client.checkPermission("a.b", "n1"))
        assertEquals(2, test.transport.requests(Fixture.EVALUATE_PATH).size)
    }

    @Test
    fun failedOrganizationListIsHeldThirtySecondsOrRetryAfter() = runTest {
        val test = signedIn()

        test.transport.script(Fixture.ORGANIZATIONS_PATH, failing(503))
        thrown<CanopyError> { test.client.listOrganizations() }
        test.advance(29)
        thrown<CanopyError> { test.client.listOrganizations() }

        assertEquals(1, test.transport.requests(Fixture.ORGANIZATIONS_PATH).size)
        assertTrue(test.client.getOrganizationsState() is OrganizationsState.Error)

        test.advance(1)
        test.transport.script(Fixture.ORGANIZATIONS_PATH, failing(429, "90"))
        thrown<CanopyError> { test.client.listOrganizations() }
        test.advance(89)
        thrown<CanopyError> { test.client.listOrganizations() }

        assertEquals(2, test.transport.requests(Fixture.ORGANIZATIONS_PATH).size)

        test.advance(1)
        test.transport.script(
            Fixture.ORGANIZATIONS_PATH,
            Fixture.json(
                200,
                mapOf(
                    "items" to emptyList<Any?>(),
                    "pagination" to
                        mapOf(
                            "page" to 1,
                            "take" to 100,
                            "item_count" to 0,
                            "page_count" to 0,
                            "has_previous_page" to false,
                            "has_next_page" to false,
                        ),
                ),
            ),
        )

        assertEquals(emptyList<Organization>(), test.client.listOrganizations())
        assertEquals(3, test.transport.requests(Fixture.ORGANIZATIONS_PATH).size)
    }
}
