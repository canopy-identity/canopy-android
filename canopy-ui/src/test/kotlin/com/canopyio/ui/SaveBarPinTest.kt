package com.canopyio.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SaveBarPinTest {
    @Test
    fun keepsTheBarWithItsGapWhileItTakesHalfTheRoomOrLess() {
        assertEquals(158, pinnedKept(height = 142, gap = 16f, room = 626))
        assertEquals(300, pinnedKept(height = 284, gap = 16f, room = 600))
    }

    @Test
    fun leavesTheBarInItsPlaceWhereItWouldTakeMoreThanHalfTheRoom() {
        assertEquals(0, pinnedKept(height = 216, gap = 16f, room = 174))
        assertEquals(0, pinnedKept(height = 285, gap = 16f, room = 600))
    }

    @Test
    fun keepsNothingBeforeTheBarIsMeasured() {
        assertEquals(0, pinnedKept(height = 0, gap = 16f, room = 626))
    }

    @Test
    fun liftsTheBarOnlyWhileItsPlaceIsBelowTheFootOfTheRoom() {
        assertEquals(0f, pinnedLift(foot = 400f, room = 626, gap = 16f), 0f)
        assertEquals(0f, pinnedLift(foot = 610f, room = 626, gap = 16f), 0f)
        assertEquals(231f, pinnedLift(foot = 841f, room = 626, gap = 16f), 0f)
    }
}
