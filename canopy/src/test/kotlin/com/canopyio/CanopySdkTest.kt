package com.canopyio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CanopySdkTest {
    /**
     * The release workflow tags `CanopySdk.VERSION` as it is written and publishes it to Maven
     * Central under that version: three numbers, no `v` prefix, nothing after.
     */
    @Test
    fun versionIsPlainSemanticVersion() {
        val parts = CanopySdk.VERSION.split(".")

        assertEquals(3, parts.size)

        for (part in parts) {
            assertTrue(
                "\"$part\" is not a number",
                part.isNotEmpty() && part.all { it in '0'..'9' },
            )
            assertTrue("\"$part\" has a leading zero", part == "0" || !part.startsWith("0"))
        }
    }

    /** Every version stays below 1.0 until the SDK is declared stable. */
    @Test
    fun versionIsPreRelease() {
        assertTrue(CanopySdk.VERSION.startsWith("0."))
    }
}
