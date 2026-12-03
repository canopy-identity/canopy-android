package com.canopyio

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * The session conformance cases Canopy publishes at
 * `https://canopy-io.com/conformance/session.json`: what a client signing a person in through the
 * hosted login must do, as cases a test suite replays.
 *
 * `src/test/resources/session-conformance.json` is generated, never edited by hand: `./gradlew
 * :tools:generate` writes it, and `./gradlew :tools:generate --args=--check` fails when it is
 * stale.
 */
class SessionConformanceTest {
    /** Only what these tests read. The case format itself is specified by Canopy. */
    private fun loadBundle(): JSONObject {
        val stream = javaClass.classLoader?.getResourceAsStream("session-conformance.json")

        assertNotNull("session-conformance.json is not on the test classpath", stream)

        return JSONObject(stream!!.bufferedReader().use { it.readText() })
    }

    /**
     * A replayer refuses a version of the format it does not know, so a new version is a change
     * this SDK must be taught before it can pass.
     */
    @Test
    fun bundleIsVersionOne() {
        assertEquals(1, loadBundle().getInt("version"))
    }

    /** A case is reported by its name, so two cases sharing one would make a failure ambiguous. */
    @Test
    fun everyCaseHasAUniqueName() {
        val cases = loadBundle().getJSONArray("cases")
        val names = List(cases.length()) { cases.getJSONObject(it).getString("name") }

        assertFalse(names.isEmpty())
        assertEquals(names.size, names.toSet().size)
    }
}
