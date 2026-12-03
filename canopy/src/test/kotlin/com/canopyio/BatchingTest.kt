@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio

import com.canopyio.support.Fixture
import com.canopyio.support.HttpRequest
import com.canopyio.support.HttpResponse
import com.canopyio.support.Json
import com.canopyio.support.SessionClock
import com.canopyio.support.TestClient
import com.canopyio.support.get
import com.canopyio.support.start
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * How the reads a screen asks for from separate coroutines are gathered, under the system clock's 8
 * millisecond batching window, in virtual time.
 *
 * A Compose screen's composables each check from their own coroutine (`LaunchedEffect`,
 * `produceState`), which the main thread starts one after another as it composes them. These tests
 * model each composable as a coroutine of its own that starts after some work, with no Compose
 * involved, so they prove what the session does with checks that arrive separately.
 */
class BatchingTest {
    /** Answer every check in a request allowed. */
    private fun allowEvery(request: HttpRequest): HttpResponse {
        val body = Json.parse(String(request.body ?: ByteArray(0), Charsets.UTF_8))
        val checks = body["checks"] as List<*>

        return Fixture.json(200, mapOf("items" to checks.map { mapOf("allowed" to true) }))
    }

    /** A client on the system clock's window, signed in with a token that answers no check. */
    private suspend fun TestScope.signedIn(): TestClient {
        val test = TestClient(this, window = { SessionClock.system.batchWindow() })

        test.signIn()

        return test
    }

    /**
     * One screen of eight composables, each checking at its own node from its own coroutine, the
     * n-th starting n milliseconds after the first: all within the window of the first. They leave
     * in one evaluate request, and an hour passing afterwards sends nothing more.
     */
    @Test
    fun separateCoroutinesShareOneRequestAndTimeAloneSendsNothing() = runTest {
        val test = signedIn()

        repeat(8) { test.transport.script(Fixture.EVALUATE_PATH, ::allowEvery) }

        val screen =
            (0 until 8).map { index ->
                async {
                    delay(index.toLong())
                    test.client.checkPermission("projects.edit", "node-$index")
                }
            }

        assertEquals(List(8) { true }, screen.awaitAll())
        assertEquals(1, test.transport.requests(Fixture.EVALUATE_PATH).size)
        assertEquals(
            8,
            (Json.parse(String(test.transport.requests(Fixture.EVALUATE_PATH)[0].body!!))["checks"]
                    as List<*>)
                .size,
        )

        // Time passing alone sends nothing: no timer re-reads a held answer.
        advanceTimeBy(60 * 60 * 1000)
        test.advance(60 * 60)
        runCurrent()

        assertEquals(1, test.transport.requests(Fixture.EVALUATE_PATH).size)

        // A composable checking again, as it does when it recomposes, is answered as held.
        assertTrue(test.client.checkPermission("projects.edit", "node-3"))
        assertEquals(1, test.transport.requests(Fixture.EVALUATE_PATH).size)
    }

    /** Checks asked after the window has closed go in a request of their own. */
    @Test
    fun aCheckAfterTheWindowIsSentSeparately() = runTest {
        val test = signedIn()

        repeat(2) { test.transport.script(Fixture.EVALUATE_PATH, ::allowEvery) }

        val first = async { test.client.checkPermission("projects.edit", "node-1") }
        val late = async {
            delay(SessionClock.SYSTEM_BATCH_WINDOW_MILLIS + 1)
            test.client.checkPermission("projects.edit", "node-2")
        }

        assertTrue(first.await())
        assertTrue(late.await())
        assertEquals(2, test.transport.requests(Fixture.EVALUATE_PATH).size)
    }

    /** The window does not grow with each check, so a steady stream is still sent. */
    @Test
    fun steadyStreamIsSent() = runTest {
        val test = signedIn()

        repeat(200) { test.transport.script(Fixture.EVALUATE_PATH, ::allowEvery) }

        val startedAt = currentTime
        var answeredAt = -1L
        val first = launch {
            test.client.checkPermission("projects.edit", "node-0")
            answeredAt = currentTime
        }
        val stream = launch {
            for (index in 1..200) {
                delay(1)
                launch { test.client.checkPermission("projects.edit", "node-$index") }
            }
        }

        first.join()

        assertEquals(SessionClock.SYSTEM_BATCH_WINDOW_MILLIS, answeredAt - startedAt)

        stream.join()
        advanceUntilIdle()

        assertTrue(test.transport.requests(Fixture.EVALUATE_PATH).size > 1)
    }

    @Test
    fun tokenAnswersWithoutWaitingOnTheWindow() = runTest {
        val gate = CompletableDeferred<Unit>()
        val test = TestClient(this, window = { gate.await() })
        val access =
            Fixture.token(mapOf("sub" to "person-1", "permissions" to listOf("projects.view")))

        test.signIn(access = access)

        assertTrue(test.client.checkPermission("projects.view"))
        assertFalse(test.client.checkPermission("projects.delete"))
        assertTrue(test.transport.requests(Fixture.EVALUATE_PATH).isEmpty())
        gate.complete(Unit)
    }

    @Test
    fun permissionListsShareOneRead() = runTest {
        val test = signedIn()

        test.transport.script(
            Fixture.LIST_PATH,
            Fixture.json(200, mapOf("items" to listOf("projects.view"))),
        )

        val callers = (0 until 8).map { start { test.client.listPermissions() } }

        for (caller in callers) {
            assertEquals(listOf("projects.view"), caller.await().getOrThrow())
        }

        assertEquals(1, test.transport.requests(Fixture.LIST_PATH).size)
    }

    @Test
    fun organizationListsShareOneRead() = runTest {
        val test = signedIn()

        test.transport.script(
            Fixture.ORGANIZATIONS_PATH,
            Fixture.json(
                200,
                mapOf(
                    "items" to
                        listOf(
                            mapOf(
                                "id" to "org-1",
                                "name" to "Acme",
                                "slug" to "acme",
                                "roles" to emptyList<Any>(),
                                "administers" to false,
                                "portal_access" to false,
                            )
                        ),
                    "pagination" to
                        mapOf(
                            "page" to 1,
                            "take" to 100,
                            "item_count" to 1,
                            "page_count" to 1,
                            "has_previous_page" to false,
                            "has_next_page" to false,
                        ),
                ),
            ),
        )

        val callers = (0 until 8).map { start { test.client.listOrganizations() } }

        for (caller in callers) {
            assertEquals(listOf("org-1"), caller.await().getOrThrow().map { it.id })
        }

        assertEquals(1, test.transport.requests(Fixture.ORGANIZATIONS_PATH).size)
    }
}
