@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio

import com.canopyio.hostedlogin.PendingSignIn
import com.canopyio.hostedlogin.ReturnedRedirects
import com.canopyio.support.Base64Url
import com.canopyio.support.Fixture
import com.canopyio.support.TestClient
import com.canopyio.support.formOf
import com.canopyio.support.queryOf
import com.canopyio.support.thrown
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Android ending the app's process while the Custom Tab is open: the sign-in is kept, and the
 * client made in the process the redirect starts finishes it. Each process is a client of its own
 * over the same stores, with a [ReturnedRedirects] of its own.
 */
class ProcessDeathTest {
    private val pending = InMemoryTokenStore()

    /** The sign-in the first process opened before it ended: its tab is still open. */
    private class Opened(val first: TestClient, val state: String, val nonce: String) {
        val challenge: String
            get() = queryOf(first.sheet.opened.first())["code_challenge"]!!
    }

    private fun TestScope.openAndEnd(): Opened {
        val first = TestClient(this, pending = pending)

        first.sheet.onOpen = { awaitCancellation() }
        backgroundScope.launch { first.client.signIn() }
        runCurrent()

        val query = queryOf(first.sheet.opened.single())

        return Opened(first, query["state"]!!, query["nonce"]!!)
    }

    /** The client the app makes in the process the redirect starts. */
    private fun TestScope.relaunch(opened: Opened, redirects: ReturnedRedirects): TestClient {
        val next =
            TestClient(this, store = opened.first.store, pending = pending, redirects = redirects)

        next.transport.script(Fixture.TOKEN_PATH) {
            Fixture.tokenResponse(
                Fixture.accessToken("a1"),
                "refresh-1",
                Fixture.idToken(opened.nonce),
            )
        }

        return next
    }

    private fun answer(state: String): String = "${Fixture.REDIRECT_URI}?code=code-1&state=$state"

    @Test
    fun theSignInIsKeptWhileTheTabIsOpen() = runTest {
        val opened = openAndEnd()
        val kept = PendingSignIn.decode(pending.read()!!)!!

        assertEquals(opened.state, kept.state)
        assertEquals(opened.nonce, kept.nonce)
        assertEquals(opened.challenge, Base64Url.sha256(kept.verifier))
    }

    @Test
    fun aRedirectInTheNextProcessFinishesTheSignIn() = runTest {
        val opened = openAndEnd()
        val redirects = ReturnedRedirects()
        val next = relaunch(opened, redirects)
        var changes = 0

        backgroundScope.launch { next.client.changes().collect { changes += 1 } }
        runCurrent()
        redirects.receive(answer(opened.state))
        advanceUntilIdle()

        val exchange = formOf(next.transport.requests(Fixture.TOKEN_PATH).single().body)

        assertEquals("code-1", exchange["code"])
        assertEquals(opened.challenge, Base64Url.sha256(exchange["code_verifier"]!!))
        assertTrue(next.client.isSignedIn())
        assertEquals(SessionSnapshot.Status.SIGNED_IN, next.client.getSnapshot().status)
        assertTrue(changes > 0)
        assertNotNull(next.store.stored)
        assertNull(pending.read())
    }

    /** The redirect activity runs before an app that makes its client lazily has made it. */
    @Test
    fun aRedirectBeforeTheClientIsMadeIsHeldForIt() = runTest {
        val opened = openAndEnd()
        val redirects = ReturnedRedirects()

        redirects.receive(answer(opened.state))

        val next = relaunch(opened, redirects)

        advanceUntilIdle()

        assertTrue(next.client.isSignedIn())

        // Claimed: a client made later is not handed it again.
        val later = TestClient(this, store = next.store, pending = pending, redirects = redirects)

        advanceUntilIdle()

        assertEquals(0, later.transport.requests(Fixture.TOKEN_PATH).size)
    }

    @Test
    fun anAddressThatAnswersNoKeptSignInChangesNothing() = runTest {
        val opened = openAndEnd()
        val redirects = ReturnedRedirects()
        val next = relaunch(opened, redirects)

        redirects.receive(answer("another-state"))
        redirects.receive("${Fixture.REDIRECT_URI}?code=code-1")
        advanceUntilIdle()

        assertEquals(0, next.transport.requests(Fixture.TOKEN_PATH).size)
        assertFalse(next.client.isSignedIn())
        assertNotNull(pending.read())
    }

    /** The code is sent once, however many times the address is handed over. */
    @Test
    fun theKeptSignInIsFinishedOnce() = runTest {
        val opened = openAndEnd()
        val redirects = ReturnedRedirects()
        val next = relaunch(opened, redirects)

        redirects.receive(answer(opened.state))
        redirects.receive(answer(opened.state))
        advanceUntilIdle()

        assertEquals(1, next.transport.requests(Fixture.TOKEN_PATH).size)
    }

    @Test
    fun aRefusalReachesTheSnapshot() = runTest {
        val opened = openAndEnd()
        val redirects = ReturnedRedirects()
        val next = relaunch(opened, redirects)

        redirects.receive("${Fixture.REDIRECT_URI}?error=access_denied&state=${opened.state}")
        advanceUntilIdle()

        val snapshot = next.client.getSnapshot()

        assertEquals(SessionSnapshot.Status.SIGNED_OUT, snapshot.status)
        assertEquals("access_denied", (snapshot.error as CanopyError.Refused).code)
        assertNull(pending.read())
    }

    @Test
    fun aSignInTheTabAnsweredKeepsNothing() = runTest {
        val test = TestClient(this, pending = pending)

        test.signIn()

        assertNull(pending.read())

        test.sheet.answer = { throw CanopyError.Cancelled() }
        thrown<CanopyError.Cancelled> { test.client.signIn() }

        assertNull(pending.read())
    }
}
