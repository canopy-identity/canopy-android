@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio

import com.canopyio.hostedlogin.CustomTabAuthenticator
import com.canopyio.support.Fixture
import com.canopyio.support.HttpReading
import com.canopyio.support.HttpRequest
import com.canopyio.support.HttpResponse
import com.canopyio.support.HttpTransport
import com.canopyio.support.TestClient
import com.canopyio.support.UrlConnectionTransport
import com.canopyio.support.thrown
import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.json.JSONException
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the SDK reads off the network never leaks what it carries: a redirect is never followed, a
 * malformed answer's text never reaches an error's message, and a `Retry-After` is read as one day
 * at most.
 */
class HttpSafetyTest {
    private val servers = ArrayList<HttpServer>()

    @After
    fun stopServers() {
        servers.forEach { it.stop(0) }
    }

    /** A loopback server answering `status`, with `headers`, and counting what reached it. */
    private fun server(
        status: Int,
        headers: Map<String, String> = emptyMap(),
    ): Pair<String, AtomicInteger> {
        val hits = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)

        server.createContext("/") { exchange ->
            hits.incrementAndGet()
            exchange.requestBody.readBytes()
            headers.forEach { (name, value) -> exchange.responseHeaders.add(name, value) }
            exchange.sendResponseHeaders(status, -1)
            exchange.close()
        }
        server.start()
        servers += server

        return "http://127.0.0.1:${server.address.port}" to hits
    }

    // Redirects

    @Test
    fun aRedirectIsNeverFollowedAndNamesOnlyTheOriginItPointsTo() = runBlocking {
        val (other, otherHits) = server(200)
        val (canopy, _) =
            server(307, mapOf("Location" to "$other/steal/path?refresh_token=secret-1"))

        for (method in listOf("GET", "POST")) {
            val error =
                thrown<CanopyError.Unreachable> {
                    HttpReading.send(
                        HttpRequest(
                            method,
                            "$canopy/oauth/token",
                            mapOf("Authorization" to "Bearer access-1"),
                            if (method == "POST") "refresh_token=secret-1".toByteArray() else null,
                        ),
                        UrlConnectionTransport,
                    )
                }

            assertEquals("$canopy/oauth/token", error.url)
            assertTrue(error.reason, error.reason.contains(other))
            assertTrue(error.reason, error.reason.contains("issuer or base URL"))
            assertFalse(error.reason, error.reason.contains("/steal"))
            assertFalse(error.reason, error.reason.contains("secret-1"))
        }

        assertEquals(0, otherHits.get())
    }

    @Test
    fun aNotModifiedIsAnAnswerNotARedirect() = runBlocking {
        val (canopy, _) = server(304)
        val response =
            HttpReading.send(HttpRequest("GET", "$canopy/config/text"), UrlConnectionTransport)

        assertEquals(304, response.status)
    }

    @Test
    fun aRefreshThatMeetsARedirectKeepsTheSession() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.transport.script(
            Fixture.TOKEN_PATH,
            HttpResponse(302, mapOf("Location" to "https://elsewhere.example.test/token?x=1")),
        )

        val error = thrown<CanopyError.Unreachable> { test.client.refresh() }

        assertTrue(error.reason, error.reason.contains("https://elsewhere.example.test"))
        assertFalse(error.reason, error.reason.contains("x=1"))
        assertTrue(test.client.isSignedIn())
        assertTrue(test.ended.isEmpty())
    }

    // Malformed answers

    /**
     * On a device `org.json` puts the whole input in its message; the JVM's does not, so the reader
     * stands for it by throwing such a message.
     */
    @Test
    fun aMalformedAnswerNeverPutsItsTextInTheError() {
        val body = """{"access_token":"secret-access","refresh_token":"secret-refresh"}"""
        val answers =
            listOf<Pair<String, (JSONObject) -> Any?>>(
                body.dropLast(1) to { it },
                body to { throw JSONException("Value $body of type JSONObject cannot be read") },
            )

        for ((text, read) in answers) {
            val error =
                try {
                    HttpReading.decode(
                        HttpResponse(200, body = text.toByteArray()),
                        "https://auth.example.test/oauth/token",
                        read,
                    )
                    null
                } catch (unreachable: CanopyError.Unreachable) {
                    unreachable
                }

            assertTrue(error != null)
            assertFalse(error.toString(), error.toString().contains("secret"))
        }
    }

    @Test
    fun aTransportFailureNamesItsKindNotItsMessage() = runBlocking {
        val transport =
            object : HttpTransport {
                override suspend fun send(request: HttpRequest): HttpResponse =
                    throw IllegalStateException("token secret-1 in a message")
            }
        val error =
            thrown<CanopyError.Unreachable> {
                HttpReading.send(HttpRequest("GET", "https://auth.example.test/x"), transport)
            }

        assertFalse(error.reason, error.reason.contains("secret-1"))
        assertFalse(canopyError(IllegalStateException("secret-2")).toString().contains("secret-2"))
        assertFalse(
            CustomTabAuthenticator.couldNotOpen(
                    "https://auth.example.test/authorize?state=s",
                    IllegalStateException(
                        "No Activity for https://auth.example.test/authorize?state=secret-3"
                    ),
                )
                .toString()
                .contains("secret-3")
        )
    }

    // Retry-After

    @Test
    fun aRetryAfterOfMoreThanADayIsReadAsOneDay() {
        fun read(value: String): Double? =
            HttpReading.retryAfter(HttpResponse(429, mapOf("Retry-After" to value)))

        assertEquals(86_400.0, read("1e300") ?: 0.0, 0.0)
        assertEquals(86_400.0, read("86401") ?: 0.0, 0.0)
        assertEquals(120.0, read("120") ?: 0.0, 0.0)
    }
}
