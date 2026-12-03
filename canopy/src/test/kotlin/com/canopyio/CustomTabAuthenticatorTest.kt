@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio

import com.canopyio.hostedlogin.BrowserFlow
import com.canopyio.hostedlogin.BrowserOutcome
import com.canopyio.hostedlogin.CustomTabAuthenticator
import com.canopyio.support.start
import com.canopyio.support.thrown
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Custom Tab flow up to the activities the system creates: what reaches the waiting sign-in
 * when the browser is sent back, closed, or never opens. The activities themselves run only on a
 * device.
 */
class CustomTabAuthenticatorTest {
    private val callback = "com.example.app:/callback"
    private val page = "https://auth.example.test/oauth/authorize?state=s&code_challenge=c"

    @After
    fun noFlowLeft() {
        assertFalse(BrowserFlow.isWaiting)
    }

    @Test
    fun redirectIsReturned() = runTest {
        val opened = ArrayList<String>()
        val call = start { CustomTabAuthenticator { opened += it }.authenticate(page, callback) }

        runCurrent()

        assertEquals(listOf(page), opened)
        assertTrue(BrowserFlow.isWaiting)
        assertTrue(BrowserFlow.finish(BrowserOutcome.Redirected("$callback?code=1&state=s")))
        assertEquals("$callback?code=1&state=s", call.await().getOrThrow())
        assertFalse(BrowserFlow.finish(BrowserOutcome.Redirected("$callback?code=2&state=s")))
    }

    @Test
    fun closedTabIsCancelled() = runTest {
        val call = start { CustomTabAuthenticator {}.authenticate(page, callback) }

        runCurrent()
        BrowserFlow.finish(BrowserOutcome.Closed)

        assertTrue(call.await().exceptionOrNull() is CanopyError.Cancelled)
    }

    /** The error names the page without its query, which carries the sign-in's state. */
    @Test
    fun tabThatCannotOpenIsUnreachable() = runTest {
        val error =
            thrown<CanopyError.Unreachable> {
                CustomTabAuthenticator { throw IllegalStateException("No browser.") }
                    .authenticate(page, callback)
            }

        assertEquals("https://auth.example.test/oauth/authorize", error.url)
    }

    @Test
    fun httpCallbackIsRefusedBeforeOpening() = runTest {
        val opened = ArrayList<String>()
        val error =
            thrown<CanopyError.UnsupportedRedirectUri> {
                CustomTabAuthenticator { opened += it }
                    .authenticate(page, "http://example.com/callback")
            }

        assertEquals("http://example.com/callback", error.uri)
        assertEquals(emptyList<String>(), opened)
    }

    /** Only one tab is in front of the person: a second flow ends the first as closed. */
    @Test
    fun secondFlowClosesTheFirst() = runTest {
        val first = start { CustomTabAuthenticator {}.authenticate(page, callback) }

        runCurrent()

        val second = start { CustomTabAuthenticator {}.authenticate(page, callback) }

        runCurrent()

        assertTrue(first.await().exceptionOrNull() is CanopyError.Cancelled)

        BrowserFlow.finish(BrowserOutcome.Redirected("$callback?code=1&state=s"))

        assertEquals("$callback?code=1&state=s", second.await().getOrThrow())
    }

    /** A caller that goes away stops waiting, so a later redirect reaches nobody. */
    @Test
    fun cancelledCallerAbandonsTheFlow() = runTest {
        val call = start { CustomTabAuthenticator {}.authenticate(page, callback) }

        runCurrent()
        call.cancel()
        runCurrent()

        assertFalse(BrowserFlow.isWaiting)
        assertFalse(BrowserFlow.finish(BrowserOutcome.Redirected("$callback?code=1&state=s")))
    }
}
