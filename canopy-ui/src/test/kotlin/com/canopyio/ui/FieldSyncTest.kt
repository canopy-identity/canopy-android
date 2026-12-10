package com.canopyio.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A field and the model kept in step: what is typed is never overwritten by the model's value one
 * keystroke behind, and what the model changes for itself is still written into the field.
 */
class FieldSyncTest {
    @Test
    fun aLaggingEchoNeverOverwritesNewerTyping() {
        val echo = FieldEcho()

        echo.sent("a")
        echo.sent("ab")
        echo.sent("abc")
        echo.sent("abcd")

        // The model's value for "abc" arrives after the field already holds "abcd".
        assertFalse(echo.modelHolds("abc", "abcd"))
        assertFalse(echo.modelHolds("abcd", "abcd"))
    }

    @Test
    fun everyKeystrokeOfALongStringSurvivesEchoesArrivingLate() {
        val echo = FieldEcho()
        val typed = "abcdefghijklmnopqrstuvwxyz0123456789@e2e.test"
        var field = ""
        val echoes = ArrayDeque<String>()

        for (character in typed) {
            field += character
            echo.sent(field)
            echoes.addLast(field)

            // Every third keystroke, the oldest echo is answered late.
            if (field.length % 3 == 0) {
                val late = echoes.removeFirst()

                if (echo.modelHolds(late, field)) {
                    field = late
                }
            }
        }

        while (echoes.isNotEmpty()) {
            val late = echoes.removeFirst()

            if (echo.modelHolds(late, field)) {
                field = late
            }
        }

        assertEquals(typed, field)
    }

    @Test
    fun aValueTheModelSetsForItselfIsWrittenIntoTheField() {
        val echo = FieldEcho()

        echo.sent("s")
        echo.sent("secret")
        assertFalse(echo.modelHolds("secret", "secret"))

        // A refusal forgets the password.
        assertTrue(echo.modelHolds("", "secret"))
    }

    @Test
    fun aRestoredValueIsWrittenIntoAnEmptyField() {
        assertTrue(FieldEcho().modelHolds("ada@example.test", ""))
    }

    @Test
    fun aClearedFieldIsNotFilledAgainByTheValueBeforeIt() {
        val echo = FieldEcho()

        echo.sent("ada")
        echo.sent("")

        // The model's value from before the field was cleared arrives late.
        assertFalse(echo.modelHolds("ada", ""))
        assertFalse(echo.modelHolds("", ""))
    }

    @Test
    fun theModelClearingAfterTheFieldWasEmptyOnceIsStillWritten() {
        val echo = FieldEcho()

        echo.sent("")
        echo.sent("pw")
        assertFalse(echo.modelHolds("pw", "pw"))

        assertTrue(echo.modelHolds("", "pw"))
    }

    // What accessibility reads

    @Test
    fun aHiddenPasswordIsSpokenAsOneBulletPerCharacter() {
        assertEquals("•••••••••", spokenFieldText("pw1234567", hidden = true))
    }

    @Test
    fun aShownPasswordAndEveryOtherFieldAreSpokenAsTyped() {
        assertNull(spokenFieldText("pw1234567", hidden = false))
    }

    @Test
    fun passwordFieldsHideAndCodesDoNot() {
        assertTrue(FieldRole.CURRENT_PASSWORD.secure)
        assertTrue(FieldRole.NEW_PASSWORD.secure)
        assertFalse(FieldRole.ONE_TIME_CODE.secure)
        assertFalse(FieldRole.RECOVERY_CODE.secure)
    }
}
