package com.canopyio.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * While a screen shows recovery codes or an authenticator app's key, the activity's Recents preview
 * is off, and it comes back once no such screen is left, whichever form showed it.
 */
class RecentsPreviewTest {
    private val calls = ArrayList<Pair<Any, Boolean>>()
    private val preview = RecentsPreview { activity, enabled -> calls += activity to enabled }

    @Test
    fun aSecretOnTheScreenTurnsThePreviewOffUntilItLeaves() {
        val activity = Any()

        preview.hide(activity)
        preview.show(activity)

        assertEquals(listOf(activity to false, activity to true), calls)
    }

    @Test
    fun twoSecretsShownTogetherTurnItBackOnOnlyWhenBothHaveLeft() {
        val activity = Any()

        preview.hide(activity)
        preview.hide(activity)
        preview.show(activity)

        assertEquals(listOf(activity to false), calls)

        preview.show(activity)

        assertEquals(listOf(activity to false, activity to true), calls)
    }

    @Test
    fun eachActivityIsCountedOnItsOwn() {
        val first = Any()
        val second = Any()

        preview.hide(first)
        preview.hide(second)
        preview.show(first)

        assertEquals(listOf(first to false, second to false, first to true), calls)
    }

    @Test
    fun aLeaveWithNothingHiddenChangesNothing() {
        preview.show(Any())

        assertEquals(emptyList<Pair<Any, Boolean>>(), calls)
    }
}
